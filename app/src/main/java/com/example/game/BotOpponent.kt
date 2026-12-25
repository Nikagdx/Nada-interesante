package com.example.game

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin

data class BotCommand(
    val moveX: Float = 0f,
    val moveZ: Float = 0f,
    val desiredYawDeg: Float = 180f,
    val fire: Boolean = false,
    val reload: Boolean = false,
    val dash: Boolean = false
)

/**
 * Tactical Cyber-Bot opponent with configurable difficulty (Fácil, Normal, Difícil)
 * so new players enjoy fair battles while veterans can push their skills.
 */
class BotOpponent(
    var difficulty: BotDifficulty = BotDifficulty.FACIL
) {
    private var strafeDir: Float = 1f
    private var strafeTimerSec: Float = 1.8f
    private var fireBurstTimer: Float = 0.7f
    private var swayPhase: Float = 0f

    fun decide(dtSec: Float, bot: CombatantState, target: CombatantState): BotCommand {
        swayPhase += dtSec * 1.9f
        strafeTimerSec -= dtSec
        if (strafeTimerSec <= 0f) {
            strafeDir = -strafeDir
            strafeTimerSec = when (difficulty) {
                BotDifficulty.FACIL -> 2.1f
                BotDifficulty.NORMAL -> 1.5f
                BotDifficulty.DIFICIL -> 1.05f
            } + (bot.seq % 3) * 0.35f
        }

        val dx = target.posX - bot.posX
        val dz = target.posZ - bot.posZ
        val dist = hypot(dx, dz).coerceAtLeast(0.01f)
        val hasLos = CollisionEngine.hasLineOfSight(bot.posX, bot.posZ, target.posX, target.posZ)

        // Configurable aim spread makes Easy bots miss naturally instead of laser-locking
        val spreadOffset = sin(swayPhase) * difficulty.aimSpreadDeg
        val desiredYawDeg = ((atan2(dx, -dz) * 180.0 / PI).toFloat() + spreadOffset + 360f) % 360f

        val nx = dx / dist
        val nz = dz / dist
        val perpX = -nz * strafeDir
        val perpZ = nx * strafeDir

        val advance = when {
            !hasLos -> 0.52f
            dist > 11.5f -> 0.60f
            dist < 5.5f -> -0.45f
            else -> 0.06f
        }

        var mx = nx * advance + perpX * if (difficulty == BotDifficulty.FACIL) 0.55f else 0.78f
        var mz = nz * advance + perpZ * if (difficulty == BotDifficulty.FACIL) 0.55f else 0.78f
        val len = hypot(mx, mz)
        if (len > 1f) {
            mx /= len
            mz /= len
        }

        fireBurstTimer -= dtSec
        val fireWindow = when (difficulty) {
            BotDifficulty.FACIL -> 0.22f
            BotDifficulty.NORMAL -> 0.34f
            BotDifficulty.DIFICIL -> 0.48f
        }
        val shouldFire = hasLos && !bot.reloading && bot.ammo > 0 && fireBurstTimer <= fireWindow
        if (fireBurstTimer <= -0.25f) {
            fireBurstTimer = when (difficulty) {
                BotDifficulty.FACIL -> 1.15f
                BotDifficulty.NORMAL -> 0.78f
                BotDifficulty.DIFICIL -> 0.50f
            }
        }

        val shouldReload = bot.ammo <= 2 && !bot.reloading
        val shouldDash = difficulty != BotDifficulty.FACIL && bot.hp < 50 && bot.dashCooldown <= 0f && hasLos && dist < 10f

        return BotCommand(
            moveX = mx,
            moveZ = mz,
            desiredYawDeg = desiredYawDeg,
            fire = shouldFire,
            reload = shouldReload,
            dash = shouldDash
        )
    }
}
