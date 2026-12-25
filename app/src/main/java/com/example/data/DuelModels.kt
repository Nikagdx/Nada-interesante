package com.example.data

import androidx.annotation.Keep
import com.example.game.ArenaConfig
import com.example.game.ArenaTheme
import com.example.game.DuelPhase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore model for `/duels/{duelId}`.
 * Never write `"id"` into maps — `@DocumentId` populates it from snapshot metadata.
 */
@Keep
@IgnoreExtraProperties
data class DuelRoomDoc(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val guestId: String = "",
    val guestName: String = "",
    val memberUids: List<String> = emptyList(),
    val code: String = "",
    val status: String = "waiting",
    val roundNumber: Long = 1L,
    val maxRounds: Long = 3L,
    val hostScore: Long = 0L,
    val guestScore: Long = 0L,
    val roundEndsAtMs: Long = 0L,
    val winnerId: String = "",
    val arenaTheme: String = ArenaTheme.NEON_GRID.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedPhase(): DuelPhase = DuelPhase.fromRaw(status)
    fun parsedTheme(): ArenaTheme = ArenaTheme.fromRaw(arenaTheme)
    fun safeRoundNumber(): Int = roundNumber.toInt().coerceIn(1, 5)
    fun safeMaxRounds(): Int = if (maxRounds.toInt() == 5) 5 else 3
    fun safeHostScore(): Int = hostScore.toInt().coerceIn(0, 5)
    fun safeGuestScore(): Int = guestScore.toInt().coerceIn(0, 5)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "hostId" to hostId,
        "hostName" to hostName.ifBlank { "Agent" }.take(32),
        "guestId" to "",
        "guestName" to "",
        "memberUids" to listOf(hostId),
        "code" to code,
        "status" to "waiting",
        "roundNumber" to 1L,
        "maxRounds" to if (maxRounds == 5L) 5L else 3L,
        "hostScore" to 0L,
        "guestScore" to 0L,
        "roundEndsAtMs" to 0L,
        "winnerId" to "",
        "arenaTheme" to ArenaTheme.fromRaw(arenaTheme).name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

/**
 * Firestore model for `/duels/{duelId}/players/{playerId}`.
 */
@Keep
@IgnoreExtraProperties
data class PlayerCombatDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberUids: List<String> = emptyList(),
    val displayName: String = "Agent",
    val posX: Double = 0.0,
    val posZ: Double = ArenaConfig.HOST_SPAWN_Z.toDouble(),
    val yawDeg: Double = 0.0,
    val hp: Long = ArenaConfig.MAX_HP.toLong(),
    val shield: Long = ArenaConfig.MAX_SHIELD.toLong(),
    val ammo: Long = ArenaConfig.MAX_AMMO.toLong(),
    val seq: Long = 0L,
    val lastShotAtMs: Long = 0L,
    val lastHitAtMs: Long = 0L,
    val lastDamage: Long = 0L,
    val shotsFired: Long = 0L,
    val shotsHit: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "memberUids" to memberUids.take(2),
        "displayName" to displayName.ifBlank { "Agent" }.take(32),
        "posX" to posX.coerceIn(-18.0, 18.0),
        "posZ" to posZ.coerceIn(-18.0, 18.0),
        "yawDeg" to yawDeg.coerceIn(-360.0, 360.0),
        "hp" to hp.coerceIn(0L, 100L),
        "shield" to shield.coerceIn(0L, 50L),
        "ammo" to ammo.coerceIn(0L, 18L),
        "seq" to seq.coerceAtLeast(0L),
        "lastShotAtMs" to lastShotAtMs.coerceAtLeast(0L),
        "lastHitAtMs" to lastHitAtMs.coerceAtLeast(0L),
        "lastDamage" to lastDamage.coerceIn(0L, 100L),
        "shotsFired" to shotsFired.coerceIn(0L, 9999L),
        "shotsHit" to shotsHit.coerceIn(0L, 9999L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        /**
         * Safe raw-map coercion helper preventing Long-to-Int ClassCastException.
         */
        fun safeInt(raw: Any?, fallback: Int = 0): Int =
            (raw as? Number)?.toInt() ?: fallback

        fun safeLong(raw: Any?, fallback: Long = 0L): Long =
            (raw as? Number)?.toLong() ?: fallback

        fun safeDouble(raw: Any?, fallback: Double = 0.0): Double =
            (raw as? Number)?.toDouble() ?: fallback

        fun fromRawMap(docId: String, data: Map<String, Any?>?): PlayerCombatDoc {
            if (data == null) return PlayerCombatDoc(id = docId)
            val members = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String }?.take(2) ?: emptyList()
            return PlayerCombatDoc(
                id = docId,
                userId = (data["userId"] as? String).orEmpty(),
                memberUids = members,
                displayName = ((data["displayName"] as? String) ?: "Agent").ifBlank { "Agent" },
                posX = safeDouble(data["posX"], 0.0).coerceIn(-18.0, 18.0),
                posZ = safeDouble(data["posZ"], 0.0).coerceIn(-18.0, 18.0),
                yawDeg = safeDouble(data["yawDeg"], 0.0).coerceIn(-360.0, 360.0),
                hp = safeLong(data["hp"], 100L).coerceIn(0L, 100L),
                shield = safeLong(data["shield"], 50L).coerceIn(0L, 50L),
                ammo = safeLong(data["ammo"], 12L).coerceIn(0L, 18L),
                seq = safeLong(data["seq"], 0L).coerceAtLeast(0L),
                lastShotAtMs = safeLong(data["lastShotAtMs"], 0L).coerceAtLeast(0L),
                lastHitAtMs = safeLong(data["lastHitAtMs"], 0L).coerceAtLeast(0L),
                lastDamage = safeLong(data["lastDamage"], 0L).coerceIn(0L, 100L),
                shotsFired = safeLong(data["shotsFired"], 0L).coerceAtLeast(0L),
                shotsHit = safeLong(data["shotsHit"], 0L).coerceAtLeast(0L),
                updatedAt = data["updatedAt"] as? Timestamp
            )
        }
    }
}

/**
 * Firestore model for `/users/{userId}/stats/{statId}`.
 */
@Keep
@IgnoreExtraProperties
data class UserStatsDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val totalHits: Long = 0L,
    val totalShots: Long = 0L,
    val currentStreak: Long = 0L,
    val bestStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accuracyPct: Int
        get() = if (totalShots <= 0L) 0 else ((totalHits.toDouble() / totalShots.toDouble()) * 100.0).toInt().coerceIn(0, 100)
}
