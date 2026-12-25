package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class PlayerInputFrame(
    val moveRight: Float = 0f,
    val moveForward: Float = 0f,
    val yawDeltaDeg: Float = 0f,
    val fireHeld: Boolean = false,
    val dashPressed: Boolean = false,
    val reloadPressed: Boolean = false,
    val abilityPressed: Boolean = false
)

/**
 * Thread-safe, deterministic Cyberclub Duel game engine supporting solo Cyber-Bot
 * matches (with configurable difficulty) and Firestore-synced online PvP duels.
 * Supports distinct character skins, weapon stats, special abilities, aim assist,
 * and live animation states.
 */
class GameSimulation(
    val isBotMatch: Boolean = true,
    val isHost: Boolean = true,
    val theme: ArenaTheme = ArenaTheme.NEON_GRID,
    val maxRounds: Int = 3,
    val localId: String = "local_player",
    val localName: String = "Vortex",
    val opponentId: String = "cyber_bot",
    val opponentName: String = "SHADOW-X",
    val localSkinId: String = SkinCatalog.DEFAULT_SKIN_ID,
    val localWeaponId: String = "pulse_rifle",
    val localAccessoryId: String = "none",
    val localSkinLevel: Int = 1,
    val localBadges: List<String> = emptyList(),
    val opponentSkinId: String = "senpai_dark",
    val opponentWeaponId: String = "void_blaster",
    val opponentAccessoryId: String = "void_halo",
    val botDifficulty: BotDifficulty = BotDifficulty.FACIL,
    var aimAssistStrength: Float = 0.45f
) {
    private val lock = Any()
    private val timer = RoundTimerController()
    private val bot = BotOpponent(botDifficulty)
    private val obstacles: List<ArenaObstacle> = ArenaLayout.standardObstacles

    private var local = createSpawnState(
        id = localId,
        name = localName,
        isLocal = true,
        spawnAtHost = isHost,
        skinId = localSkinId,
        weaponId = localWeaponId,
        accessoryId = localAccessoryId,
        badges = localBadges
    )
    private var opponent = createSpawnState(
        id = opponentId,
        name = opponentName,
        isLocal = false,
        spawnAtHost = !isHost,
        skinId = opponentSkinId,
        weaponId = opponentWeaponId,
        accessoryId = opponentAccessoryId,
        badges = emptyList()
    )
    private var projectiles = mutableListOf<ProjectileState>()
    private var impacts = mutableListOf<ImpactEffect>()
    private var pendingEvents = mutableListOf<HudFeedbackEvent>()

    private var nextProjectileId = 1L
    private var nextImpactId = 1L
    private var nextEventId = 1L
    private var roundNumber = 1
    private var localScore = 0
    private var opponentScore = 0
    private var screenShake = 0f
    private var hitStopRemaining = 0f
    private var damageVignette = 0f
    private var hitMarkerAlpha = 0f
    private var hitMarkerCritical = false
    private var winnerLabel = ""
    private var pulseTimeSec = 0f

    private var lastObservedRemoteShotMs = 0L
    private var lastObservedRemoteHitMs = 0L
    private var remoteSeqAccepted = 0L

    @Volatile
    private var latestSnapshot: DuelRenderSnapshot = buildSnapshotLocked()

    init {
        timer.startCountdown()
        latestSnapshot = buildSnapshotLocked()
    }

    private fun createSpawnState(
        id: String,
        name: String,
        isLocal: Boolean,
        spawnAtHost: Boolean,
        skinId: String,
        weaponId: String,
        accessoryId: String,
        badges: List<String>
    ): CombatantState {
        val weapon = EconomyCatalog.weaponById(weaponId)
        val skin = SkinCatalog.byId(skinId)
        val spawnMaxHp = ArenaConfig.MAX_HP + if (skin.isMythic) MythicPerks.BONUS_MAX_HP else 0
        val spawnMaxShield = ArenaConfig.MAX_SHIELD + if (skin.isMythic) MythicPerks.BONUS_MAX_SHIELD else 0
        return CombatantState(
            id = id,
            name = name.ifBlank { if (isLocal) "Agente" else "Rival" }.take(24),
            isLocal = isLocal,
            posX = 0f,
            posZ = if (spawnAtHost) ArenaConfig.HOST_SPAWN_Z else ArenaConfig.GUEST_SPAWN_Z,
            yawDeg = if (spawnAtHost) 0f else 180f,
            hp = spawnMaxHp,
            maxHp = spawnMaxHp,
            shield = spawnMaxShield,
            maxShield = spawnMaxShield,
            ammo = weapon.magSize,
            maxAmmo = weapon.magSize,
            equippedSkinId = skin.id,
            equippedWeaponId = weapon.id,
            equippedAccessoryId = EconomyCatalog.accessoryById(accessoryId).id,
            animState = CharacterAnimState.COMBAT,
            badges = badges
        )
    }

    fun snapshot(): DuelRenderSnapshot = latestSnapshot

    fun drainEvents(): List<HudFeedbackEvent> = synchronized(lock) {
        if (pendingEvents.isEmpty()) return emptyList()
        val copy = pendingEvents.toList()
        pendingEvents.clear()
        copy
    }

    fun setPaused(paused: Boolean) = synchronized(lock) {
        if (paused) timer.pause() else timer.resume()
        latestSnapshot = buildSnapshotLocked()
    }

    fun resetMatch() = synchronized(lock) {
        roundNumber = 1
        localScore = 0
        opponentScore = 0
        winnerLabel = ""
        lastObservedRemoteShotMs = 0L
        lastObservedRemoteHitMs = 0L
        remoteSeqAccepted = 0L
        resetRoundPositionsLocked(keepStats = false)
        timer.startCountdown()
        emitEventLocked(FeedbackEventType.ROUND_START, roundNumber)
        latestSnapshot = buildSnapshotLocked()
    }

    fun syncRemoteRoom(
        remotePhase: DuelPhase,
        remoteRoundNumber: Int,
        remoteHostScore: Int,
        remoteGuestScore: Int,
        roundEndsAtMs: Long,
        nowEpochMs: Long,
        winnerId: String
    ) = synchronized(lock) {
        val newLocalScore = if (isHost) remoteHostScore else remoteGuestScore
        val newOppScore = if (isHost) remoteGuestScore else remoteHostScore
        if (remoteRoundNumber > roundNumber && remotePhase == DuelPhase.ACTIVE) {
            roundNumber = remoteRoundNumber
            resetRoundPositionsLocked(keepStats = true)
            timer.startActiveRound()
            emitEventLocked(FeedbackEventType.ROUND_START, roundNumber)
        }
        localScore = newLocalScore.coerceIn(0, maxRounds)
        opponentScore = newOppScore.coerceIn(0, maxRounds)
        if (remotePhase == DuelPhase.ACTIVE && timer.phase != DuelPhase.ACTIVE) {
            timer.startActiveRound()
        }
        if (roundEndsAtMs > 0L && remotePhase == DuelPhase.ACTIVE) {
            timer.syncFromDeadline(roundEndsAtMs, nowEpochMs)
        }
        if (remotePhase == DuelPhase.FINISHED) {
            timer.markFinished()
            winnerLabel = when {
                winnerId == localId -> "VICTORIA"
                winnerId == "draw" -> "EMPATE"
                winnerId.isNotBlank() -> "DERROTA"
                else -> winnerLabel
            }
        }
        latestSnapshot = buildSnapshotLocked()
    }

    fun applyRemoteOpponentState(
        name: String,
        posX: Float,
        posZ: Float,
        yawDeg: Float,
        hp: Int,
        shield: Int,
        ammo: Int,
        seq: Long,
        lastShotAtMs: Long,
        lastHitAtMs: Long,
        lastDamage: Int,
        shotsFired: Int,
        shotsHit: Int
    ): Unit = synchronized(lock) {
        if (seq < remoteSeqAccepted) return
        remoteSeqAccepted = seq
        val resolved = CollisionEngine.resolveCirclePosition(posX, posZ)
        val blend = if (hypot(resolved.first - opponent.posX, resolved.second - opponent.posZ) > 5f) 1f else 0.45f
        val nextX = opponent.posX + (resolved.first - opponent.posX) * blend
        val nextZ = opponent.posZ + (resolved.second - opponent.posZ) * blend
        val moved = hypot(nextX - opponent.posX, nextZ - opponent.posZ) > 0.04f
        var hitFlash = opponent.hitFlash
        var muzzleFlash = opponent.muzzleFlash

        if (lastShotAtMs > lastObservedRemoteShotMs) {
            lastObservedRemoteShotMs = lastShotAtMs
            muzzleFlash = 1f
            spawnProjectileLocked(
                owner = opponent,
                isFriendly = false,
                originX = nextX,
                originZ = nextZ,
                yawDeg = yawDeg
            )
        }
        if (lastHitAtMs > lastObservedRemoteHitMs) {
            lastObservedRemoteHitMs = lastHitAtMs
            hitFlash = 1f
            if (lastDamage > 0) {
                impacts.add(ImpactEffect(nextImpactId++, nextX, 1.3f, nextZ, isHitOnEnemy = true))
            }
        }

        opponent = opponent.copy(
            name = name.ifBlank { opponent.name }.take(24),
            posX = nextX,
            posZ = nextZ,
            yawDeg = normalizeYaw(yawDeg),
            hp = hp.coerceIn(0, opponent.maxHp.coerceAtLeast(150)),
            shield = shield.coerceIn(0, opponent.maxShield.coerceAtLeast(100)),
            ammo = ammo.coerceIn(0, opponent.maxAmmo),
            animState = if (moved) CharacterAnimState.RUN else CharacterAnimState.COMBAT,
            seq = seq,
            hitFlash = hitFlash,
            muzzleFlash = muzzleFlash,
            lastShotAtMs = lastShotAtMs,
            lastHitAtMs = lastHitAtMs,
            lastDamage = lastDamage,
            shotsFired = shotsFired.coerceAtLeast(0),
            shotsHit = shotsHit.coerceAtLeast(0)
        )
        latestSnapshot = buildSnapshotLocked()
    }

    fun step(rawDtSec: Float, input: PlayerInputFrame, nowEpochMs: Long = System.currentTimeMillis()): Unit = synchronized(lock) {
        val dt = if (rawDtSec.isFinite()) rawDtSec.coerceIn(0f, ArenaConfig.MAX_DELTA_SEC) else 0f
        if (dt <= 0f) return

        pulseTimeSec += dt
        decayVisualFeedbackLocked(dt)

        if (timer.paused) {
            latestSnapshot = buildSnapshotLocked()
            return
        }

        if (hitStopRemaining > 0f) {
            hitStopRemaining = (hitStopRemaining - dt).coerceAtLeast(0f)
            latestSnapshot = buildSnapshotLocked()
            return
        }

        when (timer.tick(dt)) {
            RoundTimerController.TimerEvent.COUNTDOWN_FINISHED -> {
                timer.startActiveRound()
                emitEventLocked(FeedbackEventType.ROUND_START, roundNumber)
            }
            RoundTimerController.TimerEvent.ROUND_EXPIRED -> {
                resolveRoundByTimeLocked()
            }
            RoundTimerController.TimerEvent.INTERMISSION_FINISHED -> {
                advanceToNextRoundOrFinishLocked()
            }
            RoundTimerController.TimerEvent.NONE -> Unit
        }

        updateImpactsLocked(dt)

        if (timer.phase == DuelPhase.ACTIVE) {
            // Optional gentle aim assist pulls crosshair toward visible target
            var yawNext = normalizeYaw(local.yawDeg + input.yawDeltaDeg)
            if (aimAssistStrength > 0.02f && opponent.isAlive) {
                yawNext = applyAimAssist(yawNext, local, opponent, dt, aimAssistStrength)
            }

            local = updateActorLocked(
                actor = local,
                dt = dt,
                moveRight = input.moveRight,
                moveForward = input.moveForward,
                yawDeg = yawNext,
                fireHeld = input.fireHeld,
                dashPressed = input.dashPressed,
                reloadPressed = input.reloadPressed,
                abilityPressed = input.abilityPressed,
                nowEpochMs = nowEpochMs
            )

            if (isBotMatch) {
                val cmd = bot.decide(dt, opponent, local)
                opponent = updateBotActorLocked(opponent, dt, cmd, nowEpochMs)
            } else {
                opponent = decayActorTimersLocked(opponent, dt)
            }

            val (sepLocal, sepOpp) = CollisionEngine.resolveActorSeparation(
                local.posX, local.posZ, opponent.posX, opponent.posZ
            )
            local = local.copy(posX = sepLocal.first, posZ = sepLocal.second)
            opponent = opponent.copy(posX = sepOpp.first, posZ = sepOpp.second)

            updateProjectilesLocked(dt, nowEpochMs)

            if (!local.isAlive || !opponent.isAlive) {
                resolveRoundByEliminationLocked()
            }
        } else {
            local = decayActorTimersLocked(local, dt).copy(
                animState = if (timer.phase == DuelPhase.FINISHED && localScore > opponentScore) CharacterAnimState.VICTORY else CharacterAnimState.IDLE
            )
            opponent = decayActorTimersLocked(opponent, dt).copy(
                animState = if (timer.phase == DuelPhase.FINISHED && opponentScore > localScore) CharacterAnimState.VICTORY else CharacterAnimState.IDLE
            )
        }

        latestSnapshot = buildSnapshotLocked()
    }

    private fun applyAimAssist(
        currentYawDeg: Float,
        shooter: CombatantState,
        target: CombatantState,
        dt: Float,
        strength: Float
    ): Float {
        if (!CollisionEngine.hasLineOfSight(shooter.posX, shooter.posZ, target.posX, target.posZ)) {
            return currentYawDeg
        }
        val dx = target.posX - shooter.posX
        val dz = target.posZ - shooter.posZ
        val targetYaw = ((atan2(dx, -dz) * 180.0 / PI).toFloat() + 360f) % 360f
        var diff = (targetYaw - currentYawDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val maxCone = 18f + strength * 14f
        if (abs(diff) > maxCone) return currentYawDeg
        val pull = (diff * (2.6f * strength) * dt).coerceIn(-abs(diff), abs(diff))
        return normalizeYaw(currentYawDeg + pull)
    }

    private fun activateAbilityLocked(actor: CombatantState, nowEpochMs: Long): CombatantState {
        val skin = SkinCatalog.byId(actor.equippedSkinId)
        val ability = skin.ability
        val cdAdjusted = MythicPerks.effectiveCooldownSec(skin, if (actor.isLocal) localSkinLevel else 1)
        var next = actor.copy(
            abilityCooldown = cdAdjusted,
            abilityActiveTimer = ability.durationSec,
            abilitiesUsed = actor.abilitiesUsed + 1
        )
        when (ability) {
            AbilityType.PHANTOM_STEP -> {
                val rad = actor.yawDeg * (PI / 180.0).toFloat()
                next = next.copy(
                    velX = sin(rad) * ArenaConfig.DASH_SPEED * 1.15f,
                    velZ = -cos(rad) * ArenaConfig.DASH_SPEED * 1.15f,
                    dashTimer = 0.28f
                )
            }
            AbilityType.VOID_SHIELD -> {
                next = next.copy(shield = (actor.shield + 35).coerceAtMost(actor.maxShield))
            }
            AbilityType.SOLAR_AEGIS -> {
                next = next.copy(
                    hp = (actor.hp + 25).coerceAtMost(actor.maxHp),
                    shield = (actor.shield + 20).coerceAtMost(actor.maxShield)
                )
            }
            AbilityType.OVERCLOCK -> {
                next = next.copy(ammo = actor.maxAmmo, reloading = false, reloadProgress = 0f)
            }
            AbilityType.BLAZE_SURGE -> {
                // Handled during projectile spawn (+12 damage while abilityActiveTimer > 0)
            }
            AbilityType.CRYO_PULSE -> {
                val dist = hypot(opponent.posX - actor.posX, opponent.posZ - actor.posZ)
                impacts.add(ImpactEffect(nextImpactId++, actor.posX, 1.0f, actor.posZ, isHitOnEnemy = true))
                if (actor.isLocal && dist <= 11.5f) {
                    applyDamageLocked(targetIsLocal = false, damage = 20, nowEpochMs = nowEpochMs)
                    val nx = (opponent.posX - actor.posX) / dist.coerceAtLeast(0.01f)
                    val nz = (opponent.posZ - actor.posZ) / dist.coerceAtLeast(0.01f)
                    val pushed = CollisionEngine.resolveCirclePosition(opponent.posX + nx * 2.4f, opponent.posZ + nz * 2.4f)
                    opponent = opponent.copy(posX = pushed.first, posZ = pushed.second)
                }
            }
        }
        emitEventLocked(FeedbackEventType.ABILITY_ACTIVATED)
        return next
    }

    private fun updateActorLocked(
        actor: CombatantState,
        dt: Float,
        moveRight: Float,
        moveForward: Float,
        yawDeg: Float,
        fireHeld: Boolean,
        dashPressed: Boolean,
        reloadPressed: Boolean,
        abilityPressed: Boolean,
        nowEpochMs: Long
    ): CombatantState {
        val skin = SkinCatalog.byId(actor.equippedSkinId)
        val weapon = EconomyCatalog.weaponById(actor.equippedWeaponId)
        var next = decayActorTimersLocked(actor, dt).copy(yawDeg = yawDeg)

        if (abilityPressed && next.abilityCooldown <= 0f) {
            next = activateAbilityLocked(next, nowEpochMs)
        }

        val clampedR = moveRight.coerceIn(-1f, 1f)
        val clampedF = moveForward.coerceIn(-1f, 1f)
        val yawRad = yawDeg * (PI / 180.0).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        var worldMoveX = rightX * clampedR + fwdX * clampedF
        var worldMoveZ = rightZ * clampedR + fwdZ * clampedF
        val mag = hypot(worldMoveX, worldMoveZ)
        if (mag > 1f) {
            worldMoveX /= mag
            worldMoveZ /= mag
        }

        if (dashPressed && next.dashCooldown <= 0f) {
            val dx = if (mag > 0.1f) worldMoveX else fwdX
            val dz = if (mag > 0.1f) worldMoveZ else fwdZ
            next = next.copy(
                velX = dx * ArenaConfig.DASH_SPEED,
                velZ = dz * ArenaConfig.DASH_SPEED,
                dashTimer = ArenaConfig.DASH_DURATION_SEC,
                dashCooldown = ArenaConfig.DASH_COOLDOWN_SEC,
                dashesUsed = next.dashesUsed + 1
            )
            emitEventLocked(FeedbackEventType.DASH)
        }

        val speedBoost = if (next.abilityActiveTimer > 0f && skin.ability == AbilityType.PHANTOM_STEP) 1.38f else 1f
        val mythicSpeedFactor = if (skin.isMythic) MythicPerks.SPEED_MULTIPLIER else 1f
        val lvlSpeedFactor = if (actor.isLocal) 1f + (localSkinLevel.coerceIn(1, 10) - 1) * 0.03f else 1f
        val vx = if (next.dashTimer > 0f) next.velX else worldMoveX * ArenaConfig.MOVE_SPEED * speedBoost * mythicSpeedFactor * lvlSpeedFactor
        val vz = if (next.dashTimer > 0f) next.velZ else worldMoveZ * ArenaConfig.MOVE_SPEED * speedBoost * mythicSpeedFactor * lvlSpeedFactor
        val resolved = CollisionEngine.resolveCirclePosition(next.posX + vx * dt, next.posZ + vz * dt)
        val anim = when {
            fireHeld || next.muzzleFlash > 0.2f -> CharacterAnimState.COMBAT
            mag > 0.65f || next.dashTimer > 0f -> CharacterAnimState.RUN
            mag > 0.12f -> CharacterAnimState.WALK
            else -> CharacterAnimState.COMBAT
        }
        next = next.copy(posX = resolved.first, posZ = resolved.second, velX = vx, velZ = vz, animState = anim)

        if (reloadPressed && !next.reloading && next.ammo < next.maxAmmo) {
            next = next.copy(reloading = true, reloadProgress = 0f)
            emitEventLocked(FeedbackEventType.RELOAD_START)
        }
        if (next.reloading) {
            val p = next.reloadProgress + dt / ArenaConfig.RELOAD_DURATION_SEC
            if (p >= 1f) {
                next = next.copy(reloading = false, reloadProgress = 0f, ammo = next.maxAmmo)
                emitEventLocked(FeedbackEventType.RELOAD_COMPLETE)
            } else {
                next = next.copy(reloadProgress = p)
            }
        }

        val cooldownFactor = if (next.abilityActiveTimer > 0f && skin.ability == AbilityType.OVERCLOCK) 0.58f else 1f
        if (fireHeld && !next.reloading && next.fireCooldown <= 0f && next.ammo > 0) {
            spawnProjectileLocked(
                owner = next,
                isFriendly = next.isLocal,
                originX = next.posX,
                originZ = next.posZ,
                yawDeg = next.yawDeg
            )
            next = next.copy(
                ammo = next.ammo - 1,
                fireCooldown = weapon.fireCooldownSec * cooldownFactor,
                recoilKick = 1f,
                muzzleFlash = 1f,
                shotsFired = next.shotsFired + 1,
                lastShotAtMs = nowEpochMs,
                seq = next.seq + 1L
            )
            if (next.isLocal) {
                screenShake = (screenShake + 0.22f).coerceAtMost(1f)
                emitEventLocked(FeedbackEventType.LOCAL_SHOT)
            }
            if (next.ammo == 0) {
                next = next.copy(reloading = true, reloadProgress = 0f)
                emitEventLocked(FeedbackEventType.RELOAD_START)
            }
        }

        val sinceDmg = next.timeSinceDamage + dt
        val regenShield = if (sinceDmg >= ArenaConfig.SHIELD_REGEN_DELAY_SEC && next.shield < next.maxShield) {
            (next.shield + (ArenaConfig.SHIELD_REGEN_PER_SEC * dt).toInt().coerceAtLeast(1))
                .coerceAtMost(next.maxShield)
        } else next.shield
        next = next.copy(
            timeSinceDamage = sinceDmg,
            shield = if (sinceDmg >= ArenaConfig.SHIELD_REGEN_DELAY_SEC && (pulseTimeSec * 10f).toInt() % 3 == 0) regenShield else next.shield
        )

        return next
    }

    private fun updateBotActorLocked(
        actor: CombatantState,
        dt: Float,
        cmd: BotCommand,
        nowEpochMs: Long
    ): CombatantState {
        val weapon = EconomyCatalog.weaponById(actor.equippedWeaponId)
        var next = decayActorTimersLocked(actor, dt).copy(yawDeg = cmd.desiredYawDeg)
        val speed = if (cmd.dash && next.dashCooldown <= 0f) ArenaConfig.DASH_SPEED else ArenaConfig.MOVE_SPEED * botDifficulty.speedFactor
        if (cmd.dash && next.dashCooldown <= 0f) {
            next = next.copy(dashTimer = ArenaConfig.DASH_DURATION_SEC, dashCooldown = ArenaConfig.DASH_COOLDOWN_SEC)
        }
        val vx = cmd.moveX * speed
        val vz = cmd.moveZ * speed
        val resolved = CollisionEngine.resolveCirclePosition(next.posX + vx * dt, next.posZ + vz * dt)
        val moving = hypot(vx, vz) > 0.6f
        next = next.copy(
            posX = resolved.first,
            posZ = resolved.second,
            velX = vx,
            velZ = vz,
            animState = if (cmd.fire) CharacterAnimState.COMBAT else if (moving) CharacterAnimState.RUN else CharacterAnimState.IDLE
        )

        if (cmd.reload && !next.reloading && next.ammo < next.maxAmmo) {
            next = next.copy(reloading = true, reloadProgress = 0f)
        }
        if (next.reloading) {
            val p = next.reloadProgress + dt / (ArenaConfig.RELOAD_DURATION_SEC * 1.3f)
            next = if (p >= 1f) next.copy(reloading = false, reloadProgress = 0f, ammo = next.maxAmmo)
            else next.copy(reloadProgress = p)
        }
        if (cmd.fire && !next.reloading && next.fireCooldown <= 0f && next.ammo > 0) {
            spawnProjectileLocked(
                owner = next,
                isFriendly = false,
                originX = next.posX,
                originZ = next.posZ,
                yawDeg = next.yawDeg
            )
            next = next.copy(
                ammo = next.ammo - 1,
                fireCooldown = weapon.fireCooldownSec * botDifficulty.fireCooldownFactor,
                recoilKick = 0.85f,
                muzzleFlash = 1f,
                shotsFired = next.shotsFired + 1,
                lastShotAtMs = nowEpochMs,
                seq = next.seq + 1L
            )
        }
        return next
    }

    private fun decayActorTimersLocked(actor: CombatantState, dt: Float): CombatantState = actor.copy(
        fireCooldown = (actor.fireCooldown - dt).coerceAtLeast(0f),
        dashCooldown = (actor.dashCooldown - dt).coerceAtLeast(0f),
        dashTimer = (actor.dashTimer - dt).coerceAtLeast(0f),
        abilityCooldown = (actor.abilityCooldown - dt).coerceAtLeast(0f),
        abilityActiveTimer = (actor.abilityActiveTimer - dt).coerceAtLeast(0f),
        recoilKick = (actor.recoilKick - dt * 6.5f).coerceAtLeast(0f),
        hitFlash = (actor.hitFlash - dt * 5.0f).coerceAtLeast(0f),
        muzzleFlash = (actor.muzzleFlash - dt * 11.0f).coerceAtLeast(0f)
    )

    private fun decayVisualFeedbackLocked(dt: Float) {
        screenShake = (screenShake - dt * 3.8f).coerceAtLeast(0f)
        damageVignette = (damageVignette - dt * 2.4f).coerceAtLeast(0f)
        hitMarkerAlpha = (hitMarkerAlpha - dt * 3.6f).coerceAtLeast(0f)
    }

    private fun spawnProjectileLocked(
        owner: CombatantState,
        isFriendly: Boolean,
        originX: Float,
        originZ: Float,
        yawDeg: Float
    ) {
        val weapon = EconomyCatalog.weaponById(owner.equippedWeaponId)
        val skin = SkinCatalog.byId(owner.equippedSkinId)
        val bonusDmg = if (owner.abilityActiveTimer > 0f && skin.ability == AbilityType.BLAZE_SURGE) 12 else 0
        val mythicDmg = if (skin.isMythic) MythicPerks.BONUS_DAMAGE else 0
        val levelDmg = if (owner.isLocal) (localSkinLevel.coerceIn(1, 10) - 1) * 2 else 0
        val rad = yawDeg * (PI / 180.0).toFloat()
        val dx = sin(rad)
        val dz = -cos(rad)
        val startX = originX + dx * (ArenaConfig.PLAYER_RADIUS + 0.35f)
        val startZ = originZ + dz * (ArenaConfig.PLAYER_RADIUS + 0.35f)
        projectiles.add(
            ProjectileState(
                id = nextProjectileId++,
                ownerId = owner.id,
                isFriendly = isFriendly,
                x = startX,
                y = 1.24f,
                z = startZ,
                dirX = dx,
                dirZ = dz,
                speed = weapon.boltSpeed,
                damage = weapon.damage + bonusDmg + mythicDmg + levelDmg,
                accentHex = when {
                    bonusDmg > 0 -> 0xFFFF3D5E
                    skin.isMythic -> skin.secondaryHex
                    else -> weapon.accentHex
                },
                lifeRemaining = ArenaConfig.PROJECTILE_LIFETIME_SEC
            )
        )
    }

    private fun updateProjectilesLocked(dt: Float, nowEpochMs: Long) {
        val surviving = mutableListOf<ProjectileState>()

        for (proj in projectiles) {
            val nextLife = proj.lifeRemaining - dt
            if (nextLife <= 0f) continue

            val stepDist = proj.speed * dt
            val nextX = proj.x + proj.dirX * stepDist
            val nextZ = proj.z + proj.dirZ * stepDist

            val envHit = CollisionEngine.traceEnvironment(proj.x, proj.z, nextX, nextZ, obstacles)
            val envT = envHit?.first ?: Float.POSITIVE_INFINITY

            val target = if (proj.isFriendly) opponent else local
            val actorT = CollisionEngine.segmentIntersectsCircle(
                proj.x, proj.z, nextX, nextZ,
                target.posX, target.posZ,
                ArenaConfig.PLAYER_RADIUS + ArenaConfig.PROJECTILE_RADIUS
            ) ?: Float.POSITIVE_INFINITY

            if (actorT <= envT && actorT <= 1f) {
                val hitX = proj.x + (nextX - proj.x) * actorT
                val hitZ = proj.z + (nextZ - proj.z) * actorT
                impacts.add(ImpactEffect(nextImpactId++, hitX, proj.y, hitZ, isHitOnEnemy = proj.isFriendly))
                val scaledDamage = if (!proj.isFriendly && botDifficulty == BotDifficulty.FACIL) {
                    (proj.damage * 0.72f).toInt().coerceAtLeast(8)
                } else proj.damage
                applyDamageLocked(targetIsLocal = !proj.isFriendly, damage = scaledDamage, nowEpochMs = nowEpochMs)
                continue
            }

            if (envHit != null) {
                impacts.add(
                    ImpactEffect(nextImpactId++, envHit.second.x, proj.y, envHit.second.z, isHitOnEnemy = false)
                )
                continue
            }

            surviving.add(proj.copy(x = nextX, z = nextZ, lifeRemaining = nextLife))
        }

        projectiles = surviving
    }

    private fun applyDamageLocked(targetIsLocal: Boolean, damage: Int, nowEpochMs: Long) {
        val victim = if (targetIsLocal) local else opponent
        val shieldAbsorbed = damage.coerceAtMost(victim.shield)
        val hpDamage = damage - shieldAbsorbed
        val updatedVictim = victim.copy(
            shield = (victim.shield - shieldAbsorbed).coerceAtLeast(0),
            hp = (victim.hp - hpDamage).coerceAtLeast(0),
            hitFlash = 1f,
            timeSinceDamage = 0f,
            lastHitAtMs = nowEpochMs,
            lastDamage = damage
        )

        if (targetIsLocal) {
            local = updatedVictim
            damageVignette = 1f
            screenShake = (screenShake + 0.65f).coerceAtMost(1f)
            emitEventLocked(FeedbackEventType.DAMAGE_TAKEN, damage)
        } else {
            opponent = updatedVictim
            local = local.copy(
                shotsHit = local.shotsHit + 1,
                damageDealt = local.damageDealt + damage,
                eliminations = local.eliminations + if (!updatedVictim.isAlive) 1 else 0
            )
            hitMarkerAlpha = 1f
            hitMarkerCritical = !updatedVictim.isAlive
            screenShake = (screenShake + 0.18f).coerceAtMost(1f)
            if (!updatedVictim.isAlive) {
                hitStopRemaining = 0.06f
                if (SkinCatalog.byId(local.equippedSkinId).isMythic) {
                    impacts.add(
                        ImpactEffect(
                            id = nextImpactId++,
                            x = updatedVictim.posX,
                            y = 1.25f,
                            z = updatedVictim.posZ,
                            isHitOnEnemy = true,
                            duration = 0.72f,
                            isMythicKill = true
                        )
                    )
                }
                emitEventLocked(FeedbackEventType.ELIMINATION, damage)
            } else {
                emitEventLocked(FeedbackEventType.HIT_MARKER, damage)
            }
        }
    }

    private fun updateImpactsLocked(dt: Float) {
        val next = mutableListOf<ImpactEffect>()
        for (fx in impacts) {
            val age = fx.age + dt
            if (age < fx.duration) next.add(fx.copy(age = age))
        }
        impacts = next
    }

    private fun resolveRoundByEliminationLocked() {
        when {
            opponent.hp <= 0 && local.hp > 0 -> {
                localScore++
                winnerLabel = "RONDA GANADA"
            }
            local.hp <= 0 && opponent.hp > 0 -> {
                opponentScore++
                winnerLabel = "RONDA PERDIDA"
            }
            else -> winnerLabel = "EMPATE"
        }
        emitEventLocked(FeedbackEventType.ROUND_END, roundNumber)
        val winsNeeded = (maxRounds / 2) + 1
        if (localScore >= winsNeeded || opponentScore >= winsNeeded || roundNumber >= maxRounds) {
            finishMatchLocked()
        } else {
            timer.startRoundEndIntermission()
        }
    }

    private fun resolveRoundByTimeLocked() {
        val localTotal = local.hp + local.shield
        val oppTotal = opponent.hp + opponent.shield
        when {
            localTotal > oppTotal -> {
                localScore++
                winnerLabel = "GANASTE POR VIDA"
            }
            oppTotal > localTotal -> {
                opponentScore++
                winnerLabel = "TIEMPO AGOTADO"
            }
            else -> winnerLabel = "EMPATE"
        }
        emitEventLocked(FeedbackEventType.ROUND_END, roundNumber)
        val winsNeeded = (maxRounds / 2) + 1
        if (localScore >= winsNeeded || opponentScore >= winsNeeded || roundNumber >= maxRounds) {
            finishMatchLocked()
        } else {
            timer.startRoundEndIntermission()
        }
    }

    private fun advanceToNextRoundOrFinishLocked() {
        val winsNeeded = (maxRounds / 2) + 1
        if (localScore >= winsNeeded || opponentScore >= winsNeeded || roundNumber >= maxRounds) {
            finishMatchLocked()
            return
        }
        roundNumber++
        resetRoundPositionsLocked(keepStats = true)
        timer.startCountdown(2.4f)
        emitEventLocked(FeedbackEventType.ROUND_START, roundNumber)
    }

    private fun finishMatchLocked() {
        timer.markFinished()
        winnerLabel = when {
            localScore > opponentScore -> "VICTORIA"
            opponentScore > localScore -> "DERROTA"
            else -> "EMPATE"
        }
        emitEventLocked(FeedbackEventType.MATCH_END, localScore)
    }

    private fun resetRoundPositionsLocked(keepStats: Boolean) {
        val prevShotsFired = if (keepStats) local.shotsFired else 0
        val prevShotsHit = if (keepStats) local.shotsHit else 0
        val prevDamage = if (keepStats) local.damageDealt else 0
        val prevElims = if (keepStats) local.eliminations else 0
        val prevDashes = if (keepStats) local.dashesUsed else 0
        val prevAbilities = if (keepStats) local.abilitiesUsed else 0
        val prevSeq = if (keepStats) local.seq else 0L
        local = createSpawnState(
            id = localId,
            name = localName,
            isLocal = true,
            spawnAtHost = isHost,
            skinId = localSkinId,
            weaponId = localWeaponId,
            accessoryId = localAccessoryId,
            badges = localBadges
        ).copy(
            shotsFired = prevShotsFired,
            shotsHit = prevShotsHit,
            damageDealt = prevDamage,
            eliminations = prevElims,
            dashesUsed = prevDashes,
            abilitiesUsed = prevAbilities,
            seq = prevSeq
        )
        opponent = createSpawnState(
            id = opponentId,
            name = opponentName,
            isLocal = false,
            spawnAtHost = !isHost,
            skinId = opponentSkinId,
            weaponId = opponentWeaponId,
            accessoryId = opponentAccessoryId,
            badges = emptyList()
        )
        projectiles.clear()
        impacts.clear()
        damageVignette = 0f
        hitMarkerAlpha = 0f
        screenShake = 0f
        hitStopRemaining = 0f
    }

    private fun emitEventLocked(type: FeedbackEventType, value: Int = 0) {
        pendingEvents.add(HudFeedbackEvent(nextEventId++, type, value))
    }

    private fun buildSnapshotLocked(): DuelRenderSnapshot = DuelRenderSnapshot(
        theme = theme,
        phase = timer.phase,
        local = local,
        opponent = opponent,
        obstacles = obstacles,
        projectiles = projectiles.toList(),
        impacts = impacts.toList(),
        screenShake = screenShake,
        hitStopRemaining = hitStopRemaining,
        damageVignette = damageVignette,
        hitMarkerAlpha = hitMarkerAlpha,
        hitMarkerCritical = hitMarkerCritical,
        roundNumber = roundNumber,
        maxRounds = maxRounds,
        localScore = localScore,
        opponentScore = opponentScore,
        timerSec = timer.roundRemainingSec,
        countdownSec = timer.countdownRemainingSec,
        winnerLabel = winnerLabel,
        paused = timer.paused,
        pulseTimeSec = pulseTimeSec,
        aimAssistStrength = aimAssistStrength,
        botDifficulty = botDifficulty
    )

    companion object {
        fun normalizeYaw(yaw: Float): Float {
            if (!yaw.isFinite()) return 0f
            var y = yaw % 360f
            if (y < 0f) y += 360f
            return y
        }
    }
}
