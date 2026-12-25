package com.example.game

import androidx.compose.runtime.Immutable

@Immutable
data class WeaponDefinition(
    val id: String,
    val name: String,
    val category: String,
    val rarity: SkinRarity,
    val damage: Int,
    val fireCooldownSec: Float,
    val magSize: Int,
    val boltSpeed: Float,
    val accentHex: Long,
    val defaultCoinPrice: Int,
    val defaultDiamondPrice: Int,
    val isFreeDefault: Boolean = false
)

enum class AccessoryStyle {
    NONE,
    HOLO_CROWN,
    CYBER_WINGS,
    VOID_HALO,
    DUAL_BLADES
}

@Immutable
data class AccessoryDefinition(
    val id: String,
    val name: String,
    val style: AccessoryStyle,
    val rarity: SkinRarity,
    val accentHex: Long,
    val defaultCoinPrice: Int,
    val defaultDiamondPrice: Int,
    val isFreeDefault: Boolean = false
)

@Immutable
data class BundleDefinition(
    val id: String,
    val name: String,
    val description: String,
    val rarity: SkinRarity,
    val skinIds: List<String>,
    val weaponIds: List<String>,
    val accessoryIds: List<String>,
    val bonusCoins: Int,
    val diamondPrice: Int
)

enum class EmoteStyle {
    SALUDO,
    VICTORIA_PRO,
    BAILE_NEON,
    FLEX_CYBER,
    CORONA_GG,
    RISA_HOLO,
    APLAUSO_VIP,
    SALTO_ESTELAR,
    CORAZON_CYBER,
    FUEGO_PRO,
    PAZ_NEON,
    DAB_HOLO,
    NINJA_POSE,
    MENTE_FRIA
}

@Immutable
data class EmoteDefinition(
    val id: String,
    val name: String,
    val description: String,
    val style: EmoteStyle,
    val rarity: SkinRarity,
    val accentHex: Long,
    val defaultCoinPrice: Int,
    val defaultDiamondPrice: Int,
    val isFreeDefault: Boolean = false
)

@Immutable
data class PassTierReward(
    val tier: Int,
    val title: String,
    val freeCoins: Int,
    val freeDiamonds: Int = 0,
    val freeSkinId: String? = null,
    val freeEmoteId: String? = null,
    val premiumCoins: Int = 0,
    val premiumDiamonds: Int = 0,
    val premiumSkinId: String? = null,
    val premiumWeaponId: String? = null,
    val premiumAccessoryId: String? = null,
    val premiumEmoteId: String? = null
)

@Immutable
data class MissionDefinition(
    val id: String,
    val title: String,
    val description: String,
    val isWeekly: Boolean,
    val target: Int,
    val coinReward: Int,
    val diamondReward: Int,
    val passXpReward: Int,
    val statKey: MissionStatKey
)

enum class MissionStatKey {
    MATCHES_PLAYED,
    WINS,
    ELIMINATIONS,
    SHOTS_HIT,
    ABILITIES_USED,
    DASHES_USED
}

@Immutable
data class GameEventDefinition(
    val id: String,
    val title: String,
    val description: String,
    val badgeText: String,
    val coinReward: Int,
    val diamondReward: Int,
    val skinRewardId: String? = null,
    val active: Boolean = true
)

@Immutable
data class RedeemCodeDefinition(
    val code: String,
    val description: String,
    val coins: Int,
    val diamonds: Int,
    val skinId: String? = null,
    val audience: String = "TODOS",
    val maxUses: Int = 9999
)

enum class BotDifficulty(
    val label: String,
    val speedFactor: Float,
    val fireCooldownFactor: Float,
    val aimSpreadDeg: Float
) {
    FACIL("Fácil", 0.56f, 3.0f, 11.5f),
    NORMAL("Normal", 0.72f, 2.2f, 5.2f),
    DIFICIL("Difícil", 0.90f, 1.55f, 1.8f);

    companion object {
        fun fromRaw(raw: String?): BotDifficulty =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FACIL
    }
}

object EconomyCatalog {
    // Weapons & Accessories: tough coin grind + optional diamond shortcut
    val weapons: List<WeaponDefinition> = listOf(
        WeaponDefinition("pulse_rifle", "Rifle de Pulso", "Asalto", SkinRarity.COMUN, 22, 0.22f, 12, 36f, 0xFF00E5FF, 0, 0, isFreeDefault = true),
        WeaponDefinition("plasma_smg", "Subfusil Plasma", "Ráfaga", SkinRarity.EPICA, 17, 0.14f, 18, 39f, 0xFFB54CFF, 6800, 320),
        WeaponDefinition("neon_railgun", "Railgun Neón", "Precisión", SkinRarity.LEGENDARIA, 38, 0.48f, 6, 52f, 0xFFFF3D7F, 14500, 740),
        WeaponDefinition("solar_cannon", "Cañón Solar", "Pesada", SkinRarity.LEGENDARIA, 34, 0.36f, 8, 44f, 0xFFFFD54F, 16200, 820),
        WeaponDefinition("void_blaster", "Bláster del Vacío", "Asalto", SkinRarity.ESPECIAL, 25, 0.20f, 14, 41f, 0xFFFF2E4D, 19500, 980)
    )

    val accessories: List<AccessoryDefinition> = listOf(
        AccessoryDefinition("none", "Sin accesorio", AccessoryStyle.NONE, SkinRarity.COMUN, 0xFF6B7B9C, 0, 0, isFreeDefault = true),
        AccessoryDefinition("void_halo", "Halo del Vacío", AccessoryStyle.VOID_HALO, SkinRarity.EPICA, 0xFFB54CFF, 5600, 290),
        AccessoryDefinition("holo_crown", "Corona Holográfica", AccessoryStyle.HOLO_CROWN, SkinRarity.LEGENDARIA, 0xFFFFD54F, 12800, 680),
        AccessoryDefinition("cyber_wings", "Alas Cibernéticas", AccessoryStyle.CYBER_WINGS, SkinRarity.LEGENDARIA, 0xFF00E5FF, 15200, 790),
        AccessoryDefinition("dual_blades", "Katanas Dorsales", AccessoryStyle.DUAL_BLADES, SkinRarity.ESPECIAL, 0xFFFF2E4D, 18400, 920)
    )

    val bundles: List<BundleDefinition> = listOf(
        BundleDefinition(
            id = "bundle_shadow",
            name = "Paquete Escarlata",
            description = "Crimson Emperor + Bláster del Vacío + Katanas Dorsales",
            rarity = SkinRarity.ESPECIAL,
            skinIds = listOf("crimson_emperor"),
            weaponIds = listOf("void_blaster"),
            accessoryIds = listOf("dual_blades"),
            bonusCoins = 1200,
            diamondPrice = 4450
        ),
        BundleDefinition(
            id = "bundle_royal",
            name = "Paquete Leyendas",
            description = "Obsidian Knight + Aurora Diva + Corona Holográfica",
            rarity = SkinRarity.LEGENDARIA,
            skinIds = listOf("obsidian_knight", "aurora_diva"),
            weaponIds = listOf("solar_cannon"),
            accessoryIds = listOf("holo_crown"),
            bonusCoins = 1800,
            diamondPrice = 3150
        ),
        BundleDefinition(
            id = "bundle_girls",
            name = "Paquete Sangre & Luz",
            description = "Blood Valkyrie + Alas Cibernéticas",
            rarity = SkinRarity.ESPECIAL,
            skinIds = listOf("blood_valkyrie"),
            weaponIds = listOf("plasma_smg"),
            accessoryIds = listOf("cyber_wings"),
            bonusCoins = 1500,
            diamondPrice = 4350
        ),
        BundleDefinition(
            id = "bundle_frost_gold",
            name = "Paquete Hielo & Oro",
            description = "Frost Queen + Golden Pharaoh + Railgun Neón",
            rarity = SkinRarity.LEGENDARIA,
            skinIds = listOf("frost_queen", "golden_pharaoh"),
            weaponIds = listOf("neon_railgun"),
            accessoryIds = listOf("holo_crown"),
            bonusCoins = 1600,
            diamondPrice = 3290
        ),
        BundleDefinition(
            id = "bundle_mythic_kings",
            name = "Paquete Reyes Míticos",
            description = "King Chaos + Angel Divine + Cañón Solar + Corona Holográfica",
            rarity = SkinRarity.MITICA,
            skinIds = listOf("king_chaos", "angel_divine"),
            weaponIds = listOf("solar_cannon"),
            accessoryIds = listOf("holo_crown"),
            bonusCoins = 3000,
            diamondPrice = 11500
        ),
        BundleDefinition(
            id = "bundle_mythic_shadows",
            name = "Paquete Legión Mítica",
            description = "Void Emperor + Demon Samurai + Crimson Ninja + Bláster del Vacío",
            rarity = SkinRarity.MITICA,
            skinIds = listOf("void_emperor", "demon_samurai", "crimson_ninja"),
            weaponIds = listOf("void_blaster"),
            accessoryIds = listOf("dual_blades"),
            bonusCoins = 3500,
            diamondPrice = 13200
        )
    )

    // Emotes: coin-heavy grind! Only Saludo Cyber is free; the rest must be unlocked & equipped on the 6-slot wheel.
    val emotes: List<EmoteDefinition> = listOf(
        EmoteDefinition("emote_wave", "Saludo Cyber", "Saludo amistoso de neón", EmoteStyle.SALUDO, SkinRarity.COMUN, 0xFF00E5FF, 0, 0, isFreeDefault = true),
        EmoteDefinition("emote_peace", "Paz Neón", "Señal relajada con vibra azul", EmoteStyle.PAZ_NEON, SkinRarity.COMUN, 0xFF38BDF8, 1600, 75),
        EmoteDefinition("emote_clap", "Aplauso VIP", "Reconoce una gran jugada", EmoteStyle.APLAUSO_VIP, SkinRarity.RARA, 0xFF39FFB8, 2800, 120),
        EmoteDefinition("emote_heart", "Corazón Cyber", "Brilla con aura rosa anime", EmoteStyle.CORAZON_CYBER, SkinRarity.RARA, 0xFFFF66CC, 3200, 145),
        EmoteDefinition("emote_cool", "Mente Fría", "Pose tranquila de campeón", EmoteStyle.MENTE_FRIA, SkinRarity.RARA, 0xFF67E8F9, 3400, 155),
        EmoteDefinition("emote_laugh", "Risa Holo", "Carcajada holográfica burlona", EmoteStyle.RISA_HOLO, SkinRarity.EPICA, 0xFFFF66CC, 4600, 220),
        EmoteDefinition("emote_flex", "Fuerza Cyber", "Postura de poder y armadura", EmoteStyle.FLEX_CYBER, SkinRarity.EPICA, 0xFFFF7A2F, 5400, 260),
        EmoteDefinition("emote_dab", "Dab Holográfico", "Dab rápido con destello violeta", EmoteStyle.DAB_HOLO, SkinRarity.EPICA, 0xFFC084FC, 6200, 290),
        EmoteDefinition("emote_ninja", "Ninja Pose", "Guardia sombría de katana", EmoteStyle.NINJA_POSE, SkinRarity.LEGENDARIA, 0xFF818CF8, 8200, 420),
        EmoteDefinition("emote_dance", "Baile Neón", "Pasos futuristas con ritmo", EmoteStyle.BAILE_NEON, SkinRarity.LEGENDARIA, 0xFFB54CFF, 8800, 460),
        EmoteDefinition("emote_victory", "Victoria Pro", "Salto triunfal con aura dorada", EmoteStyle.VICTORIA_PRO, SkinRarity.LEGENDARIA, 0xFFFFD54F, 9800, 520),
        EmoteDefinition("emote_fire", "Fuego Pro", "Aura roja ardiente de duelo", EmoteStyle.FUEGO_PRO, SkinRarity.ESPECIAL, 0xFFFF4D2E, 11800, 640),
        EmoteDefinition("emote_jump", "Salto Estelar", "Giro acrobático en el aire", EmoteStyle.SALTO_ESTELAR, SkinRarity.ESPECIAL, 0xFFFF2E4D, 12800, 690),
        EmoteDefinition("emote_crown", "Corona GG", "Pose real con corona de luz", EmoteStyle.CORONA_GG, SkinRarity.ESPECIAL, 0xFFFF2E4D, 13500, 740)
    )

    const val EMOTE_WHEEL_SIZE = 6

    // Battle pass scaled for hard-grind economy (no cheap handouts of ultra-rare red/gold skins!)
    val passTiers: List<PassTierReward> = (1..20).map { tier ->
        PassTierReward(
            tier = tier,
            title = "Nivel $tier",
            freeCoins = 90 + tier * 20,
            freeDiamonds = if (tier % 5 == 0) 15 else 0,
            freeSkinId = if (tier == 10) "azure_scout" else null,
            freeEmoteId = if (tier == 3) "emote_clap" else null,
            premiumCoins = 160 + tier * 35,
            premiumDiamonds = if (tier % 2 == 0) 20 else 8,
            premiumSkinId = when (tier) {
                5 -> "neon_skater"
                12 -> "izumi"
                20 -> "shadow_girl"
                else -> null
            },
            premiumWeaponId = if (tier == 8) "plasma_smg" else if (tier == 16) "neon_railgun" else null,
            premiumAccessoryId = if (tier == 15) "cyber_wings" else null,
            premiumEmoteId = when (tier) {
                7 -> "emote_dance"
                14 -> "emote_crown"
                else -> null
            }
        )
    }

    val missions: List<MissionDefinition> = listOf(
        MissionDefinition("d_play_2", "Calentamiento", "Juega 2 partidas", false, 2, 160, 8, 120, MissionStatKey.MATCHES_PLAYED),
        MissionDefinition("d_hit_10", "Puntería Cyber", "Conecta 10 disparos", false, 10, 180, 10, 140, MissionStatKey.SHOTS_HIT),
        MissionDefinition("d_ability_3", "Sobrecarga Activa", "Usa 3 habilidades especiales", false, 3, 140, 8, 110, MissionStatKey.ABILITIES_USED),
        MissionDefinition("d_dash_5", "Reflejos Neón", "Realiza 5 impulsos dash", false, 5, 130, 6, 100, MissionStatKey.DASHES_USED),
        MissionDefinition("w_win_3", "Campeón Semanal", "Gana 3 partidas", true, 3, 620, 35, 420, MissionStatKey.WINS),
        MissionDefinition("w_elim_8", "Cazador de Rondas", "Consigue 8 eliminaciones", true, 8, 760, 42, 480, MissionStatKey.ELIMINATIONS),
        MissionDefinition("w_hit_40", "Lluvia de Plasma", "Acierta 40 disparos", true, 40, 690, 38, 450, MissionStatKey.SHOTS_HIT)
    )

    val defaultEvents: List<GameEventDefinition> = listOf(
        GameEventDefinition(
            id = "evt_launch_club",
            title = "Festival Cyberclub",
            description = "Celebra el estreno de Ryu y Kami reclamando tu bono inicial de esfuerzo.",
            badgeText = "ACTIVO",
            coinReward = 420,
            diamondReward = 30
        ),
        GameEventDefinition(
            id = "evt_creator_week",
            title = "Reto de Leyendas",
            description = "Gana monedas y diamantes extra para mejorar tus personajes y desbloquear skins.",
            badgeText = "LIMITADO",
            coinReward = 550,
            diamondReward = 45
        )
    )

    val defaultCodes: List<RedeemCodeDefinition> = listOf(
        // TODOS (Jugadores)
        RedeemCodeDefinition("CYBER2026", "Bono de lanzamiento CYBERCLUB", 500, 40, audience = "TODOS"),
        RedeemCodeDefinition("RYUKAMI", "Bono de bienvenida de los iniciales", 350, 25, audience = "TODOS"),
        RedeemCodeDefinition("CHAMBA3D", "Recompensa por dedicación en arena", 400, 30, audience = "TODOS"),
        // MOD (Moderadores)
        RedeemCodeDefinition("MOD-NEON2026", "Bono exclusivo de Moderador Cyber", 800, 60, audience = "MOD"),
        RedeemCodeDefinition("MOD-ESCUDO", "Suministro táctico de Moderador", 1200, 85, audience = "MOD"),
        RedeemCodeDefinition("MOD-TURBO", "Impulso de rango para Moderadores", 1000, 100, audience = "MOD"),
        // ADMIN (Administradores)
        RedeemCodeDefinition("ADMIN-PRIME", "Bono de Administración Cyberclub", 2000, 250, audience = "ADMIN"),
        RedeemCodeDefinition("ADMIN-CYBERX", "Fondo élite de Administrador", 2500, 400, audience = "ADMIN"),
        RedeemCodeDefinition("ADMIN-NEONPRO", "Kit Administrador + Skin Mítica Neon Prince", 1800, 350, skinId = "neon_prince", audience = "ADMIN"),
        // OWNER (Propietarios)
        RedeemCodeDefinition("OWNER-CHAOS", "Tesoro Supremo Owner + King Chaos", 5000, 800, skinId = "king_chaos", audience = "OWNER"),
        RedeemCodeDefinition("OWNER-EMPEROR", "Sello Real Owner + Void Emperor", 4500, 750, skinId = "void_emperor", audience = "OWNER"),
        RedeemCodeDefinition("OWNER-DIVINE", "Bono Celestial Owner + Angel Divine", 5000, 900, skinId = "angel_divine", audience = "OWNER")
    )

    fun weaponById(id: String?): WeaponDefinition =
        weapons.firstOrNull { it.id == id } ?: weapons.first()

    fun accessoryById(id: String?): AccessoryDefinition =
        accessories.firstOrNull { it.id == id } ?: accessories.first()

    fun emoteById(id: String?): EmoteDefinition =
        emotes.firstOrNull { it.id == id } ?: emotes.first()
}
