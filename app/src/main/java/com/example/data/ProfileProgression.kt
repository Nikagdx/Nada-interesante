package com.example.data

import com.example.game.BundleDefinition
import com.example.game.EconomyCatalog
import com.example.game.GameEventDefinition
import com.example.game.MissionDefinition
import com.example.game.MissionStatKey
import com.example.game.PassTierReward
import com.example.game.RankCatalog
import com.example.game.SkinCatalog

/**
 * Pure, unit-testable state transitions for Cyberclub progression, shop purchases,
 * battle pass leveling, mission claims, mail rewards, and redeem codes.
 */
object ProfileProgression {

    const val PREMIUM_PASS_DIAMONDS = 650L
    const val PASS_TIER_DIAMONDS = 120L
    const val MAX_PASS_TIER = 20L
    const val MAX_SKIN_LEVEL = 10

    fun skinUpgradeCost(currentLevel: Int): Long {
        val lvl = currentLevel.coerceIn(1, MAX_SKIN_LEVEL)
        return when (lvl) {
            1 -> 300L
            2 -> 650L
            3 -> 1100L
            4 -> 1700L
            5 -> 2500L
            6 -> 3500L
            7 -> 4800L
            8 -> 6400L
            9 -> 8500L
            else -> 0L
        }
    }

    fun upgradeSkin(profile: PlayerProfile, skinId: String): Result<PlayerProfile> {
        val canonical = SkinCatalog.canonicalId(skinId)
        if (canonical !in profile.ownedSkinIds) {
            return Result.failure(IllegalStateException("Desbloquea este personaje primero con diamantes."))
        }
        val currentLevel = profile.skinLevelOf(canonical)
        if (currentLevel >= MAX_SKIN_LEVEL) {
            return Result.failure(IllegalStateException("¡Este personaje ya está al nivel máximo ($MAX_SKIN_LEVEL)!"))
        }
        val cost = skinUpgradeCost(currentLevel)
        if (profile.coins < cost) {
            return Result.failure(IllegalStateException("Necesitas $cost monedas para mejorar a NV.${currentLevel + 1}."))
        }
        val updatedLevels = profile.skinLevels.toMutableMap().apply {
            put(canonical, (currentLevel + 1).toLong())
        }
        return Result.success(
            profile.copy(
                coins = profile.coins - cost,
                skinLevels = updatedLevels
            ).sanitized()
        )
    }

    fun missionProgress(profile: PlayerProfile, mission: MissionDefinition): Long = when (mission.statKey) {
        MissionStatKey.MATCHES_PLAYED -> profile.matchesPlayed
        MissionStatKey.WINS -> profile.wins
        MissionStatKey.ELIMINATIONS -> profile.eliminations
        MissionStatKey.SHOTS_HIT -> profile.totalHits
        MissionStatKey.ABILITIES_USED -> profile.abilitiesUsed
        MissionStatKey.DASHES_USED -> profile.dashesUsed
    }

    fun applyXp(profile: PlayerProfile, gainXp: Long, gainPassXp: Long): PlayerProfile {
        var lvl = profile.level.coerceAtLeast(1L)
        var xp = profile.xp + gainXp.coerceAtLeast(0L)
        var needed = 250L + (lvl - 1L) * 100L
        while (xp >= needed && lvl < 999L) {
            xp -= needed
            lvl++
            needed = 250L + (lvl - 1L) * 100L
        }

        var tier = profile.passTier.coerceIn(1L, 20L)
        var passXp = profile.passXp + gainPassXp.coerceAtLeast(0L)
        while (passXp >= profile.xpToNextPassTier && tier < 20L) {
            passXp -= profile.xpToNextPassTier
            tier++
        }
        return profile.copy(level = lvl, xp = xp, passTier = tier, passXp = passXp)
    }

    fun recordMatchEnd(
        profile: PlayerProfile,
        won: Boolean,
        isDraw: Boolean,
        hits: Int,
        shots: Int,
        eliminations: Int,
        abilitiesUsed: Int,
        dashesUsed: Int
    ): PlayerProfile {
        val isMythic = SkinCatalog.byId(profile.equippedSkinId).isMythic
        val baseCoins = if (won) 140L else if (isDraw) 70L else 45L
        val baseDiamonds = if (won) 8L else if (isDraw) 2L else 1L
        val baseXp = if (won) 140L else 70L
        val basePassXp = if (won) 110L else 55L
        val baseRankPts = RankCatalog.rankPointsForMatch(won, isDraw, eliminations)

        val rewardCoins = if (isMythic) kotlin.math.round(baseCoins * com.example.game.MythicPerks.COIN_MULTIPLIER).toLong() else baseCoins
        val rewardDiamonds = if (isMythic) {
            baseDiamonds + if (won) com.example.game.MythicPerks.BONUS_WIN_DIAMONDS else com.example.game.MythicPerks.BONUS_OTHER_DIAMONDS
        } else {
            baseDiamonds
        }
        val gainXp = if (isMythic) kotlin.math.round(baseXp * com.example.game.MythicPerks.XP_MULTIPLIER).toLong() else baseXp
        val gainPassXp = if (isMythic) kotlin.math.round(basePassXp * com.example.game.MythicPerks.XP_MULTIPLIER).toLong() else basePassXp
        val gainRankPts = if (isMythic) kotlin.math.round(baseRankPts * com.example.game.MythicPerks.XP_MULTIPLIER).toLong() else baseRankPts

        val activeMonth = RankCatalog.currentMonthKey()
        val sameMonth = profile.rankMonth == activeMonth
        val updated = profile.copy(
            wins = profile.wins + if (won) 1L else 0L,
            losses = profile.losses + if (!won && !isDraw) 1L else 0L,
            draws = profile.draws + if (isDraw) 1L else 0L,
            matchesPlayed = profile.matchesPlayed + 1L,
            eliminations = profile.eliminations + eliminations.toLong().coerceAtLeast(0L),
            totalHits = profile.totalHits + hits.toLong().coerceAtLeast(0L),
            totalShots = profile.totalShots + shots.toLong().coerceAtLeast(0L),
            abilitiesUsed = profile.abilitiesUsed + abilitiesUsed.toLong().coerceAtLeast(0L),
            dashesUsed = profile.dashesUsed + dashesUsed.toLong().coerceAtLeast(0L),
            coins = profile.coins + rewardCoins,
            diamonds = profile.diamonds + rewardDiamonds,
            monthlyRankPoints = (if (sameMonth) profile.monthlyRankPoints else 0L) + gainRankPts,
            monthlyWins = (if (sameMonth) profile.monthlyWins else 0L) + if (won) 1L else 0L,
            monthlyMatches = (if (sameMonth) profile.monthlyMatches else 0L) + 1L,
            rankMonth = activeMonth
        )
        return applyXp(updated, gainXp, gainPassXp).sanitized()
    }

    fun buyWithCurrency(
        profile: PlayerProfile,
        itemType: String,
        itemId: String,
        costCoins: Int,
        costDiamonds: Int,
        useDiamonds: Boolean
    ): Result<PlayerProfile> {
        val owned = when (itemType) {
            "skin" -> itemId in profile.ownedSkinIds
            "weapon" -> itemId in profile.ownedWeaponIds
            "accessory" -> itemId in profile.ownedAccessoryIds
            "emote" -> itemId in profile.ownedEmoteIds
            else -> false
        }
        if (owned) return Result.failure(IllegalStateException("Ya posees este artículo."))

        if (itemType == "skin" && !useDiamonds) {
            return Result.failure(IllegalStateException("Las skins solo se desbloquean con diamantes."))
        }

        val updatedCurrency = if (useDiamonds) {
            if (costDiamonds <= 0 || profile.diamonds < costDiamonds) {
                return Result.failure(IllegalStateException("Diamantes insuficientes."))
            }
            profile.copy(diamonds = profile.diamonds - costDiamonds)
        } else {
            if (costCoins <= 0 || profile.coins < costCoins) {
                return Result.failure(IllegalStateException("Monedas insuficientes."))
            }
            profile.copy(coins = profile.coins - costCoins)
        }

        val next = when (itemType) {
            "skin" -> updatedCurrency.copy(
                ownedSkinIds = (updatedCurrency.ownedSkinIds + itemId).distinct(),
                equippedSkinId = SkinCatalog.byId(itemId).id
            )
            "weapon" -> updatedCurrency.copy(
                ownedWeaponIds = (updatedCurrency.ownedWeaponIds + itemId).distinct(),
                equippedWeaponId = EconomyCatalog.weaponById(itemId).id
            )
            "accessory" -> updatedCurrency.copy(
                ownedAccessoryIds = (updatedCurrency.ownedAccessoryIds + itemId).distinct(),
                equippedAccessoryId = EconomyCatalog.accessoryById(itemId).id
            )
            "emote" -> {
                val emoteId = EconomyCatalog.emoteById(itemId).id
                val nextWheel = autoAssignEmoteToWheel(updatedCurrency.emoteWheelIds, emoteId)
                updatedCurrency.copy(
                    ownedEmoteIds = (updatedCurrency.ownedEmoteIds + emoteId).distinct(),
                    equippedEmoteId = emoteId,
                    emoteWheelIds = nextWheel
                )
            }
            else -> updatedCurrency
        }
        return Result.success(next.sanitized())
    }

    fun autoAssignEmoteToWheel(currentWheel: List<String>, emoteId: String): List<String> {
        val padded = (0 until EconomyCatalog.EMOTE_WHEEL_SIZE).map { idx ->
            currentWheel.getOrNull(idx).orEmpty()
        }.toMutableList()
        if (emoteId in padded) return padded
        val emptyIdx = padded.indexOfFirst { it.isBlank() }
        if (emptyIdx >= 0) {
            padded[emptyIdx] = emoteId
        }
        return padded
    }

    fun equipEmoteInWheel(profile: PlayerProfile, slotIndex: Int, emoteId: String): Result<PlayerProfile> {
        if (slotIndex !in 0 until EconomyCatalog.EMOTE_WHEEL_SIZE) {
            return Result.failure(IllegalArgumentException("Ranura inválida."))
        }
        val cleanId = emoteId.trim()
        if (cleanId.isNotBlank() && cleanId !in profile.ownedEmoteIds) {
            return Result.failure(IllegalStateException("Desbloquea este emote primero para equiparlo en la rueda."))
        }
        val updatedWheel = (0 until EconomyCatalog.EMOTE_WHEEL_SIZE).map { idx ->
            profile.emoteWheelIds.getOrNull(idx).orEmpty()
        }.toMutableList()
        // Prevent duplicates across the wheel: if already in another slot, swap cleanly.
        if (cleanId.isNotBlank()) {
            val existingIdx = updatedWheel.indexOf(cleanId)
            if (existingIdx >= 0 && existingIdx != slotIndex) {
                updatedWheel[existingIdx] = updatedWheel[slotIndex]
            }
        }
        updatedWheel[slotIndex] = cleanId
        val primaryEmote = if (cleanId.isNotBlank()) cleanId else profile.equippedEmoteId
        return Result.success(
            profile.copy(
                emoteWheelIds = updatedWheel,
                equippedEmoteId = primaryEmote
            ).sanitized()
        )
    }

    fun buyBundle(profile: PlayerProfile, bundle: BundleDefinition): Result<PlayerProfile> {
        if (profile.diamonds < bundle.diamondPrice) {
            return Result.failure(IllegalStateException("Necesitas ${bundle.diamondPrice} diamantes."))
        }
        val next = profile.copy(
            diamonds = profile.diamonds - bundle.diamondPrice,
            coins = profile.coins + bundle.bonusCoins,
            ownedSkinIds = (profile.ownedSkinIds + bundle.skinIds).distinct(),
            ownedWeaponIds = (profile.ownedWeaponIds + bundle.weaponIds).distinct(),
            ownedAccessoryIds = (profile.ownedAccessoryIds + bundle.accessoryIds).distinct(),
            equippedSkinId = bundle.skinIds.firstOrNull() ?: profile.equippedSkinId
        )
        return Result.success(next.sanitized())
    }

    fun claimPassReward(profile: PlayerProfile, reward: PassTierReward, isPremiumTrack: Boolean): Result<PlayerProfile> {
        if (profile.passTier < reward.tier) {
            return Result.failure(IllegalStateException("Alcanza el nivel ${reward.tier} primero."))
        }
        if (isPremiumTrack && !profile.passPremium) {
            return Result.failure(IllegalStateException("Desbloquea el Pase Premium primero."))
        }
        val claimKey = "${if (isPremiumTrack) "P" else "F"}_${reward.tier}"
        if (claimKey in profile.claimedPassTiers) {
            return Result.failure(IllegalStateException("Recompensa ya reclamada."))
        }
        val skinId = if (isPremiumTrack) reward.premiumSkinId else reward.freeSkinId
        val weaponId = if (isPremiumTrack) reward.premiumWeaponId else null
        val accId = if (isPremiumTrack) reward.premiumAccessoryId else null
        val emoteId = if (isPremiumTrack) reward.premiumEmoteId else reward.freeEmoteId
        val next = profile.copy(
            coins = profile.coins + if (isPremiumTrack) reward.premiumCoins else reward.freeCoins,
            diamonds = profile.diamonds + if (isPremiumTrack) reward.premiumDiamonds else reward.freeDiamonds,
            ownedSkinIds = if (skinId != null) (profile.ownedSkinIds + skinId).distinct() else profile.ownedSkinIds,
            ownedWeaponIds = if (weaponId != null) (profile.ownedWeaponIds + weaponId).distinct() else profile.ownedWeaponIds,
            ownedAccessoryIds = if (accId != null) (profile.ownedAccessoryIds + accId).distinct() else profile.ownedAccessoryIds,
            ownedEmoteIds = if (emoteId != null) (profile.ownedEmoteIds + emoteId).distinct() else profile.ownedEmoteIds,
            emoteWheelIds = if (emoteId != null) autoAssignEmoteToWheel(profile.emoteWheelIds, emoteId) else profile.emoteWheelIds,
            claimedPassTiers = (profile.claimedPassTiers + claimKey).distinct()
        )
        return Result.success(next.sanitized())
    }

    fun buyPassTiers(profile: PlayerProfile, count: Int): Result<PlayerProfile> {
        if (count <= 0) {
            return Result.failure(IllegalArgumentException("Selecciona al menos 1 nivel."))
        }
        val currentTier = profile.passTier.coerceIn(1L, MAX_PASS_TIER)
        if (currentTier >= MAX_PASS_TIER) {
            return Result.failure(IllegalStateException("Ya alcanzaste el nivel máximo del pase (20)."))
        }
        val actualCount = count.toLong().coerceAtMost(MAX_PASS_TIER - currentTier)
        val totalCost = actualCount * PASS_TIER_DIAMONDS
        if (profile.diamonds < totalCost) {
            val label = if (actualCount == 1L) "nivel" else "niveles"
            return Result.failure(IllegalStateException("Necesitas $totalCost diamantes para comprar $actualCount $label."))
        }
        val newTier = (currentTier + actualCount).coerceAtMost(MAX_PASS_TIER)
        val next = profile.copy(
            diamonds = profile.diamonds - totalCost,
            passTier = newTier,
            passXp = if (newTier >= MAX_PASS_TIER) 0L else profile.passXp
        )
        return Result.success(next.sanitized())
    }

    fun claimMission(profile: PlayerProfile, mission: MissionDefinition): Result<PlayerProfile> {
        if (mission.id in profile.claimedMissionIds) {
            return Result.failure(IllegalStateException("Misión ya reclamada."))
        }
        if (missionProgress(profile, mission) < mission.target) {
            return Result.failure(IllegalStateException("Aún no completas esta misión."))
        }
        val next = applyXp(
            profile.copy(
                coins = profile.coins + mission.coinReward,
                diamonds = profile.diamonds + mission.diamondReward,
                claimedMissionIds = (profile.claimedMissionIds + mission.id).distinct()
            ),
            gainXp = 80L,
            gainPassXp = mission.passXpReward.toLong()
        )
        return Result.success(next.sanitized())
    }

    fun claimEvent(profile: PlayerProfile, event: GameEventDefinition): Result<PlayerProfile> {
        if (event.id in profile.claimedEventIds) {
            return Result.failure(IllegalStateException("Evento ya reclamado."))
        }
        val next = profile.copy(
            coins = profile.coins + event.coinReward,
            diamonds = profile.diamonds + event.diamondReward,
            ownedSkinIds = if (!event.skinRewardId.isNullOrBlank()) {
                (profile.ownedSkinIds + event.skinRewardId).distinct()
            } else profile.ownedSkinIds,
            claimedEventIds = (profile.claimedEventIds + event.id).distinct()
        )
        return Result.success(next.sanitized())
    }

    fun applyMailReward(profile: PlayerProfile, mail: MailMessageDoc): PlayerProfile = profile.copy(
        coins = profile.coins + mail.coins,
        diamonds = profile.diamonds + mail.diamonds,
        ownedSkinIds = if (mail.skinId.isNotBlank()) (profile.ownedSkinIds + mail.skinId).distinct() else profile.ownedSkinIds,
        ownedWeaponIds = if (mail.weaponId.isNotBlank()) (profile.ownedWeaponIds + mail.weaponId).distinct() else profile.ownedWeaponIds,
        ownedAccessoryIds = if (mail.accessoryId.isNotBlank()) (profile.ownedAccessoryIds + mail.accessoryId).distinct() else profile.ownedAccessoryIds
    ).sanitized()

    /**
     * Merges local Guest progress cleanly into the linked Google account without losing earned items,
     * currencies, battle pass progress, rank points, or custom display name/avatar.
     */
    fun mergeGuestIntoAccount(
        account: PlayerProfile,
        guest: PlayerProfile,
        isNewCloudAccount: Boolean
    ): PlayerProfile {
        val acc = account.sanitized()
        val g = guest.sanitized()
        val mergedSkinLevels = (acc.skinLevels.keys + g.skinLevels.keys).associateWith { key ->
            maxOf(acc.skinLevels[key] ?: 1L, g.skinLevels[key] ?: 1L)
        }
        val mergedCoins = if (isNewCloudAccount) {
            maxOf(acc.coins, g.coins)
        } else {
            acc.coins + (g.coins - 600L).coerceAtLeast(0L)
        }
        val mergedDiamonds = if (isNewCloudAccount) {
            maxOf(acc.diamonds, g.diamonds)
        } else {
            acc.diamonds + (g.diamonds - 45L).coerceAtLeast(0L)
        }
        val customGuestName = g.displayName.trim()
        val keepGuestName = customGuestName.length >= 2 &&
            !customGuestName.equals("Invitado", ignoreCase = true) &&
            (isNewCloudAccount || acc.displayName.equals("CyberPlayer", ignoreCase = true))

        val mergedName = if (keepGuestName) customGuestName else acc.displayName
        val mergedAvatar = if (acc.avatarUri.isBlank() && g.avatarUri.isNotBlank()) g.avatarUri else acc.avatarUri

        val activeMonth = com.example.game.RankCatalog.currentMonthKey()
        val sameMonthGuestPoints = if (g.rankMonth == activeMonth) g.monthlyRankPoints else 0L
        val sameMonthGuestWins = if (g.rankMonth == activeMonth) g.monthlyWins else 0L
        val sameMonthGuestMatches = if (g.rankMonth == activeMonth) g.monthlyMatches else 0L

        return acc.copy(
            displayName = mergedName,
            avatarUri = mergedAvatar,
            coins = mergedCoins,
            diamonds = mergedDiamonds,
            level = maxOf(acc.level, g.level),
            xp = maxOf(acc.xp, g.xp),
            passTier = maxOf(acc.passTier, g.passTier),
            passXp = maxOf(acc.passXp, g.passXp),
            passPremium = acc.passPremium || g.passPremium,
            equippedSkinId = if (isNewCloudAccount) g.equippedSkinId else acc.equippedSkinId,
            equippedWeaponId = if (isNewCloudAccount) g.equippedWeaponId else acc.equippedWeaponId,
            equippedAccessoryId = if (isNewCloudAccount) g.equippedAccessoryId else acc.equippedAccessoryId,
            equippedEmoteId = if (isNewCloudAccount) g.equippedEmoteId else acc.equippedEmoteId,
            ownedSkinIds = (acc.ownedSkinIds + g.ownedSkinIds).distinct(),
            ownedWeaponIds = (acc.ownedWeaponIds + g.ownedWeaponIds).distinct(),
            ownedAccessoryIds = (acc.ownedAccessoryIds + g.ownedAccessoryIds).distinct(),
            ownedEmoteIds = (acc.ownedEmoteIds + g.ownedEmoteIds).distinct(),
            skinLevels = mergedSkinLevels,
            claimedPassTiers = (acc.claimedPassTiers + g.claimedPassTiers).distinct(),
            claimedMissionIds = (acc.claimedMissionIds + g.claimedMissionIds).distinct(),
            claimedEventIds = (acc.claimedEventIds + g.claimedEventIds).distinct(),
            redeemedCodes = (acc.redeemedCodes + g.redeemedCodes).distinct(),
            wins = acc.wins + g.wins,
            losses = acc.losses + g.losses,
            draws = acc.draws + g.draws,
            matchesPlayed = acc.matchesPlayed + g.matchesPlayed,
            eliminations = acc.eliminations + g.eliminations,
            totalShots = acc.totalShots + g.totalShots,
            totalHits = acc.totalHits + g.totalHits,
            abilitiesUsed = acc.abilitiesUsed + g.abilitiesUsed,
            dashesUsed = acc.dashesUsed + g.dashesUsed,
            monthlyRankPoints = if (isNewCloudAccount) maxOf(acc.monthlyRankPoints, sameMonthGuestPoints) else acc.monthlyRankPoints + sameMonthGuestPoints,
            monthlyWins = if (isNewCloudAccount) maxOf(acc.monthlyWins, sameMonthGuestWins) else acc.monthlyWins + sameMonthGuestWins,
            monthlyMatches = if (isNewCloudAccount) maxOf(acc.monthlyMatches, sameMonthGuestMatches) else acc.monthlyMatches + sameMonthGuestMatches
        ).sanitized()
    }
}
