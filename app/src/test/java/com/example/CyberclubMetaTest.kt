package com.example

import com.example.data.OwnerPolicy
import com.example.data.PlayerProfile
import com.example.data.ProfileProgression
import com.example.game.BotDifficulty
import com.example.game.DuelPhase
import com.example.game.DuoLiteSyncFilter
import com.example.game.EconomyCatalog
import com.example.game.GameSimulation
import com.example.game.PlayerInputFrame
import com.example.game.SkinCatalog
import com.example.game.SkinRarity
import com.example.game.SyncSample
import com.example.game.TeamCodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CyberclubMetaTest {

    @Test
    fun `all 34 roblox anime skins including 10 mythic skins are unique with Ryu and Kami as only free starters`() {
        assertEquals(34, SkinCatalog.all.size)
        val uniqueSilhouettes = SkinCatalog.all.map { it.silhouette }.toSet()
        assertEquals(34, uniqueSilhouettes.size)
        assertEquals(10, SkinCatalog.all.count { it.rarity == SkinRarity.MITICA })

        val starters = SkinCatalog.all.filter { it.isFreeDefault }.map { it.id }.toSet()
        assertEquals(setOf("ryu", "kami"), starters)
        assertEquals("ryu", SkinCatalog.DEFAULT_SKIN_ID)

        // All non-starter skins must be DIAMOND ONLY (no coin bypass)
        val paidSkins = SkinCatalog.all.filterNot { it.isFreeDefault }
        assertTrue(paidSkins.all { it.defaultCoinPrice == 0 && it.defaultDiamondPrice > 0 })

        // Verify difficulty curve: Común < Rara < Épica < Legendaria < Especial < Mítica
        val maxComun = paidSkins.filter { it.rarity == SkinRarity.COMUN }.maxOf { it.defaultDiamondPrice }
        val minRara = paidSkins.filter { it.rarity == SkinRarity.RARA }.minOf { it.defaultDiamondPrice }
        val maxRara = paidSkins.filter { it.rarity == SkinRarity.RARA }.maxOf { it.defaultDiamondPrice }
        val minEpica = paidSkins.filter { it.rarity == SkinRarity.EPICA }.minOf { it.defaultDiamondPrice }
        val maxEpica = paidSkins.filter { it.rarity == SkinRarity.EPICA }.maxOf { it.defaultDiamondPrice }
        val minLeg = paidSkins.filter { it.rarity == SkinRarity.LEGENDARIA }.minOf { it.defaultDiamondPrice }
        val maxLeg = paidSkins.filter { it.rarity == SkinRarity.LEGENDARIA }.maxOf { it.defaultDiamondPrice }
        val minEsp = paidSkins.filter { it.rarity == SkinRarity.ESPECIAL }.minOf { it.defaultDiamondPrice }
        val maxEsp = paidSkins.filter { it.rarity == SkinRarity.ESPECIAL }.maxOf { it.defaultDiamondPrice }
        val minMit = paidSkins.filter { it.rarity == SkinRarity.MITICA }.minOf { it.defaultDiamondPrice }
        assertTrue(maxComun < minRara)
        assertTrue(maxRara < minEpica)
        assertTrue(maxEpica < minLeg)
        assertTrue(maxLeg < minEsp)
        assertTrue(maxEsp < minMit)

        // Legacy IDs still resolve cleanly
        assertEquals("izumi", SkinCatalog.byId("neon_drift").id)
        assertEquals("senpai_dark", SkinCatalog.byId("shadow_x").id)
        assertEquals("crimson_emperor", SkinCatalog.byId("crimson_emperor").id)
        assertEquals("blood_valkyrie", SkinCatalog.byId("blood_valkyrie").id)
        assertEquals("aurora_diva", SkinCatalog.byId("aurora_diva").id)
        assertEquals("obsidian_knight", SkinCatalog.byId("obsidian_knight").id)
        assertEquals("neon_skater", SkinCatalog.byId("neon_skater").id)
        assertEquals("azure_scout", SkinCatalog.byId("azure_scout").id)

        val migrated = PlayerProfile(
            userId = "legacy",
            equippedSkinId = "neon_drift",
            ownedSkinIds = listOf("neon_drift", "shadow_x", "demon_ryu", "demon_king")
        ).sanitized()
        assertEquals("izumi", migrated.equippedSkinId)
        assertTrue("ryu" in migrated.ownedSkinIds && "kami" in migrated.ownedSkinIds)
    }

    @Test
    fun `owner verification protects both fxrnxntelles and itachigdx and supports delegated owners`() {
        assertTrue(OwnerPolicy.isVerifiedOwner("fxrnxntelles@gmail.com", true))
        assertTrue(OwnerPolicy.isVerifiedOwner("FXRNXNTELLES@GMAIL.COM", true))
        assertTrue(OwnerPolicy.isVerifiedOwner("itachigdx@gmail.com", true))
        assertTrue(OwnerPolicy.isVerifiedOwner("ITACHIGDX@gmail.com", true))
        assertFalse(OwnerPolicy.isVerifiedOwner("fxrnxntelles@gmail.com", false))
        assertFalse(OwnerPolicy.isVerifiedOwner("itachigdx@gmail.com", false))
        assertFalse(OwnerPolicy.isVerifiedOwner("other@gmail.com", true))
        assertFalse(OwnerPolicy.isVerifiedOwner(null, true))

        // Delegated user via allowlist or OWNER badge keeps Owner access and cannot lose OWNER
        assertTrue(OwnerPolicy.hasOwnerAccess("amigo@gmail.com", true, emptyList(), isAllowlisted = true))
        assertTrue(OwnerPolicy.hasOwnerAccess("user@gmail.com", true, listOf("OWNER"), isAllowlisted = false))
        assertFalse(OwnerPolicy.hasOwnerAccess("user@gmail.com", true, listOf("CREADOR"), isAllowlisted = false))

        assertTrue(OwnerPolicy.isProtectedOwnerAccount("itachigdx@gmail.com", emptyList()))
        assertTrue(OwnerPolicy.isProtectedOwnerAccount("user@gmail.com", listOf("OWNER")))
        assertFalse(OwnerPolicy.isProtectedOwnerAccount("user@gmail.com", listOf("CREADOR")))

        val merged = OwnerPolicy.mergePermanentOwnerBadges(listOf("CREADOR"))
        assertTrue("OWNER" in merged && "CREADOR" in merged && "VERIFICADO" in merged)
    }

    @Test
    fun `skins are diamond only and coins are strictly for upgrades and cosmetics`() {
        val start = PlayerProfile(userId = "u1", coins = 10000L, diamonds = 1000L)
        // Coins CANNOT unlock skins anymore
        val coinAttempt = ProfileProgression.buyWithCurrency(
            profile = start,
            itemType = "skin",
            itemId = "shadow_girl",
            costCoins = 500,
            costDiamonds = 680,
            useDiamonds = false
        )
        assertTrue(coinAttempt.isFailure)

        // Diamonds DO unlock skins and auto-equip
        val diamAttempt = ProfileProgression.buyWithCurrency(
            profile = start,
            itemType = "skin",
            itemId = "shadow_girl",
            costCoins = 0,
            costDiamonds = 680,
            useDiamonds = true
        )
        assertTrue(diamAttempt.isSuccess)
        val unlocked = diamAttempt.getOrThrow()
        assertEquals(320L, unlocked.diamonds)
        assertTrue("shadow_girl" in unlocked.ownedSkinIds)
        assertEquals("shadow_girl", unlocked.equippedSkinId)

        // Coin upgrade increases owned character level from 1 -> 2 -> 3
        val up2 = ProfileProgression.upgradeSkin(unlocked, "ryu").getOrThrow()
        assertEquals(2, up2.skinLevelOf("ryu"))
        assertEquals(10000L - ProfileProgression.skinUpgradeCost(1), up2.coins)
        val up3 = ProfileProgression.upgradeSkin(up2, "ryu").getOrThrow()
        assertEquals(3, up3.skinLevelOf("ryu"))

        // Cannot upgrade a locked skin
        assertTrue(ProfileProgression.upgradeSkin(unlocked, "crimson_emperor").isFailure)
    }

    @Test
    fun `battle pass has 20 tiers and claim respects tier unlock and premium flag`() {
        assertEquals(20, EconomyCatalog.passTiers.size)
        val start = PlayerProfile(userId = "u1", passTier = 1L, passPremium = false)
        assertTrue(ProfileProgression.claimPassReward(start, EconomyCatalog.passTiers[0], isPremiumTrack = false).isSuccess)
        assertTrue(ProfileProgression.claimPassReward(start, EconomyCatalog.passTiers[0], isPremiumTrack = true).isFailure)
        assertTrue(ProfileProgression.claimPassReward(start, EconomyCatalog.passTiers[4], isPremiumTrack = false).isFailure)
    }

    @Test
    fun `buying battle pass tiers deducts diamonds clamps at max tier and checks balance`() {
        val start = PlayerProfile(userId = "u1", passTier = 3L, passXp = 75L, diamonds = 500L)
        val oneTier = ProfileProgression.buyPassTiers(start, 1).getOrThrow()
        assertEquals(4L, oneTier.passTier)
        assertEquals(75L, oneTier.passXp)
        assertEquals(500L - ProfileProgression.PASS_TIER_DIAMONDS, oneTier.diamonds)

        val tooPoor = ProfileProgression.buyPassTiers(PlayerProfile(userId = "u1", passTier = 1L, diamonds = 50L), 1)
        assertTrue(tooPoor.isFailure)

        val nearMax = PlayerProfile(userId = "u1", passTier = 18L, passXp = 120L, diamonds = 1000L)
        val clamped = ProfileProgression.buyPassTiers(nearMax, 5).getOrThrow()
        assertEquals(20L, clamped.passTier)
        assertEquals(0L, clamped.passXp)
        assertEquals(1000L - (2L * ProfileProgression.PASS_TIER_DIAMONDS), clamped.diamonds)

        val alreadyMax = ProfileProgression.buyPassTiers(clamped, 1)
        assertTrue(alreadyMax.isFailure)
    }

    @Test
    fun `match progression awards harder grind rewards and advances missions`() {
        val start = PlayerProfile(userId = "u1", coins = 0L, diamonds = 0L, matchesPlayed = 1L)
        val after = ProfileProgression.recordMatchEnd(
            profile = start,
            won = true,
            isDraw = false,
            hits = 12,
            shots = 16,
            eliminations = 2,
            abilitiesUsed = 3,
            dashesUsed = 5
        )
        assertEquals(2L, after.matchesPlayed)
        assertEquals(1L, after.wins)
        assertEquals(140L, after.coins)
        assertEquals(8L, after.diamonds)
        assertTrue(ProfileProgression.claimMission(after, EconomyCatalog.missions.first()).isSuccess)
    }

    @Test
    fun `special ability activates reduced cooldown with upgraded skin level`() {
        val simBase = GameSimulation(
            isBotMatch = true,
            isHost = true,
            localSkinId = "rayo_storm",
            localWeaponId = "plasma_smg",
            localSkinLevel = 1,
            botDifficulty = BotDifficulty.FACIL
        )
        val simUpgraded = GameSimulation(
            isBotMatch = true,
            isHost = true,
            localSkinId = "rayo_storm",
            localWeaponId = "plasma_smg",
            localSkinLevel = 6,
            botDifficulty = BotDifficulty.FACIL
        )
        repeat(65) {
            simBase.step(0.05f, PlayerInputFrame())
            simUpgraded.step(0.05f, PlayerInputFrame())
        }
        assertEquals(DuelPhase.ACTIVE, simBase.snapshot().phase)
        assertEquals(18, simBase.snapshot().local.maxAmmo)

        simBase.step(0.04f, PlayerInputFrame(abilityPressed = true))
        simUpgraded.step(0.04f, PlayerInputFrame(abilityPressed = true))
        assertTrue(simUpgraded.snapshot().local.abilityCooldown < simBase.snapshot().local.abilityCooldown)
        assertEquals(1, simUpgraded.snapshot().local.abilitiesUsed)
    }

    @Test
    fun `duo lite validates team codes and skips redundant idle sync packets`() {
        assertTrue(TeamCodeUtils.isValid("ab12cd"))
        assertEquals("AB12CD", TeamCodeUtils.normalize("  ab12-cd! "))
        assertFalse(TeamCodeUtils.isValid("AB12"))
        assertFalse(TeamCodeUtils.isValid("AB12-D"))

        val base = SyncSample(0f, 10f, 0f, 100, 50, 12, 0, 0, 1_000L)
        val idle = base.copy(posX = 0.02f, yawDeg = 1.0f, timestampMs = 1_160L)
        val moved = base.copy(posX = 0.5f, timestampMs = 1_160L)
        val hit = base.copy(hp = 78, timestampMs = 1_160L)
        val heartbeat = base.copy(timestampMs = 1_700L)

        assertTrue(DuoLiteSyncFilter.shouldPush(null, base, isDuoLite = true))
        assertFalse(DuoLiteSyncFilter.shouldPush(base, idle, isDuoLite = true))
        assertTrue(DuoLiteSyncFilter.shouldPush(base, idle, isDuoLite = false))
        assertTrue(DuoLiteSyncFilter.shouldPush(base, moved, isDuoLite = true))
        assertTrue(DuoLiteSyncFilter.shouldPush(base, hit, isDuoLite = true))
        assertTrue(DuoLiteSyncFilter.shouldPush(base, heartbeat, isDuoLite = true))
    }

    @Test
    fun `hud controls layout clamps bounds cleanly`() {
        val custom = com.example.ui.HudControlsLayout.default()
            .update(com.example.ui.HudControlId.FIRE) {
                it.copy(offsetXdp = -52f, offsetYdp = 999f, scale = 2.5f, alpha = 0.1f)
            }
            .update(com.example.ui.HudControlId.JOYSTICK) {
                it.copy(offsetXdp = 40f, offsetYdp = -24f, scale = 1.25f, alpha = 0.72f)
            }

        val fire = custom.get(com.example.ui.HudControlId.FIRE)
        val joy = custom.get(com.example.ui.HudControlId.JOYSTICK)

        assertEquals(-52f, fire.offsetXdp, 0.01f)
        assertEquals(com.example.ui.HudControlPlacement.MAX_OFFSET_Y, fire.offsetYdp, 0.01f)
        assertEquals(com.example.ui.HudControlPlacement.MAX_SCALE, fire.scale, 0.01f)
        assertEquals(com.example.ui.HudControlPlacement.MIN_ALPHA, fire.alpha, 0.01f)

        assertEquals(40f, joy.offsetXdp, 0.01f)
        assertEquals(-24f, joy.offsetYdp, 0.01f)
        assertEquals(1.25f, joy.scale, 0.01f)
        assertEquals(0.72f, joy.alpha, 0.01f)
    }

    @Test
    fun `random match selector filters self hosted occupied and non waiting rooms`() {
        val rooms = listOf(
            com.example.data.DuelRoomDoc(id = "r_self", hostId = "me", status = "waiting", guestId = ""),
            com.example.data.DuelRoomDoc(id = "r_full", hostId = "other1", status = "waiting", guestId = "busy"),
            com.example.data.DuelRoomDoc(id = "r_playing", hostId = "other2", status = "playing", guestId = ""),
            com.example.data.DuelRoomDoc(id = "r_open_1", hostId = "other3", status = "waiting", guestId = ""),
            com.example.data.DuelRoomDoc(id = "r_open_2", hostId = "other4", status = "waiting", guestId = "")
        )
        val picked = com.example.data.RandomMatchSelector.pickCandidates(rooms, "me", kotlin.random.Random(42))
        assertEquals(2, picked.size)
        assertTrue(picked.all { it.id == "r_open_1" || it.id == "r_open_2" })
    }

    @Test
    fun `emotes catalog has 14 distinct emotes with 6-slot wheel auto-assign and swap`() {
        assertEquals(14, EconomyCatalog.emotes.size)
        assertEquals(14, EconomyCatalog.emotes.map { it.style }.toSet().size)
        assertEquals(1, EconomyCatalog.emotes.count { it.isFreeDefault })
        assertEquals(6, EconomyCatalog.EMOTE_WHEEL_SIZE)

        val start = PlayerProfile(userId = "u1", coins = 12000L, diamonds = 500L, passTier = 7L, passPremium = true)
        assertEquals("emote_wave", start.emoteWheelIds[0])

        val bought = ProfileProgression.buyWithCurrency(
            profile = start,
            itemType = "emote",
            itemId = "emote_dance",
            costCoins = 8800,
            costDiamonds = 460,
            useDiamonds = false
        ).getOrThrow()
        assertEquals(3200L, bought.coins)
        assertTrue("emote_dance" in bought.ownedEmoteIds)
        assertEquals("emote_dance", bought.equippedEmoteId)
        assertEquals("emote_dance", bought.emoteWheelIds[1])

        // Cannot assign a locked emote into the wheel
        assertTrue(ProfileProgression.equipEmoteInWheel(bought, 2, "emote_fire").isFailure)

        // Swapping an already equipped emote avoids duplicates
        val swapped = ProfileProgression.equipEmoteInWheel(bought, 0, "emote_dance").getOrThrow()
        assertEquals("emote_dance", swapped.emoteWheelIds[0])
        assertEquals("emote_wave", swapped.emoteWheelIds[1])

        val tier3Free = EconomyCatalog.passTiers.first { it.tier == 3 }
        val claimedFree = ProfileProgression.claimPassReward(swapped, tier3Free, isPremiumTrack = false).getOrThrow()
        assertTrue("emote_clap" in claimedFree.ownedEmoteIds)
        assertTrue("emote_clap" in claimedFree.emoteWheelIds)

        val tier14Prem = EconomyCatalog.passTiers.first { it.tier == 14 }
        assertTrue(ProfileProgression.claimPassReward(claimedFree, tier14Prem, isPremiumTrack = true).isFailure)
        val claimedCrown = ProfileProgression.claimPassReward(
            claimedFree.copy(passTier = 14L),
            tier14Prem,
            isPremiumTrack = true
        ).getOrThrow()
        assertTrue("emote_crown" in claimedCrown.ownedEmoteIds)
    }

    @Test
    fun `rank catalog defines 7 competitive tiers with smooth progress and month formatting`() {
        val ranks = com.example.game.RankCatalog.tiers
        assertEquals(7, ranks.size)
        assertEquals("bronce", com.example.game.RankCatalog.rankFor(0).id)
        assertEquals("plata", com.example.game.RankCatalog.rankFor(150).id)
        assertEquals("oro", com.example.game.RankCatalog.rankFor(350).id)
        assertEquals("platino", com.example.game.RankCatalog.rankFor(600).id)
        assertEquals("diamante", com.example.game.RankCatalog.rankFor(900).id)
        assertEquals("maestro", com.example.game.RankCatalog.rankFor(1300).id)
        assertEquals("leyenda", com.example.game.RankCatalog.rankFor(1800).id)
        assertEquals("leyenda", com.example.game.RankCatalog.rankFor(4000).id)

        assertEquals(0.5f, com.example.game.RankCatalog.progressFor(75).progressToNext, 0.01f)
        assertEquals(1f, com.example.game.RankCatalog.progressFor(2500).progressToNext, 0.01f)
        assertEquals("Enero 2026", com.example.game.RankCatalog.formatMonthSpanish("2026-01"))
        assertEquals("Diciembre 2026", com.example.game.RankCatalog.formatMonthSpanish("2026-12"))

        assertEquals(41L, com.example.game.RankCatalog.rankPointsForMatch(won = true, isDraw = false, eliminations = 2))
        assertEquals(15L, com.example.game.RankCatalog.rankPointsForMatch(won = false, isDraw = true, eliminations = 1))
        assertEquals(4L, com.example.game.RankCatalog.rankPointsForMatch(won = false, isDraw = false, eliminations = 0))
    }

    @Test
    fun `match progression awards rank points and resets counters on month rollover`() {
        val currentMonth = com.example.game.RankCatalog.currentMonthKey()
        val stale = PlayerProfile(
            userId = "u1",
            displayName = "   CyberLegendNombreSuperLargoExtra12345   ",
            monthlyRankPoints = 950L,
            monthlyWins = 12L,
            monthlyMatches = 20L,
            rankMonth = "2020-01"
        )
        val sanitized = stale.sanitized()
        assertEquals(24, sanitized.displayName.length)
        assertEquals(0L, sanitized.monthlyRankPoints)
        assertEquals(0L, sanitized.monthlyWins)
        assertEquals(0L, sanitized.monthlyMatches)
        assertEquals(currentMonth, sanitized.rankMonth)

        val afterMatch = ProfileProgression.recordMatchEnd(
            profile = stale,
            won = true,
            isDraw = false,
            hits = 10,
            shots = 12,
            eliminations = 3,
            abilitiesUsed = 1,
            dashesUsed = 2
        )
        assertEquals(currentMonth, afterMatch.rankMonth)
        assertEquals(44L, afterMatch.monthlyRankPoints)
        assertEquals(1L, afterMatch.monthlyWins)
        assertEquals(1L, afterMatch.monthlyMatches)
    }

    @Test
    fun `guest account migration preserves earned items currencies and stats for new and existing google accounts`() {
        val guest = PlayerProfile(
            userId = "guest_local",
            displayName = "ShadowInvitado",
            coins = 2100L,
            diamonds = 195L,
            level = 4L,
            wins = 3L,
            matchesPlayed = 5L,
            ownedSkinIds = listOf("ryu", "kami", "shadow_girl"),
            skinLevels = mapOf("ryu" to 4L),
            monthlyRankPoints = 120L,
            rankMonth = com.example.game.RankCatalog.currentMonthKey()
        )
        val newAccount = PlayerProfile(userId = "google_uid_1", displayName = "CyberPlayer")
        val mergedNew = ProfileProgression.mergeGuestIntoAccount(newAccount, guest, isNewCloudAccount = true)
        assertEquals("google_uid_1", mergedNew.userId)
        assertEquals("ShadowInvitado", mergedNew.displayName)
        assertEquals(2100L, mergedNew.coins)
        assertEquals(195L, mergedNew.diamonds)
        assertEquals(4L, mergedNew.level)
        assertTrue("shadow_girl" in mergedNew.ownedSkinIds)
        assertEquals(4, mergedNew.skinLevelOf("ryu"))
        assertEquals(120L, mergedNew.monthlyRankPoints)

        val existingAccount = PlayerProfile(
            userId = "google_uid_2",
            displayName = "CyberVet",
            coins = 5000L,
            diamonds = 400L,
            wins = 10L,
            matchesPlayed = 15L,
            ownedSkinIds = listOf("ryu", "kami", "rayo_storm")
        )
        val mergedExisting = ProfileProgression.mergeGuestIntoAccount(existingAccount, guest, isNewCloudAccount = false)
        assertEquals("CyberVet", mergedExisting.displayName)
        assertEquals(5000L + (2100L - 600L), mergedExisting.coins)
        assertEquals(400L + (195L - 45L), mergedExisting.diamonds)
        assertEquals(13L, mergedExisting.wins)
        assertEquals(20L, mergedExisting.matchesPlayed)
        assertTrue("shadow_girl" in mergedExisting.ownedSkinIds && "rayo_storm" in mergedExisting.ownedSkinIds)
    }

    @Test
    fun `mythic skins grant 125 hp 70 shield faster cooldown and boosted match rewards`() {
        val simMythic = GameSimulation(
            isBotMatch = true,
            isHost = true,
            localSkinId = "king_chaos",
            localWeaponId = "pulse_rifle",
            localSkinLevel = 1,
            botDifficulty = BotDifficulty.FACIL
        )
        val snap = simMythic.snapshot()
        assertEquals(125, snap.local.hp)
        assertEquals(125, snap.local.maxHp)
        assertEquals(70, snap.local.shield)
        assertEquals(70, snap.local.maxShield)

        // Same ability type should have shorter cooldown on Mythic skin than base skin
        val normalSkin = SkinCatalog.byId("crimson_emperor") // SOLAR_AEGIS
        val mythicSkin = SkinCatalog.byId("angel_divine")    // SOLAR_AEGIS + MITICA
        assertTrue(
            com.example.game.MythicPerks.effectiveCooldownSec(mythicSkin, 1) <
                com.example.game.MythicPerks.effectiveCooldownSec(normalSkin, 1)
        )

        // Match rewards boosted (+30% coins, +2 win diamonds)
        val start = PlayerProfile(
            userId = "myth_u1",
            equippedSkinId = "king_chaos",
            ownedSkinIds = listOf("ryu", "kami", "king_chaos")
        )
        val afterWin = ProfileProgression.recordMatchEnd(
            profile = start,
            won = true,
            isDraw = false,
            hits = 10,
            shots = 12,
            eliminations = 2,
            abilitiesUsed = 1,
            dashesUsed = 2
        )
        assertEquals(600L + 182L, afterWin.coins)
        assertEquals(45L + 10L, afterWin.diamonds)
    }

    @Test
    fun `role based redeem code lists enforce mod admin owner and public hierarchy`() {
        val byAudience = EconomyCatalog.defaultCodes.groupBy { com.example.data.CodeAudience.normalize(it.audience) }
        assertTrue((byAudience[com.example.data.CodeAudience.TODOS]?.size ?: 0) >= 3)
        assertTrue((byAudience[com.example.data.CodeAudience.MOD]?.size ?: 0) >= 3)
        assertTrue((byAudience[com.example.data.CodeAudience.ADMIN]?.size ?: 0) >= 3)
        assertTrue((byAudience[com.example.data.CodeAudience.OWNER]?.size ?: 0) >= 3)

        val playerBadges = emptyList<com.example.data.PlayerBadge>()
        val modBadges = listOf(com.example.data.PlayerBadge.MOD)
        val adminBadges = listOf(com.example.data.PlayerBadge.ADMIN)
        val ownerBadges = listOf(com.example.data.PlayerBadge.OWNER)

        assertTrue(com.example.data.CodeAudience.canUse("TODOS", playerBadges, isOwnerSession = false))
        assertFalse(com.example.data.CodeAudience.canUse("MOD", playerBadges, isOwnerSession = false))
        assertTrue(com.example.data.CodeAudience.canUse("MOD", modBadges, isOwnerSession = false))
        assertFalse(com.example.data.CodeAudience.canUse("ADMIN", modBadges, isOwnerSession = false))
        assertTrue(com.example.data.CodeAudience.canUse("MOD", adminBadges, isOwnerSession = false))
        assertTrue(com.example.data.CodeAudience.canUse("ADMIN", adminBadges, isOwnerSession = false))
        assertFalse(com.example.data.CodeAudience.canUse("OWNER", adminBadges, isOwnerSession = false))
        assertTrue(com.example.data.CodeAudience.canUse("OWNER", ownerBadges, isOwnerSession = true))
    }
}


