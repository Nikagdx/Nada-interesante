package com.example.game

import androidx.compose.runtime.Immutable

/**
 * Shared geometric and balance constants for Cyberclub Duel PvP.
 */
object ArenaConfig {
    const val ARENA_HALF_SIZE = 16.0f
    const val WALL_HEIGHT = 3.2f
    const val PLAYER_RADIUS = 0.72f
    const val PLAYER_HEIGHT = 1.95f
    const val PROJECTILE_RADIUS = 0.22f
    const val PROJECTILE_SPEED = 36.0f
    const val PROJECTILE_LIFETIME_SEC = 1.35f
    const val MAX_HP = 100
    const val MAX_SHIELD = 50
    const val MAX_AMMO = 12
    const val SHOT_DAMAGE = 22
    const val SHOT_COOLDOWN_SEC = 0.22f
    const val RELOAD_DURATION_SEC = 1.15f
    const val DASH_SPEED = 20.0f
    const val DASH_DURATION_SEC = 0.19f
    const val DASH_COOLDOWN_SEC = 2.4f
    const val MOVE_SPEED = 7.4f
    const val SHIELD_REGEN_DELAY_SEC = 4.0f
    const val SHIELD_REGEN_PER_SEC = 14.0f
    const val ROUND_DURATION_SEC = 90.0f
    const val BETWEEN_ROUND_COUNTDOWN_SEC = 3.0f
    const val MAX_DELTA_SEC = 0.05f
    const val HOST_SPAWN_Z = 10.5f
    const val GUEST_SPAWN_Z = -10.5f
}

@Immutable
data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
)

enum class ArenaTheme(val displayName: String, val accentHex: Long, val secondaryHex: Long) {
    NEON_GRID("Cyber Ciudad", 0xFF00D4FF, 0xFF9D4EDD),
    SOLAR_RIFT("Grieta Solar", 0xFFFFD54F, 0xFFFF3D7F),
    VOID_CORE("Núcleo Vacío", 0xFFB54CFF, 0xFF26F7B2);

    companion object {
        fun fromRaw(raw: String?): ArenaTheme =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NEON_GRID
    }
}

@Immutable
data class ArenaObstacle(
    val id: String,
    val centerX: Float,
    val centerZ: Float,
    val halfWidth: Float,
    val halfDepth: Float,
    val height: Float
) {
    val minX: Float get() = centerX - halfWidth
    val maxX: Float get() = centerX + halfWidth
    val minZ: Float get() = centerZ - halfDepth
    val maxZ: Float get() = centerZ + halfDepth
}

enum class DuelPhase {
    WAITING,
    COUNTDOWN,
    ACTIVE,
    ROUND_END,
    FINISHED;

    companion object {
        fun fromRaw(raw: String?): DuelPhase = when (raw?.lowercase()) {
            "waiting" -> WAITING
            "countdown" -> COUNTDOWN
            "playing", "active" -> ACTIVE
            "round_end" -> ROUND_END
            "finished" -> FINISHED
            else -> WAITING
        }
    }
}

@Immutable
data class CombatantState(
    val id: String = "",
    val name: String = "Agent",
    val isLocal: Boolean = false,
    val posX: Float = 0f,
    val posZ: Float = 0f,
    val velX: Float = 0f,
    val velZ: Float = 0f,
    val yawDeg: Float = 0f,
    val hp: Int = ArenaConfig.MAX_HP,
    val maxHp: Int = ArenaConfig.MAX_HP,
    val shield: Int = ArenaConfig.MAX_SHIELD,
    val maxShield: Int = ArenaConfig.MAX_SHIELD,
    val ammo: Int = ArenaConfig.MAX_AMMO,
    val maxAmmo: Int = ArenaConfig.MAX_AMMO,
    val reloadProgress: Float = 0f,
    val reloading: Boolean = false,
    val dashCooldown: Float = 0f,
    val dashTimer: Float = 0f,
    val fireCooldown: Float = 0f,
    val recoilKick: Float = 0f,
    val hitFlash: Float = 0f,
    val muzzleFlash: Float = 0f,
    val timeSinceDamage: Float = ArenaConfig.SHIELD_REGEN_DELAY_SEC,
    val shotsFired: Int = 0,
    val shotsHit: Int = 0,
    val damageDealt: Int = 0,
    val eliminations: Int = 0,
    val dashesUsed: Int = 0,
    val abilitiesUsed: Int = 0,
    val abilityCooldown: Float = 0f,
    val abilityActiveTimer: Float = 0f,
    val equippedSkinId: String = SkinCatalog.DEFAULT_SKIN_ID,
    val equippedWeaponId: String = "pulse_rifle",
    val equippedAccessoryId: String = "none",
    val animState: CharacterAnimState = CharacterAnimState.COMBAT,
    val badges: List<String> = emptyList(),
    val lastShotAtMs: Long = 0L,
    val lastHitAtMs: Long = 0L,
    val lastDamage: Int = 0,
    val seq: Long = 0L
) {
    val isAlive: Boolean get() = hp > 0
}

@Immutable
data class ProjectileState(
    val id: Long,
    val ownerId: String,
    val isFriendly: Boolean,
    val x: Float,
    val y: Float,
    val z: Float,
    val dirX: Float,
    val dirZ: Float,
    val speed: Float = ArenaConfig.PROJECTILE_SPEED,
    val damage: Int = ArenaConfig.SHOT_DAMAGE,
    val accentHex: Long = 0xFF00D4FF,
    val lifeRemaining: Float
)

@Immutable
data class ImpactEffect(
    val id: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val isHitOnEnemy: Boolean,
    val age: Float = 0f,
    val duration: Float = 0.36f,
    val isMythicKill: Boolean = false
) {
    val progress: Float get() = (age / duration).coerceIn(0f, 1f)
}

enum class FeedbackEventType {
    LOCAL_SHOT,
    HIT_MARKER,
    ELIMINATION,
    DAMAGE_TAKEN,
    DASH,
    ABILITY_ACTIVATED,
    RELOAD_START,
    RELOAD_COMPLETE,
    ROUND_START,
    ROUND_END,
    MATCH_END
}

@Immutable
data class HudFeedbackEvent(
    val id: Long,
    val type: FeedbackEventType,
    val value: Int = 0
)

@Immutable
data class DuelRenderSnapshot(
    val theme: ArenaTheme = ArenaTheme.NEON_GRID,
    val phase: DuelPhase = DuelPhase.COUNTDOWN,
    val local: CombatantState = CombatantState(isLocal = true, posZ = ArenaConfig.HOST_SPAWN_Z),
    val opponent: CombatantState = CombatantState(isLocal = false, posZ = ArenaConfig.GUEST_SPAWN_Z, yawDeg = 180f),
    val obstacles: List<ArenaObstacle> = ArenaLayout.standardObstacles,
    val projectiles: List<ProjectileState> = emptyList(),
    val impacts: List<ImpactEffect> = emptyList(),
    val screenShake: Float = 0f,
    val hitStopRemaining: Float = 0f,
    val damageVignette: Float = 0f,
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerCritical: Boolean = false,
    val roundNumber: Int = 1,
    val maxRounds: Int = 3,
    val localScore: Int = 0,
    val opponentScore: Int = 0,
    val timerSec: Float = ArenaConfig.ROUND_DURATION_SEC,
    val countdownSec: Float = ArenaConfig.BETWEEN_ROUND_COUNTDOWN_SEC,
    val winnerLabel: String = "",
    val paused: Boolean = false,
    val pulseTimeSec: Float = 0f,
    val aimAssistStrength: Float = 0.45f,
    val botDifficulty: BotDifficulty = BotDifficulty.FACIL
)

object ArenaLayout {
    val standardObstacles: List<ArenaObstacle> = listOf(
        // Central cyber-core pylon
        ArenaObstacle(id = "center_core", centerX = 0f, centerZ = 0f, halfWidth = 1.6f, halfDepth = 1.6f, height = 2.8f),
        // Four symmetrical angled cover bunkers
        ArenaObstacle(id = "nw_bunker", centerX = -6.2f, centerZ = -4.6f, halfWidth = 2.1f, halfDepth = 0.85f, height = 1.75f),
        ArenaObstacle(id = "ne_bunker", centerX = 6.2f, centerZ = -4.6f, halfWidth = 2.1f, halfDepth = 0.85f, height = 1.75f),
        ArenaObstacle(id = "sw_bunker", centerX = -6.2f, centerZ = 4.6f, halfWidth = 2.1f, halfDepth = 0.85f, height = 1.75f),
        ArenaObstacle(id = "se_bunker", centerX = 6.2f, centerZ = 4.6f, halfWidth = 2.1f, halfDepth = 0.85f, height = 1.75f),
        // Flank conduit pillars
        ArenaObstacle(id = "west_conduit", centerX = -10.5f, centerZ = 0f, halfWidth = 0.9f, halfDepth = 2.2f, height = 2.3f),
        ArenaObstacle(id = "east_conduit", centerX = 10.5f, centerZ = 0f, halfWidth = 0.9f, halfDepth = 2.2f, height = 2.3f)
    )
}
