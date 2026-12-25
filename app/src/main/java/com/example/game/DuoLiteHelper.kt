package com.example.game

import kotlin.math.abs

/**
 * Shared validation and normalization helpers for 6-character team codes
 * matching the Firestore `isValidRoomCode` rule (`^[A-Z0-9]{6}$`).
 */
object TeamCodeUtils {
    const val CODE_LENGTH = 6

    fun normalize(raw: String): String =
        raw.trim().uppercase().filter { it.isLetterOrDigit() && it.code < 128 }.take(CODE_LENGTH)

    fun isValid(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length != CODE_LENGTH) return false
        return trimmed.all { it.isLetterOrDigit() && it.code < 128 }
    }
}

data class SyncSample(
    val posX: Float,
    val posZ: Float,
    val yawDeg: Float,
    val hp: Int,
    val shield: Int,
    val ammo: Int,
    val shotsFired: Int,
    val shotsHit: Int,
    val timestampMs: Long
)

/**
 * Lightweight delta filter used by Dúo Lite mode to reduce Firestore write rate
 * and mobile data consumption when a player stands still or hasn't changed state.
 */
object DuoLiteSyncFilter {
    const val STANDARD_INTERVAL_MS = 110L
    const val LITE_INTERVAL_MS = 160L
    const val HEARTBEAT_MS = 650L
    private const val MIN_POS_DELTA = 0.08f
    private const val MIN_YAW_DELTA_DEG = 2.5f

    fun intervalMs(isDuoLite: Boolean): Long =
        if (isDuoLite) LITE_INTERVAL_MS else STANDARD_INTERVAL_MS

    fun shouldPush(last: SyncSample?, current: SyncSample, isDuoLite: Boolean): Boolean {
        if (!isDuoLite || last == null) return true
        if (current.timestampMs - last.timestampMs >= HEARTBEAT_MS) return true
        if (current.hp != last.hp ||
            current.shield != last.shield ||
            current.ammo != last.ammo ||
            current.shotsFired != last.shotsFired ||
            current.shotsHit != last.shotsHit
        ) {
            return true
        }
        val moved = abs(current.posX - last.posX) >= MIN_POS_DELTA ||
            abs(current.posZ - last.posZ) >= MIN_POS_DELTA
        val yawDelta = abs(current.yawDeg - last.yawDeg)
        val wrappedYaw = minOf(yawDelta, 360f - yawDelta)
        return moved || wrappedYaw >= MIN_YAW_DELTA_DEG
    }
}
