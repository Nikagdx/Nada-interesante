package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local JSON persistence backed by SharedPreferences so Guest accounts, avatars, skins,
 * currency, pass tiers, settings, and mail are preserved across app restarts and rotations.
 */
class LocalProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfile(profileKey: String, defaultName: String): PlayerProfile {
        val raw = prefs.getString("profile_$profileKey", null)
            ?: return PlayerProfile(userId = profileKey, displayName = defaultName)
        return decodeProfile(profileKey, defaultName, raw)
    }

    fun saveProfile(profileKey: String, profile: PlayerProfile) {
        prefs.edit().putString("profile_$profileKey", encodeProfile(profile).toString()).apply()
    }

    fun savePendingGuestMigration(guestProfile: PlayerProfile) {
        prefs.edit()
            .putBoolean(KEY_PENDING_GUEST_MIGRATION, true)
            .putString(KEY_PENDING_GUEST_SNAPSHOT, encodeProfile(guestProfile).toString())
            .apply()
    }

    fun consumePendingGuestMigration(): PlayerProfile? {
        if (!prefs.getBoolean(KEY_PENDING_GUEST_MIGRATION, false)) return null
        val snapshotRaw = prefs.getString(KEY_PENDING_GUEST_SNAPSHOT, null)
            ?: prefs.getString("profile_$GUEST_PROFILE_KEY", null)
        prefs.edit()
            .remove(KEY_PENDING_GUEST_MIGRATION)
            .remove(KEY_PENDING_GUEST_SNAPSHOT)
            .remove("profile_$GUEST_PROFILE_KEY")
            .remove("mail_$GUEST_PROFILE_KEY")
            .apply()
        return snapshotRaw?.let { decodeProfile(GUEST_PROFILE_KEY, "Invitado", it) }
    }

    private fun decodeProfile(profileKey: String, defaultName: String, raw: String): PlayerProfile {
        return try {
            val j = JSONObject(raw)
            PlayerProfile(
                userId = profileKey,
                displayName = j.optString("displayName", defaultName),
                avatarUri = j.optString("avatarUri", ""),
                level = j.optLong("level", 1L),
                xp = j.optLong("xp", 0L),
                coins = j.optLong("coins", 600L),
                diamonds = j.optLong("diamonds", 45L),
                passTier = j.optLong("passTier", 1L),
                passXp = j.optLong("passXp", 0L),
                passPremium = j.optBoolean("passPremium", false),
                equippedSkinId = j.optString("equippedSkinId", com.example.game.SkinCatalog.DEFAULT_SKIN_ID),
                equippedWeaponId = j.optString("equippedWeaponId", "pulse_rifle"),
                equippedAccessoryId = j.optString("equippedAccessoryId", "none"),
                equippedEmoteId = j.optString("equippedEmoteId", "emote_wave"),
                ownedSkinIds = j.optStringList("ownedSkinIds", com.example.game.SkinCatalog.STARTER_SKIN_IDS),
                ownedWeaponIds = j.optStringList("ownedWeaponIds", listOf("pulse_rifle")),
                ownedAccessoryIds = j.optStringList("ownedAccessoryIds", listOf("none")),
                ownedEmoteIds = j.optStringList("ownedEmoteIds", listOf("emote_wave")),
                emoteWheelIds = j.optRawStringList("emoteWheelIds", listOf("emote_wave", "", "", "", "", "")),
                skinLevels = j.optLongMap("skinLevels"),
                claimedPassTiers = j.optStringList("claimedPassTiers", emptyList()),
                claimedMissionIds = j.optStringList("claimedMissionIds", emptyList()),
                claimedEventIds = j.optStringList("claimedEventIds", emptyList()),
                redeemedCodes = j.optStringList("redeemedCodes", emptyList()),
                badges = j.optStringList("badges", emptyList()),
                wins = j.optLong("wins", 0L),
                losses = j.optLong("losses", 0L),
                draws = j.optLong("draws", 0L),
                matchesPlayed = j.optLong("matchesPlayed", 0L),
                eliminations = j.optLong("eliminations", 0L),
                totalShots = j.optLong("totalShots", 0L),
                totalHits = j.optLong("totalHits", 0L),
                abilitiesUsed = j.optLong("abilitiesUsed", 0L),
                dashesUsed = j.optLong("dashesUsed", 0L),
                creatorRewardClaimed = j.optBoolean("creatorRewardClaimed", false),
                aimAssistStrength = j.optDouble("aimAssistStrength", 0.45),
                aimSensitivity = j.optDouble("aimSensitivity", 0.30),
                botDifficulty = j.optString("botDifficulty", "FACIL"),
                monthlyRankPoints = j.optLong("monthlyRankPoints", 0L),
                monthlyWins = j.optLong("monthlyWins", 0L),
                monthlyMatches = j.optLong("monthlyMatches", 0L),
                rankMonth = j.optString("rankMonth", ""),
                banned = j.optBoolean("banned", false)
            ).sanitized()
        } catch (_: Exception) {
            PlayerProfile(userId = profileKey, displayName = defaultName)
        }
    }

    private fun encodeProfile(profile: PlayerProfile): JSONObject {
        val s = profile.sanitized()
        return JSONObject().apply {
            put("displayName", s.displayName)
            put("avatarUri", s.avatarUri)
            put("level", s.level)
            put("xp", s.xp)
            put("coins", s.coins)
            put("diamonds", s.diamonds)
            put("passTier", s.passTier)
            put("passXp", s.passXp)
            put("passPremium", s.passPremium)
            put("equippedSkinId", s.equippedSkinId)
            put("equippedWeaponId", s.equippedWeaponId)
            put("equippedAccessoryId", s.equippedAccessoryId)
            put("equippedEmoteId", s.equippedEmoteId)
            put("ownedSkinIds", JSONArray(s.ownedSkinIds))
            put("ownedWeaponIds", JSONArray(s.ownedWeaponIds))
            put("ownedAccessoryIds", JSONArray(s.ownedAccessoryIds))
            put("ownedEmoteIds", JSONArray(s.ownedEmoteIds))
            put("emoteWheelIds", JSONArray(s.emoteWheelIds))
            put("skinLevels", JSONObject().apply {
                s.skinLevels.forEach { (k, v) -> put(k, v) }
            })
            put("claimedPassTiers", JSONArray(s.claimedPassTiers))
            put("claimedMissionIds", JSONArray(s.claimedMissionIds))
            put("claimedEventIds", JSONArray(s.claimedEventIds))
            put("redeemedCodes", JSONArray(s.redeemedCodes))
            put("badges", JSONArray(s.badges))
            put("wins", s.wins)
            put("losses", s.losses)
            put("draws", s.draws)
            put("matchesPlayed", s.matchesPlayed)
            put("eliminations", s.eliminations)
            put("totalShots", s.totalShots)
            put("totalHits", s.totalHits)
            put("abilitiesUsed", s.abilitiesUsed)
            put("dashesUsed", s.dashesUsed)
            put("creatorRewardClaimed", s.creatorRewardClaimed)
            put("aimAssistStrength", s.aimAssistStrength)
            put("aimSensitivity", s.aimSensitivity)
            put("botDifficulty", s.botDifficulty)
            put("monthlyRankPoints", s.monthlyRankPoints)
            put("monthlyWins", s.monthlyWins)
            put("monthlyMatches", s.monthlyMatches)
            put("rankMonth", s.rankMonth)
            put("banned", s.banned)
        }
    }

    fun loadMail(profileKey: String): List<MailMessageDoc> {
        val raw = prefs.getString("mail_$profileKey", null) ?: return listOf(
            MailMessageDoc(
                id = "welcome_gift",
                title = "¡Bienvenido a Cyberclub!",
                body = "Empiezas con Ryu y Kami gratis. ¡A chambear por las legendarias y rojas!",
                senderName = "CYBERCLUB",
                coins = 250L,
                diamonds = 15L
            )
        )
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MailMessageDoc(
                    id = o.optString("id", "mail_$i"),
                    title = o.optString("title", "Mensaje"),
                    body = o.optString("body", ""),
                    senderName = o.optString("senderName", "CYBERCLUB"),
                    coins = o.optLong("coins", 0L),
                    diamonds = o.optLong("diamonds", 0L),
                    skinId = o.optString("skinId", ""),
                    weaponId = o.optString("weaponId", ""),
                    accessoryId = o.optString("accessoryId", ""),
                    claimed = o.optBoolean("claimed", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMail(profileKey: String, mail: List<MailMessageDoc>) {
        val arr = JSONArray()
        mail.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("title", m.title)
                put("body", m.body)
                put("senderName", m.senderName)
                put("coins", m.coins)
                put("diamonds", m.diamonds)
                put("skinId", m.skinId)
                put("weaponId", m.weaponId)
                put("accessoryId", m.accessoryId)
                put("claimed", m.claimed)
            })
        }
        prefs.edit().putString("mail_$profileKey", arr.toString()).apply()
    }

    fun loadPriceOverrides(): Map<String, Pair<Int, Int>> {
        val raw = prefs.getString("price_overrides", null) ?: return emptyMap()
        return try {
            val o = JSONObject(raw)
            buildMap {
                o.keys().forEach { k ->
                    val entry = o.getJSONObject(k)
                    put(k, Pair(entry.optInt("coins", 0), entry.optInt("diamonds", 0)))
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun savePriceOverrides(overrides: Map<String, Pair<Int, Int>>) {
        val o = JSONObject()
        overrides.forEach { (id, pair) ->
            o.put(id, JSONObject().apply {
                put("coins", pair.first)
                put("diamonds", pair.second)
            })
        }
        prefs.edit().putString("price_overrides", o.toString()).apply()
    }

    fun loadHudLayout(): com.example.ui.HudControlsLayout =
        com.example.ui.HudControlsLayout.fromJson(prefs.getString(KEY_HUD_LAYOUT, null))

    fun saveHudLayout(layout: com.example.ui.HudControlsLayout) {
        prefs.edit().putString(KEY_HUD_LAYOUT, layout.toJson()).apply()
    }

    private fun JSONObject.optStringList(key: String, fallback: List<String>): List<String> {
        val arr = optJSONArray(key) ?: return fallback
        return (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
    }

    private fun JSONObject.optRawStringList(key: String, fallback: List<String>): List<String> {
        val arr = optJSONArray(key) ?: return fallback
        return (0 until arr.length()).map { arr.optString(it, "") }
    }

    private fun JSONObject.optLongMap(key: String): Map<String, Long> {
        val obj = optJSONObject(key) ?: return emptyMap()
        return buildMap {
            obj.keys().forEach { k ->
                val v = obj.optLong(k, 1L)
                if (v > 1L) put(k, v)
            }
        }
    }

    companion object {
        const val GUEST_PROFILE_KEY = "guest_local"
        private const val PREFS_NAME = "cyberclub_local_store_v2"
        private const val KEY_HUD_LAYOUT = "hud_controls_layout_v1"
        private const val KEY_PENDING_GUEST_MIGRATION = "pending_guest_migration_v1"
        private const val KEY_PENDING_GUEST_SNAPSHOT = "pending_guest_snapshot_v1"
    }
}
