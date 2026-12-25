package com.example.game

import androidx.compose.runtime.Immutable

enum class SkinRarity(
    val label: String,
    val difficultyLabel: String,
    val colorHex: Long,
    val sortOrder: Int
) {
    ESPECIAL("Especial", "ULTRA DIFÍCIL", 0xFFFF2E4D, 0),
    LEGENDARIA("Legendaria", "MUY DIFÍCIL", 0xFFFFD54F, 1),
    EPICA("Épica", "DIFÍCIL", 0xFFB54CFF, 2),
    RARA("Rara", "FÁCIL", 0xFF00D4FF, 3),
    COMUN("Común", "INICIAL", 0xFF8FA6C2, 4)
}

enum class SilhouetteStyle {
    RYU,
    KAMI,
    CRIMSON_EMPEROR,
    BLOOD_VALKYRIE,
    AURORA_DIVA,
    OBSIDIAN_KNIGHT,
    NEON_SKATER,
    AZURE_SCOUT,
    SENPAI_DARK,
    NEKO_GIRL,
    IZUMI,
    KITSUNE,
    CYBER_BOY,
    SHADOW_GIRL,
    DEMON_KING,
    HIKARI,
    SOUL_REAPER,
    RAYO_STORM,
    FROST_QUEEN,
    GOLDEN_PHARAOH,
    CYBER_NINJA,
    SAKURA_WITCH,
    MECHA_TITAN,
    TOXIC_PUNK
}

enum class CharacterAnimState(val label: String) {
    IDLE("Pose"),
    WALK("Caminar"),
    RUN("Correr"),
    COMBAT("Combate"),
    VICTORY("Victoria")
}

enum class AbilityType(
    val title: String,
    val description: String,
    val cooldownSec: Float,
    val durationSec: Float,
    val colorHex: Long
) {
    PHANTOM_STEP("Paso Fantasma", "Impulso veloz y evasión espectral por 2.5 s", 8.0f, 2.5f, 0xFFB54CFF),
    VOID_SHIELD("Escudo del Vacío", "Recarga +35 de escudo al instante", 10.0f, 1.0f, 0xFF00D4FF),
    BLAZE_SURGE("Furia Carmesí", "+12 de daño por disparo durante 3.5 s", 11.0f, 3.5f, 0xFFFF3D5E),
    CRYO_PULSE("Pulso Criogénico", "Onda helada que daña y empuja al rival", 9.5f, 0.8f, 0xFF66E8FF),
    OVERCLOCK("Sobrecarga", "Recarga total al instante y cadencia veloz", 10.0f, 3.0f, 0xFF7BFF38),
    SOLAR_AEGIS("Égida Solar", "Recupera +25 vida y +20 escudo", 12.5f, 1.2f, 0xFFFFD54F)
}

@Immutable
data class SkinDefinition(
    val id: String,
    val name: String,
    val title: String,
    val rarity: SkinRarity,
    val silhouette: SilhouetteStyle,
    val ability: AbilityType,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long,
    val hairHex: Long,
    val skinToneHex: Long,
    val defaultCoinPrice: Int,
    val defaultDiamondPrice: Int,
    val isFreeDefault: Boolean = false
)

/**
 * 24 unique Roblox-style R15 futuristic anime skins.
 * Players start with the free starter duo: Ryu & Kami.
 * All other skins unlock strictly with DIAMONDS following a steep grind curve:
 * - Común / Rara (Azul): reachable (90–290💎)
 * - Épica (Morada): hard (620–780💎)
 * - Legendaria (Dorada): very hard (1,450–1,950💎)
 * - Especial (Roja): ULTRA hard (3,200–4,200💎)
 */
object SkinCatalog {
    const val DEFAULT_SKIN_ID = "ryu"
    val STARTER_SKIN_IDS: List<String> = listOf("ryu", "kami")

    val all: List<SkinDefinition> = listOf(
        // === FREE STARTER DUO (RYU & KAMI) ===
        SkinDefinition(
            id = "ryu",
            name = "Ryu",
            title = "Guerrero Inicial",
            rarity = SkinRarity.COMUN,
            silhouette = SilhouetteStyle.RYU,
            ability = AbilityType.BLAZE_SURGE,
            primaryHex = 0xFF1F273A,
            secondaryHex = 0xFF4C8DFF,
            accentHex = 0xFFFF5C5C,
            hairHex = 0xFF1A1822,
            skinToneHex = 0xFFFFDEC8,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 0,
            isFreeDefault = true
        ),
        SkinDefinition(
            id = "kami",
            name = "Kami",
            title = "Estratega Inicial",
            rarity = SkinRarity.COMUN,
            silhouette = SilhouetteStyle.KAMI,
            ability = AbilityType.VOID_SHIELD,
            primaryHex = 0xFFECF2FA,
            secondaryHex = 0xFF2EC4B6,
            accentHex = 0xFF7CF7EB,
            hairHex = 0xFF28364A,
            skinToneHex = 0xFFFFE2D0,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 0,
            isFreeDefault = true
        ),

        // === ESPECIAL (ROJAS — ULTRA DIFÍCILES: 3,200–4,200💎) ===
        SkinDefinition(
            id = "crimson_emperor",
            name = "Crimson Emperor",
            title = "Trono Escarlata",
            rarity = SkinRarity.ESPECIAL,
            silhouette = SilhouetteStyle.CRIMSON_EMPEROR,
            ability = AbilityType.BLAZE_SURGE,
            primaryHex = 0xFF18080E,
            secondaryHex = 0xFFFF1E3D,
            accentHex = 0xFFFF6E7F,
            hairHex = 0xFF1B0A10,
            skinToneHex = 0xFFFAD8C5,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 3900
        ),
        SkinDefinition(
            id = "blood_valkyrie",
            name = "Blood Valkyrie",
            title = "Serafín Carmesí",
            rarity = SkinRarity.ESPECIAL,
            silhouette = SilhouetteStyle.BLOOD_VALKYRIE,
            ability = AbilityType.SOLAR_AEGIS,
            primaryHex = 0xFF260A14,
            secondaryHex = 0xFFFF2442,
            accentHex = 0xFFFF9AA8,
            hairHex = 0xFFFFE8EC,
            skinToneHex = 0xFFFFE4D8,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 4200
        ),
        SkinDefinition(
            id = "neko_girl",
            name = "Neko Girl",
            title = "Estrella Rubí",
            rarity = SkinRarity.ESPECIAL,
            silhouette = SilhouetteStyle.NEKO_GIRL,
            ability = AbilityType.SOLAR_AEGIS,
            primaryHex = 0xFFF7F2FA,
            secondaryHex = 0xFFFF365F,
            accentHex = 0xFFFF94B2,
            hairHex = 0xFFF6F2FC,
            skinToneHex = 0xFFFFE5D6,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 3200
        ),
        SkinDefinition(
            id = "hikari",
            name = "Hikari",
            title = "Mariposa Escarlata",
            rarity = SkinRarity.ESPECIAL,
            silhouette = SilhouetteStyle.HIKARI,
            ability = AbilityType.SOLAR_AEGIS,
            primaryHex = 0xFFF4F8FF,
            secondaryHex = 0xFFFF2E55,
            accentHex = 0xFFFF88A4,
            hairHex = 0xFFFFE1A8,
            skinToneHex = 0xFFFFE4D5,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 3400
        ),
        SkinDefinition(
            id = "sakura_witch",
            name = "Sakura Witch",
            title = "Hechizo Carmesí",
            rarity = SkinRarity.ESPECIAL,
            silhouette = SilhouetteStyle.SAKURA_WITCH,
            ability = AbilityType.SOLAR_AEGIS,
            primaryHex = 0xFF2C1734,
            secondaryHex = 0xFFFF2E63,
            accentHex = 0xFFFFB2C8,
            hairHex = 0xFFFFB2D8,
            skinToneHex = 0xFFFFE6DC,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 3600
        ),

        // === LEGENDARIAS (DORADAS — MUY DIFÍCILES: 1,450–1,950💎) ===
        SkinDefinition(
            id = "aurora_diva",
            name = "Aurora Diva",
            title = "Voz Boreal",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.AURORA_DIVA,
            ability = AbilityType.CRYO_PULSE,
            primaryHex = 0xFF191838,
            secondaryHex = 0xFF7B61FF,
            accentHex = 0xFF5CF2FF,
            hairHex = 0xFFB8E8FF,
            skinToneHex = 0xFFFFE6DC,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1750
        ),
        SkinDefinition(
            id = "obsidian_knight",
            name = "Obsidian Knight",
            title = "Guardia Real",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.OBSIDIAN_KNIGHT,
            ability = AbilityType.VOID_SHIELD,
            primaryHex = 0xFF161922,
            secondaryHex = 0xFFFFB703,
            accentHex = 0xFFFFE082,
            hairHex = 0xFF1B1F2A,
            skinToneHex = 0xFFDADEE8,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1650
        ),
        SkinDefinition(
            id = "senpai_dark",
            name = "Senpai Dark",
            title = "Llama Carmesí",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.SENPAI_DARK,
            ability = AbilityType.BLAZE_SURGE,
            primaryHex = 0xFF141118,
            secondaryHex = 0xFFE61C3D,
            accentHex = 0xFFFF4D66,
            hairHex = 0xFF191520,
            skinToneHex = 0xFFFFDEC9,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1550
        ),
        SkinDefinition(
            id = "kitsune",
            name = "Kitsune",
            title = "Espíritu de Arce",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.KITSUNE,
            ability = AbilityType.CRYO_PULSE,
            primaryHex = 0xFFF5F3F7,
            secondaryHex = 0xFFD91E36,
            accentHex = 0xFFFF5C5C,
            hairHex = 0xFFF4F1F8,
            skinToneHex = 0xFFFFE0CC,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1600
        ),
        SkinDefinition(
            id = "cyber_boy",
            name = "Cyber Boy",
            title = "Visor Violeta",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.CYBER_BOY,
            ability = AbilityType.VOID_SHIELD,
            primaryHex = 0xFF141026,
            secondaryHex = 0xFF8B3DFF,
            accentHex = 0xFFCC7AFF,
            hairHex = 0xFFE9ECF5,
            skinToneHex = 0xFFFFDEC8,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1480
        ),
        SkinDefinition(
            id = "demon_king",
            name = "Demon King",
            title = "Soberano Infernal",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.DEMON_KING,
            ability = AbilityType.BLAZE_SURGE,
            primaryHex = 0xFF180C12,
            secondaryHex = 0xFFFF1E38,
            accentHex = 0xFFFF6B3D,
            hairHex = 0xFFECEEF6,
            skinToneHex = 0xFFF7D5C0,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1950
        ),
        SkinDefinition(
            id = "rayo_storm",
            name = "Rayo Storm",
            title = "Tormenta Dorada",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.RAYO_STORM,
            ability = AbilityType.OVERCLOCK,
            primaryHex = 0xFF15141A,
            secondaryHex = 0xFFFFC400,
            accentHex = 0xFFFFEB66,
            hairHex = 0xFFFFDF7A,
            skinToneHex = 0xFFFFDEC8,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1520
        ),
        SkinDefinition(
            id = "frost_queen",
            name = "Frost Queen",
            title = "Corona Glacial",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.FROST_QUEEN,
            ability = AbilityType.CRYO_PULSE,
            primaryHex = 0xFFEDF6FF,
            secondaryHex = 0xFF38C9FF,
            accentHex = 0xFFB8F3FF,
            hairHex = 0xFFDDF1FF,
            skinToneHex = 0xFFFFEAE2,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1700
        ),
        SkinDefinition(
            id = "golden_pharaoh",
            name = "Golden Pharaoh",
            title = "Sol Eterno",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.GOLDEN_PHARAOH,
            ability = AbilityType.SOLAR_AEGIS,
            primaryHex = 0xFF16131E,
            secondaryHex = 0xFFFFC107,
            accentHex = 0xFFFFEE7A,
            hairHex = 0xFF201A28,
            skinToneHex = 0xFFEBC3A2,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1850
        ),
        SkinDefinition(
            id = "mecha_titan",
            name = "Mecha Titan",
            title = "Reactor Cobalto",
            rarity = SkinRarity.LEGENDARIA,
            silhouette = SilhouetteStyle.MECHA_TITAN,
            ability = AbilityType.VOID_SHIELD,
            primaryHex = 0xFF1C2C4D,
            secondaryHex = 0xFFFF6D1F,
            accentHex = 0xFF5CE1FF,
            hairHex = 0xFF2A3B63,
            skinToneHex = 0xFFDCE6F7,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 1900
        ),

        // === ÉPICAS (MORADAS — DIFÍCILES: 620–780💎) ===
        SkinDefinition(
            id = "shadow_girl",
            name = "Shadow Girl",
            title = "Dama del Eclipse",
            rarity = SkinRarity.EPICA,
            silhouette = SilhouetteStyle.SHADOW_GIRL,
            ability = AbilityType.PHANTOM_STEP,
            primaryHex = 0xFF171128,
            secondaryHex = 0xFF9D3BFF,
            accentHex = 0xFFD06BFF,
            hairHex = 0xFF1E1432,
            skinToneHex = 0xFFFFE3D4,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 680
        ),
        SkinDefinition(
            id = "soul_reaper",
            name = "Soul Reaper",
            title = "Filo Sombrío",
            rarity = SkinRarity.EPICA,
            silhouette = SilhouetteStyle.SOUL_REAPER,
            ability = AbilityType.PHANTOM_STEP,
            primaryHex = 0xFF12121A,
            secondaryHex = 0xFF6E38D6,
            accentHex = 0xFFF0F4FA,
            hairHex = 0xFF151620,
            skinToneHex = 0xFFFFDEC8,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 620
        ),
        SkinDefinition(
            id = "cyber_ninja",
            name = "Cyber Ninja",
            title = "Sigilo Neón",
            rarity = SkinRarity.EPICA,
            silhouette = SilhouetteStyle.CYBER_NINJA,
            ability = AbilityType.PHANTOM_STEP,
            primaryHex = 0xFF121622,
            secondaryHex = 0xFF26FF8B,
            accentHex = 0xFF8CFFBE,
            hairHex = 0xFF151926,
            skinToneHex = 0xFFFFDEC8,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 780
        ),
        SkinDefinition(
            id = "toxic_punk",
            name = "Toxic Punk",
            title = "Pulso Ácido",
            rarity = SkinRarity.EPICA,
            silhouette = SilhouetteStyle.TOXIC_PUNK,
            ability = AbilityType.OVERCLOCK,
            primaryHex = 0xFF141816,
            secondaryHex = 0xFF8CFF1A,
            accentHex = 0xFF00FF9D,
            hairHex = 0xFF72FF1E,
            skinToneHex = 0xFFF5D4BE,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 710
        ),

        // === RARAS (AZULES — FÁCILES: 210–290💎) ===
        SkinDefinition(
            id = "izumi",
            name = "Izumi",
            title = "Corredor Urbano",
            rarity = SkinRarity.RARA,
            silhouette = SilhouetteStyle.IZUMI,
            ability = AbilityType.VOID_SHIELD,
            primaryHex = 0xFFEEF4FC,
            secondaryHex = 0xFF1A8CFF,
            accentHex = 0xFF00E0FF,
            hairHex = 0xFF161A26,
            skinToneHex = 0xFFFFE0CC,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 240
        ),
        SkinDefinition(
            id = "neon_skater",
            name = "Neon Skater",
            title = "Pulso Cobalto",
            rarity = SkinRarity.RARA,
            silhouette = SilhouetteStyle.NEON_SKATER,
            ability = AbilityType.PHANTOM_STEP,
            primaryHex = 0xFF142442,
            secondaryHex = 0xFF00C2FF,
            accentHex = 0xFF7BE8FF,
            hairHex = 0xFF1B355C,
            skinToneHex = 0xFFFFE0CC,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 210
        ),

        // === COMÚN ADICIONAL (110💎) ===
        SkinDefinition(
            id = "azure_scout",
            name = "Azure Scout",
            title = "Explorador Celeste",
            rarity = SkinRarity.COMUN,
            silhouette = SilhouetteStyle.AZURE_SCOUT,
            ability = AbilityType.OVERCLOCK,
            primaryHex = 0xFF28486B,
            secondaryHex = 0xFF5FB4FF,
            accentHex = 0xFFAEE2FF,
            hairHex = 0xFF3E2D24,
            skinToneHex = 0xFFFFDFC9,
            defaultCoinPrice = 0,
            defaultDiamondPrice = 110
        )
    )

    private val legacyAliases: Map<String, String> = mapOf(
        "neon_drift" to "izumi",
        "neo_hacker" to "izumi",
        "shadow_x" to "senpai_dark",
        "demon_ryu" to "demon_king",
        "void_kage" to "soul_reaper",
        "samurai_x" to "soul_reaper",
        "cyber_king" to "cyber_boy",
        "solar_knight" to "rayo_storm",
        "toxic_boy" to "rayo_storm",
        "cyber_girl" to "shadow_girl",
        "demoness" to "shadow_girl",
        "bunny_girl" to "hikari",
        "zero_ice" to "kitsune"
    )

    fun canonicalId(id: String?): String {
        val clean = id?.trim()?.lowercase().orEmpty()
        return legacyAliases[clean] ?: clean.takeIf { c -> all.any { it.id == c } } ?: DEFAULT_SKIN_ID
    }

    fun byId(id: String?): SkinDefinition {
        val target = canonicalId(id)
        return all.firstOrNull { it.id == target } ?: all.first()
    }
}
