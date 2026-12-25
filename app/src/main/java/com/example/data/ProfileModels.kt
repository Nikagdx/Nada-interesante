package com.example.data

import androidx.annotation.Keep
import com.example.game.BotDifficulty
import com.example.game.EconomyCatalog
import com.example.game.RankCatalog
import com.example.game.SkinCatalog
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PlayerBadge(val label: String, val colorHex: Long) {
    OWNER("OWNER", 0xFFFFD54F),
    ADMIN("ADMIN", 0xFFFF6B3D),
    MOD("MOD", 0xFF39FFB8),
    CREADOR("CREADOR", 0xFFB54CFF),
    VERIFICADO("VERIFICADO", 0xFF00D4FF);

    companion object {
        fun fromRaw(raw: String?): PlayerBadge? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

object CodeAudience {
    const val TODOS = "TODOS"
    const val MOD = "MOD"
    const val ADMIN = "ADMIN"
    const val OWNER = "OWNER"
    val ALL: List<String> = listOf(TODOS, MOD, ADMIN, OWNER)

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase()) {
        MOD -> MOD
        ADMIN -> ADMIN
        OWNER -> OWNER
        else -> TODOS
    }

    fun canUse(audience: String?, badges: List<PlayerBadge>, isOwnerSession: Boolean): Boolean {
        val norm = normalize(audience)
        val hasOwner = isOwnerSession || PlayerBadge.OWNER in badges
        val hasAdmin = hasOwner || PlayerBadge.ADMIN in badges
        val hasMod = hasAdmin || PlayerBadge.MOD in badges
        return when (norm) {
            OWNER -> hasOwner
            ADMIN -> hasAdmin
            MOD -> hasMod
            else -> true
        }
    }

    fun requiredLabel(audience: String?): String = when (normalize(audience)) {
        OWNER -> "OWNER"
        ADMIN -> "ADMIN"
        MOD -> "MOD"
        else -> "TODOS"
    }
}

/**
 * Single authoritative Owner identity check.
 * Core Owner emails (fxrnxntelles@gmail.com, itachigdx@gmail.com), chosen allowlisted emails,
 * and profiles granted the permanent OWNER badge keep administrative access safely.
 */
object OwnerPolicy {
    const val OWNER_EMAIL = "fxrnxntelles@gmail.com"
    const val CO_OWNER_EMAIL = "itachigdx@gmail.com"
    val PROTECTED_OWNER_EMAILS: Set<String> = setOf(OWNER_EMAIL, CO_OWNER_EMAIL)

    private val EMAIL_REGEX = Regex("^[^/\\s]+@[^/\\s]+\\.[^/\\s]+$")

    fun normalizeEmail(email: String?): String = email?.trim()?.lowercase().orEmpty()

    fun isValidEmailFormat(email: String?): Boolean {
        val clean = normalizeEmail(email)
        return clean.length in 5..120 && EMAIL_REGEX.matches(clean)
    }

    fun isProtectedOwnerEmail(email: String?, emailVerified: Boolean): Boolean {
        if (!emailVerified) return false
        val clean = normalizeEmail(email)
        return clean.isNotEmpty() && clean in PROTECTED_OWNER_EMAILS
    }

    fun isVerifiedOwner(email: String?, emailVerified: Boolean): Boolean =
        isProtectedOwnerEmail(email, emailVerified)

    fun hasOwnerAccess(
        email: String?,
        emailVerified: Boolean,
        badges: List<String>,
        isAllowlisted: Boolean = false
    ): Boolean {
        if (isProtectedOwnerEmail(email, emailVerified)) return true
        if (emailVerified && isAllowlisted) return true
        return badges.any { PlayerBadge.fromRaw(it) == PlayerBadge.OWNER }
    }

    fun isProtectedOwnerAccount(email: String?, badges: List<String>): Boolean {
        val clean = normalizeEmail(email)
        if (clean in PROTECTED_OWNER_EMAILS) return true
        return badges.any { PlayerBadge.fromRaw(it) == PlayerBadge.OWNER }
    }

    fun mergePermanentOwnerBadges(currentBadges: List<String>): List<String> =
        (currentBadges.mapNotNull { PlayerBadge.fromRaw(it)?.name } +
            listOf(PlayerBadge.OWNER.name, PlayerBadge.CREADOR.name, PlayerBadge.VERIFICADO.name))
            .distinct()
            .take(10)
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "CyberPlayer",
    val avatarUri: String = "",
    val level: Long = 1L,
    val xp: Long = 0L,
    val coins: Long = 600L,
    val diamonds: Long = 45L,
    val passTier: Long = 1L,
    val passXp: Long = 0L,
    val passPremium: Boolean = false,
    val equippedSkinId: String = SkinCatalog.DEFAULT_SKIN_ID,
    val equippedWeaponId: String = "pulse_rifle",
    val equippedAccessoryId: String = "none",
    val equippedEmoteId: String = "emote_wave",
    val ownedSkinIds: List<String> = SkinCatalog.STARTER_SKIN_IDS,
    val ownedWeaponIds: List<String> = listOf("pulse_rifle"),
    val ownedAccessoryIds: List<String> = listOf("none"),
    val ownedEmoteIds: List<String> = listOf("emote_wave"),
    val emoteWheelIds: List<String> = listOf("emote_wave", "", "", "", "", ""),
    val skinLevels: Map<String, Long> = emptyMap(),
    val claimedPassTiers: List<String> = emptyList(),
    val claimedMissionIds: List<String> = emptyList(),
    val claimedEventIds: List<String> = emptyList(),
    val redeemedCodes: List<String> = emptyList(),
    val badges: List<String> = emptyList(),
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val matchesPlayed: Long = 0L,
    val eliminations: Long = 0L,
    val totalShots: Long = 0L,
    val totalHits: Long = 0L,
    val abilitiesUsed: Long = 0L,
    val dashesUsed: Long = 0L,
    val creatorRewardClaimed: Boolean = false,
    val aimAssistStrength: Double = 0.45,
    val aimSensitivity: Double = 0.30,
    val botDifficulty: String = BotDifficulty.FACIL.name,
    val monthlyRankPoints: Long = 0L,
    val monthlyWins: Long = 0L,
    val monthlyMatches: Long = 0L,
    val rankMonth: String = "",
    val banned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accuracyPct: Int
        get() = if (totalShots <= 0L) 0 else ((totalHits.toDouble() / totalShots.toDouble()) * 100.0).toInt().coerceIn(0, 100)

    val xpToNextLevel: Long get() = 250L + (level.coerceAtLeast(1L) - 1L) * 100L
    val xpToNextPassTier: Long get() = 180L

    fun parsedBotDifficulty(): BotDifficulty = BotDifficulty.fromRaw(botDifficulty)

    fun effectiveBadges(isOwnerSession: Boolean): List<PlayerBadge> {
        val set = LinkedHashSet<PlayerBadge>()
        if (isOwnerSession) {
            set.add(PlayerBadge.OWNER)
            set.add(PlayerBadge.CREADOR)
            set.add(PlayerBadge.VERIFICADO)
        }
        badges.forEach { raw -> PlayerBadge.fromRaw(raw)?.let { set.add(it) } }
        return set.toList()
    }

    fun skinLevelOf(skinId: String): Int {
        val canonical = SkinCatalog.canonicalId(skinId)
        return (skinLevels[canonical] ?: 1L).toInt().coerceIn(1, 10)
    }

    fun sanitized(): PlayerProfile {
        val safeOwnedEmotes = (ownedEmoteIds + "emote_wave").distinct()
        val safeWheel = (0 until EconomyCatalog.EMOTE_WHEEL_SIZE).map { idx ->
            val raw = emoteWheelIds.getOrNull(idx).orEmpty()
            if (raw.isNotBlank() && raw in safeOwnedEmotes) raw else ""
        }.let { list ->
            if (list.all { it.isBlank() }) listOf("emote_wave", "", "", "", "", "") else list
        }
        val activeMonth = RankCatalog.currentMonthKey()
        val sameMonth = rankMonth == activeMonth
        return copy(
            email = email.trim().lowercase().take(120),
            displayName = displayName.trim().ifBlank { "CyberPlayer" }.take(24),
            equippedSkinId = SkinCatalog.byId(equippedSkinId).id,
            equippedWeaponId = EconomyCatalog.weaponById(equippedWeaponId).id,
            equippedAccessoryId = EconomyCatalog.accessoryById(equippedAccessoryId).id,
            equippedEmoteId = EconomyCatalog.emoteById(equippedEmoteId).id,
            ownedSkinIds = (ownedSkinIds.map { SkinCatalog.canonicalId(it) } + SkinCatalog.STARTER_SKIN_IDS).distinct(),
            ownedWeaponIds = (ownedWeaponIds + "pulse_rifle").distinct(),
            ownedAccessoryIds = (ownedAccessoryIds + "none").distinct(),
            ownedEmoteIds = safeOwnedEmotes,
            emoteWheelIds = safeWheel,
            skinLevels = skinLevels.entries
                .associate { (k, v) -> SkinCatalog.canonicalId(k) to v.coerceIn(1L, 10L) }
                .filterValues { it > 1L },
            coins = coins.coerceAtLeast(0L),
            diamonds = diamonds.coerceAtLeast(0L),
            level = level.coerceIn(1L, 999L),
            passTier = passTier.coerceIn(1L, 20L),
            aimAssistStrength = aimAssistStrength.coerceIn(0.0, 1.0),
            aimSensitivity = aimSensitivity.coerceIn(0.12, 0.75),
            monthlyRankPoints = if (sameMonth) monthlyRankPoints.coerceAtLeast(0L) else 0L,
            monthlyWins = if (sameMonth) monthlyWins.coerceAtLeast(0L) else 0L,
            monthlyMatches = if (sameMonth) monthlyMatches.coerceAtLeast(0L) else 0L,
            rankMonth = activeMonth
        )
    }

    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val s = sanitized()
        val base = mutableMapOf<String, Any>(
            "userId" to s.userId,
            "email" to s.email,
            "displayName" to s.displayName,
            "avatarUri" to s.avatarUri.take(500),
            "level" to s.level,
            "xp" to s.xp,
            "coins" to s.coins,
            "diamonds" to s.diamonds,
            "passTier" to s.passTier,
            "passXp" to s.passXp,
            "passPremium" to s.passPremium,
            "equippedSkinId" to s.equippedSkinId,
            "equippedWeaponId" to s.equippedWeaponId,
            "equippedAccessoryId" to s.equippedAccessoryId,
            "equippedEmoteId" to s.equippedEmoteId,
            "ownedSkinIds" to s.ownedSkinIds.take(40),
            "ownedWeaponIds" to s.ownedWeaponIds.take(20),
            "ownedAccessoryIds" to s.ownedAccessoryIds.take(20),
            "ownedEmoteIds" to s.ownedEmoteIds.take(30),
            "emoteWheelIds" to s.emoteWheelIds.take(EconomyCatalog.EMOTE_WHEEL_SIZE),
            "skinLevels" to s.skinLevels,
            "claimedPassTiers" to s.claimedPassTiers.take(50),
            "claimedMissionIds" to s.claimedMissionIds.take(40),
            "claimedEventIds" to s.claimedEventIds.take(40),
            "redeemedCodes" to s.redeemedCodes.take(50),
            "badges" to s.badges.take(10),
            "wins" to s.wins,
            "losses" to s.losses,
            "draws" to s.draws,
            "matchesPlayed" to s.matchesPlayed,
            "eliminations" to s.eliminations,
            "totalShots" to s.totalShots,
            "totalHits" to s.totalHits,
            "abilitiesUsed" to s.abilitiesUsed,
            "dashesUsed" to s.dashesUsed,
            "creatorRewardClaimed" to s.creatorRewardClaimed,
            "aimAssistStrength" to s.aimAssistStrength,
            "aimSensitivity" to s.aimSensitivity,
            "botDifficulty" to s.parsedBotDifficulty().name,
            "monthlyRankPoints" to s.monthlyRankPoints,
            "monthlyWins" to s.monthlyWins,
            "monthlyMatches" to s.monthlyMatches,
            "rankMonth" to s.rankMonth,
            "banned" to s.banned,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            base["createdAt"] = FieldValue.serverTimestamp()
        }
        return base
    }
}

@Keep
@IgnoreExtraProperties
data class MailMessageDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val senderName: String = "CYBERCLUB",
    val coins: Long = 0L,
    val diamonds: Long = 0L,
    val skinId: String = "",
    val weaponId: String = "",
    val accessoryId: String = "",
    val claimed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RedeemCodeDoc(
    @DocumentId val id: String = "",
    val code: String = "",
    val description: String = "",
    val coins: Long = 0L,
    val diamonds: Long = 0L,
    val skinId: String = "",
    val audience: String = CodeAudience.TODOS,
    val maxUses: Long = 1000L,
    val usedCount: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EventDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val badgeText: String = "ACTIVO",
    val coinReward: Long = 0L,
    val diamondReward: Long = 0L,
    val skinRewardId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShopPriceOverrideDoc(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val coinPrice: Long = 0L,
    val diamondPrice: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RankingEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "CyberPlayer",
    val monthKey: String = "",
    val rankPoints: Long = 0L,
    val wins: Long = 0L,
    val matchesPlayed: Long = 0L,
    val level: Long = 1L,
    val equippedSkinId: String = SkinCatalog.DEFAULT_SKIN_ID,
    val badges: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.trim().ifBlank { "CyberPlayer" }.take(24),
        "monthKey" to monthKey,
        "rankPoints" to rankPoints.coerceAtLeast(0L),
        "wins" to wins.coerceAtLeast(0L),
        "matchesPlayed" to matchesPlayed.coerceAtLeast(0L),
        "level" to level.coerceIn(1L, 999L),
        "equippedSkinId" to SkinCatalog.byId(equippedSkinId).id,
        "badges" to badges.take(10),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class OwnerAllowlistDoc(
    @DocumentId val id: String = "",
    val email: String = "",
    val addedBy: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
