package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.MailMessageDoc
import com.example.game.AccessoryDefinition
import com.example.game.AccessoryStyle
import com.example.game.BundleDefinition
import com.example.game.EconomyCatalog
import com.example.game.EmoteDefinition
import com.example.game.EmoteStyle
import com.example.game.GameEventDefinition
import com.example.game.MissionStatKey
import com.example.game.PassTierReward
import com.example.game.SilhouetteStyle
import com.example.game.SkinCatalog
import com.example.game.SkinDefinition
import com.example.game.SkinRarity
import com.example.game.WeaponDefinition
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ShieldMint
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple

/**
 * Rich, layered neon emblem badges for every Cyberclub item, emote, reward, and UI section.
 * Replaces flat colored squares with crisp silhouettes, rarity borders, and expressive icons.
 */
@Composable
fun SectionHeaderBadge(
    icon: ImageVector,
    accent: Color,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.30f))
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.34f), ObsidianBg.copy(alpha = 0.90f))
                )
            )
            .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(size * 0.30f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size * 0.60f)
        )
    }
}

@Composable
private fun RarityEmblemFrame(
    primary: Color,
    secondary: Color,
    accent: Color,
    rarity: SkinRarity,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(size * 0.28f)
    val borderColor = Color(rarity.colorHex)
    val borderBrush = if (rarity == SkinRarity.MITICA) {
        Brush.linearGradient(listOf(Color(0xFFFF7A1A), Color(0xFFFFE066), Color(0xFFB54CFF)))
    } else {
        Brush.linearGradient(listOf(borderColor.copy(alpha = 0.95f), borderColor.copy(alpha = 0.75f)))
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.92f),
                        secondary.copy(alpha = 0.42f),
                        ObsidianBg.copy(alpha = 0.96f)
                    )
                )
            )
            .border(if (rarity == SkinRarity.MITICA) 2.dp else 1.5.dp, borderBrush, shape),
        contentAlignment = Alignment.Center
    ) {
        // Diagonal subtle cyber sheen + corner rarity dot
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = accent.copy(alpha = 0.22f),
                radius = this.size.minDimension * 0.36f,
                center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            )
            drawLine(
                color = borderColor.copy(alpha = 0.45f),
                start = Offset(this.size.width * 0.14f, this.size.height * 0.12f),
                end = Offset(this.size.width * 0.52f, this.size.height * 0.12f),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )
        }
        content()
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(borderColor)
        )
    }
}

@Composable
fun SkinEmblem(
    skin: SkinDefinition,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val primary = Color(skin.primaryHex)
    val secondary = Color(skin.secondaryHex)
    val accent = Color(skin.accentHex)
    val hair = Color(skin.hairHex)
    val skinTone = Color(skin.skinToneHex)
    RarityEmblemFrame(primary, secondary, accent, skin.rarity, size, modifier) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.14f)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f

            // Signature headgear behind/above head
            when (skin.silhouette) {
                SilhouetteStyle.DEMON_KING, SilhouetteStyle.SHADOW_GIRL -> {
                    val leftHorn = Path().apply {
                        moveTo(cx - w * 0.26f, h * 0.36f)
                        lineTo(cx - w * 0.38f, h * 0.02f)
                        lineTo(cx - w * 0.10f, h * 0.26f)
                        close()
                    }
                    val rightHorn = Path().apply {
                        moveTo(cx + w * 0.26f, h * 0.36f)
                        lineTo(cx + w * 0.38f, h * 0.02f)
                        lineTo(cx + w * 0.10f, h * 0.26f)
                        close()
                    }
                    drawPath(leftHorn, secondary)
                    drawPath(rightHorn, secondary)
                }
                SilhouetteStyle.KITSUNE, SilhouetteStyle.NEKO_GIRL -> {
                    val outerEarColor = Color(0xFFF8F4FC)
                    val lEar = Path().apply {
                        moveTo(cx - w * 0.36f, h * 0.38f); lineTo(cx - w * 0.28f, h * 0.00f); lineTo(cx - w * 0.08f, h * 0.28f); close()
                    }
                    val rEar = Path().apply {
                        moveTo(cx + w * 0.36f, h * 0.38f); lineTo(cx + w * 0.28f, h * 0.00f); lineTo(cx + w * 0.08f, h * 0.28f); close()
                    }
                    drawPath(lEar, outerEarColor)
                    drawPath(rEar, outerEarColor)
                    val lIn = Path().apply {
                        moveTo(cx - w * 0.29f, h * 0.32f); lineTo(cx - w * 0.26f, h * 0.10f); lineTo(cx - w * 0.14f, h * 0.28f); close()
                    }
                    val rIn = Path().apply {
                        moveTo(cx + w * 0.29f, h * 0.32f); lineTo(cx + w * 0.26f, h * 0.10f); lineTo(cx + w * 0.14f, h * 0.28f); close()
                    }
                    drawPath(lIn, secondary)
                    drawPath(rIn, secondary)
                }
                SilhouetteStyle.HIKARI -> {
                    val lBow = Path().apply {
                        moveTo(cx - w * 0.36f, h * 0.34f); lineTo(cx - w * 0.24f, h * 0.06f); lineTo(cx - w * 0.06f, h * 0.28f); close()
                    }
                    val rBow = Path().apply {
                        moveTo(cx + w * 0.36f, h * 0.34f); lineTo(cx + w * 0.24f, h * 0.06f); lineTo(cx + w * 0.06f, h * 0.28f); close()
                    }
                    drawPath(lBow, secondary)
                    drawPath(rBow, secondary)
                }
                SilhouetteStyle.IZUMI -> {
                    // Blue headphones on sides
                    drawCircle(secondary, radius = w * 0.14f, center = Offset(cx - w * 0.36f, h * 0.56f))
                    drawCircle(secondary, radius = w * 0.14f, center = Offset(cx + w * 0.36f, h * 0.56f))
                }
                SilhouetteStyle.FROST_QUEEN -> {
                    val crown = Path().apply {
                        moveTo(cx - w * 0.28f, h * 0.28f)
                        lineTo(cx - w * 0.22f, h * 0.08f)
                        lineTo(cx - w * 0.08f, h * 0.20f)
                        lineTo(cx, h * 0.00f)
                        lineTo(cx + w * 0.08f, h * 0.20f)
                        lineTo(cx + w * 0.22f, h * 0.08f)
                        lineTo(cx + w * 0.28f, h * 0.28f)
                        close()
                    }
                    drawPath(crown, accent)
                }
                SilhouetteStyle.GOLDEN_PHARAOH -> {
                    drawCircle(accent, radius = w * 0.13f, center = Offset(cx, h * 0.12f))
                    drawRoundRect(
                        color = secondary,
                        topLeft = Offset(cx - w * 0.38f, h * 0.26f),
                        size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.52f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f, w * 0.12f)
                    )
                }
                SilhouetteStyle.SAKURA_WITCH -> {
                    val brim = androidx.compose.ui.geometry.Size(w * 0.88f, h * 0.14f)
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(cx - brim.width * 0.5f, h * 0.22f),
                        size = brim,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.07f, w * 0.07f)
                    )
                    val cone = Path().apply {
                        moveTo(cx - w * 0.26f, h * 0.26f)
                        lineTo(cx + w * 0.06f, h * -0.02f)
                        lineTo(cx + w * 0.26f, h * 0.26f)
                        close()
                    }
                    drawPath(cone, primary)
                    drawLine(secondary, Offset(cx - w * 0.24f, h * 0.23f), Offset(cx + w * 0.24f, h * 0.23f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                }
                SilhouetteStyle.MECHA_TITAN -> {
                    drawLine(accent, Offset(cx - w * 0.30f, h * 0.26f), Offset(cx - w * 0.34f, h * 0.02f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(cx + w * 0.30f, h * 0.26f), Offset(cx + w * 0.34f, h * 0.02f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                    drawCircle(secondary, radius = w * 0.06f, center = Offset(cx - w * 0.34f, h * 0.02f))
                    drawCircle(secondary, radius = w * 0.06f, center = Offset(cx + w * 0.34f, h * 0.02f))
                }
                SilhouetteStyle.TOXIC_PUNK -> {
                    val mohawk = Path().apply {
                        moveTo(cx - w * 0.16f, h * 0.28f)
                        lineTo(cx - w * 0.10f, h * 0.02f)
                        lineTo(cx, h * 0.18f)
                        lineTo(cx + w * 0.08f, h * 0.00f)
                        lineTo(cx + w * 0.16f, h * 0.28f)
                        close()
                    }
                    drawPath(mohawk, secondary)
                }
                SilhouetteStyle.CYBER_NINJA -> {
                    drawLine(accent, Offset(cx + w * 0.26f, h * 0.28f), Offset(cx + w * 0.44f, h * 0.14f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                    drawLine(secondary, Offset(cx + w * 0.26f, h * 0.34f), Offset(cx + w * 0.46f, h * 0.28f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                }
                SilhouetteStyle.RYU -> {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(cx - w * 0.36f, h * 0.22f),
                        size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.12f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f, w * 0.06f)
                    )
                    drawLine(accent, Offset(cx + w * 0.28f, h * 0.28f), Offset(cx + w * 0.46f, h * 0.18f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                }
                SilhouetteStyle.KAMI -> {
                    drawRoundRect(
                        color = secondary,
                        topLeft = Offset(cx - w * 0.34f, h * 0.78f),
                        size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.14f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.07f, w * 0.07f)
                    )
                }
                SilhouetteStyle.CRIMSON_EMPEROR, SilhouetteStyle.BLOOD_VALKYRIE -> {
                    val crown = Path().apply {
                        moveTo(cx - w * 0.30f, h * 0.28f)
                        lineTo(cx - w * 0.24f, h * 0.06f)
                        lineTo(cx - w * 0.08f, h * 0.20f)
                        lineTo(cx, h * -0.02f)
                        lineTo(cx + w * 0.08f, h * 0.20f)
                        lineTo(cx + w * 0.24f, h * 0.06f)
                        lineTo(cx + w * 0.30f, h * 0.28f)
                        close()
                    }
                    drawPath(crown, secondary)
                }
                SilhouetteStyle.AURORA_DIVA -> {
                    drawCircle(accent, radius = w * 0.14f, center = Offset(cx - w * 0.34f, h * 0.44f))
                    drawCircle(secondary, radius = w * 0.14f, center = Offset(cx + w * 0.34f, h * 0.44f))
                }
                SilhouetteStyle.OBSIDIAN_KNIGHT -> {
                    val crest = Path().apply {
                        moveTo(cx - w * 0.08f, h * 0.26f)
                        lineTo(cx, h * -0.02f)
                        lineTo(cx + w * 0.08f, h * 0.26f)
                        close()
                    }
                    drawPath(crest, secondary)
                }
                SilhouetteStyle.NEON_SKATER -> {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(cx - w * 0.30f, h * 0.14f),
                        size = androidx.compose.ui.geometry.Size(w * 0.60f, h * 0.14f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f, w * 0.06f)
                    )
                }
                SilhouetteStyle.AZURE_SCOUT -> {
                    drawRoundRect(
                        color = secondary,
                        topLeft = Offset(cx - w * 0.36f, h * 0.16f),
                        size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.16f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f, w * 0.08f)
                    )
                }
                SilhouetteStyle.DEMON_SAMURAI, SilhouetteStyle.SHADOW_REAPER,
                SilhouetteStyle.CRIMSON_NINJA, SilhouetteStyle.DRAGON_TYRANT -> {
                    val leftHorn = Path().apply {
                        moveTo(cx - w * 0.26f, h * 0.36f)
                        lineTo(cx - w * 0.38f, h * 0.00f)
                        lineTo(cx - w * 0.10f, h * 0.24f)
                        close()
                    }
                    val rightHorn = Path().apply {
                        moveTo(cx + w * 0.26f, h * 0.36f)
                        lineTo(cx + w * 0.38f, h * 0.00f)
                        lineTo(cx + w * 0.10f, h * 0.24f)
                        close()
                    }
                    drawPath(leftHorn, secondary)
                    drawPath(rightHorn, secondary)
                }
                SilhouetteStyle.ANGEL_DIVINE, SilhouetteStyle.GALAXY_MASTER -> {
                    drawOval(
                        color = if (skin.silhouette == SilhouetteStyle.ANGEL_DIVINE) secondary else accent,
                        topLeft = Offset(cx - w * 0.32f, h * 0.03f),
                        size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.16f),
                        style = Stroke(width = w * 0.06f)
                    )
                }
                SilhouetteStyle.KING_CHAOS -> {
                    val crown = Path().apply {
                        moveTo(cx - w * 0.32f, h * 0.26f)
                        lineTo(cx - w * 0.24f, h * 0.04f)
                        lineTo(cx - w * 0.10f, h * 0.18f)
                        lineTo(cx, h * -0.02f)
                        lineTo(cx + w * 0.10f, h * 0.18f)
                        lineTo(cx + w * 0.24f, h * 0.04f)
                        lineTo(cx + w * 0.32f, h * 0.26f)
                        close()
                    }
                    drawPath(crown, secondary)
                }
                else -> Unit
            }

            // Iconic Roblox-style rounded-square anime head
            val headSize = androidx.compose.ui.geometry.Size(w * 0.62f, h * 0.54f)
            val headTopLeft = Offset(cx - headSize.width * 0.5f, h * 0.28f)
            drawRoundRect(
                color = skinTone,
                topLeft = headTopLeft,
                size = headSize,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f, w * 0.14f)
            )
            // Hair cap strictly above eyes
            drawRoundRect(
                color = hair,
                topLeft = Offset(cx - w * 0.34f, h * 0.20f),
                size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.20f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f, w * 0.10f)
            )

            // Crisp face details matching 3D decal
            when (skin.silhouette) {
                SilhouetteStyle.CYBER_BOY, SilhouetteStyle.RAYO_STORM, SilhouetteStyle.CYBER_NINJA -> {
                    drawRoundRect(
                        color = Color(0xFF161326),
                        topLeft = Offset(cx - w * 0.28f, h * 0.45f),
                        size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.17f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f, w * 0.05f)
                    )
                    drawLine(accent, Offset(cx - w * 0.20f, h * 0.56f), Offset(cx - w * 0.04f, h * 0.49f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(cx + w * 0.04f, h * 0.56f), Offset(cx + w * 0.20f, h * 0.49f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                }
                SilhouetteStyle.MECHA_TITAN, SilhouetteStyle.OBSIDIAN_KNIGHT -> {
                    drawRoundRect(
                        color = Color(0xFF0E1624),
                        topLeft = Offset(cx - w * 0.28f, h * 0.42f),
                        size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.22f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f, w * 0.06f)
                    )
                    drawRoundRect(
                        color = if (skin.silhouette == SilhouetteStyle.OBSIDIAN_KNIGHT) secondary else accent,
                        topLeft = Offset(cx - w * 0.22f, h * 0.49f),
                        size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.09f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f, w * 0.04f)
                    )
                }
                SilhouetteStyle.NEKO_GIRL -> {
                    drawCircle(secondary, radius = w * 0.085f, center = Offset(cx - w * 0.13f, h * 0.54f))
                    drawLine(Color(0xFF3A1E3E), Offset(cx + w * 0.06f, h * 0.55f), Offset(cx + w * 0.20f, h * 0.51f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                }
                SilhouetteStyle.SENPAI_DARK, SilhouetteStyle.DEMON_KING, SilhouetteStyle.TOXIC_PUNK,
                SilhouetteStyle.VOID_EMPEROR, SilhouetteStyle.FROST_SPECTER, SilhouetteStyle.SHADOW_REAPER,
                SilhouetteStyle.CRIMSON_NINJA, SilhouetteStyle.GALAXY_MASTER, SilhouetteStyle.DRAGON_TYRANT,
                SilhouetteStyle.NEON_PRINCE -> {
                    drawCircle(secondary, radius = w * 0.075f, center = Offset(cx - w * 0.13f, h * 0.51f))
                    drawCircle(secondary, radius = w * 0.075f, center = Offset(cx + w * 0.13f, h * 0.51f))
                    drawRoundRect(
                        color = Color(0xFF131118),
                        topLeft = Offset(cx - w * 0.28f, h * 0.62f),
                        size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.20f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f, w * 0.05f)
                    )
                }
                else -> {
                    drawCircle(secondary, radius = w * 0.08f, center = Offset(cx - w * 0.13f, h * 0.53f))
                    drawCircle(secondary, radius = w * 0.08f, center = Offset(cx + w * 0.13f, h * 0.53f))
                    drawCircle(Color.White, radius = w * 0.03f, center = Offset(cx - w * 0.15f, h * 0.51f))
                    drawCircle(Color.White, radius = w * 0.03f, center = Offset(cx + w * 0.11f, h * 0.51f))
                }
            }
            if (skin.silhouette == SilhouetteStyle.KITSUNE) {
                drawLine(secondary, Offset(cx - w * 0.26f, h * 0.62f), Offset(cx - w * 0.14f, h * 0.66f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
                drawLine(secondary, Offset(cx + w * 0.26f, h * 0.62f), Offset(cx + w * 0.14f, h * 0.66f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
            }

            // Clean shoulders/collar bar
            drawRoundRect(
                color = secondary,
                topLeft = Offset(cx - w * 0.28f, h * 0.84f),
                size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.14f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f, w * 0.06f)
            )
        }
        val cornerIcon = skinMotifIcon(skin.silhouette)
        Icon(
            imageVector = cornerIcon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(2.dp)
                .size(size * 0.30f)
                .background(ObsidianBg.copy(alpha = 0.85f), CircleShape)
                .padding(1.dp)
        )
    }
}

private fun skinMotifIcon(style: SilhouetteStyle): ImageVector = when (style) {
    SilhouetteStyle.RYU -> Icons.Rounded.LocalFireDepartment
    SilhouetteStyle.KAMI -> Icons.Rounded.AutoAwesome
    SilhouetteStyle.CRIMSON_EMPEROR -> Icons.Rounded.WorkspacePremium
    SilhouetteStyle.BLOOD_VALKYRIE -> Icons.Rounded.LocalFireDepartment
    SilhouetteStyle.AURORA_DIVA -> Icons.Rounded.MusicNote
    SilhouetteStyle.OBSIDIAN_KNIGHT -> Icons.Rounded.Security
    SilhouetteStyle.NEON_SKATER -> Icons.Rounded.Bolt
    SilhouetteStyle.AZURE_SCOUT -> Icons.Rounded.Star
    SilhouetteStyle.SENPAI_DARK -> Icons.Rounded.LocalFireDepartment
    SilhouetteStyle.NEKO_GIRL -> Icons.Rounded.Pets
    SilhouetteStyle.IZUMI -> Icons.Rounded.HeadsetMic
    SilhouetteStyle.KITSUNE -> Icons.Rounded.Flare
    SilhouetteStyle.CYBER_BOY -> Icons.Rounded.Code
    SilhouetteStyle.SHADOW_GIRL -> Icons.Rounded.NightlightRound
    SilhouetteStyle.DEMON_KING -> Icons.Rounded.LocalFireDepartment
    SilhouetteStyle.HIKARI -> Icons.Rounded.AutoAwesome
    SilhouetteStyle.SOUL_REAPER -> Icons.Rounded.Security
    SilhouetteStyle.RAYO_STORM -> Icons.Rounded.Bolt
    SilhouetteStyle.FROST_QUEEN -> Icons.Rounded.AcUnit
    SilhouetteStyle.GOLDEN_PHARAOH -> Icons.Rounded.WbSunny
    SilhouetteStyle.CYBER_NINJA -> Icons.Rounded.Security
    SilhouetteStyle.SAKURA_WITCH -> Icons.Rounded.Star
    SilhouetteStyle.MECHA_TITAN -> Icons.Rounded.RocketLaunch
    SilhouetteStyle.TOXIC_PUNK -> Icons.Rounded.Science
    SilhouetteStyle.VOID_EMPEROR -> Icons.Rounded.AutoAwesome
    SilhouetteStyle.DEMON_SAMURAI -> Icons.Rounded.LocalFireDepartment
    SilhouetteStyle.ANGEL_DIVINE -> Icons.Rounded.WbSunny
    SilhouetteStyle.FROST_SPECTER -> Icons.Rounded.AcUnit
    SilhouetteStyle.KING_CHAOS -> Icons.Rounded.WorkspacePremium
    SilhouetteStyle.SHADOW_REAPER -> Icons.Rounded.NightlightRound
    SilhouetteStyle.CRIMSON_NINJA -> Icons.Rounded.FlashOn
    SilhouetteStyle.GALAXY_MASTER -> Icons.Rounded.Star
    SilhouetteStyle.DRAGON_TYRANT -> Icons.Rounded.LocalFireDepartment
    SilhouetteStyle.NEON_PRINCE -> Icons.Rounded.Bolt
}

@Composable
fun WeaponEmblem(
    weapon: WeaponDefinition,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(weapon.accentHex)
    RarityEmblemFrame(Color(0xFF14182B), accent, accent, weapon.rarity, size, modifier) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
            val w = this.size.width
            val h = this.size.height
            // Diagonal futuristic blaster silhouette
            drawLine(
                color = Color(0xFFEAF2FF),
                start = Offset(w * 0.10f, h * 0.68f),
                end = Offset(w * 0.86f, h * 0.28f),
                strokeWidth = w * 0.20f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = accent,
                start = Offset(w * 0.22f, h * 0.62f),
                end = Offset(w * 0.90f, h * 0.26f),
                strokeWidth = w * 0.08f,
                cap = StrokeCap.Round
            )
            // Grip
            drawLine(
                color = accent.copy(alpha = 0.9f),
                start = Offset(w * 0.34f, h * 0.56f),
                end = Offset(w * 0.28f, h * 0.86f),
                strokeWidth = w * 0.13f,
                cap = StrokeCap.Round
            )
            // Muzzle spark
            drawCircle(accent, radius = w * 0.09f, center = Offset(w * 0.90f, h * 0.24f))
        }
        Icon(
            imageVector = when (weapon.id) {
                "neon_railgun" -> Icons.Rounded.GpsFixed
                "solar_cannon" -> Icons.Rounded.WbSunny
                "plasma_smg" -> Icons.Rounded.FlashOn
                "void_blaster" -> Icons.Rounded.AutoAwesome
                else -> Icons.Rounded.Bolt
            },
            contentDescription = null,
            tint = accent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(2.dp)
                .size(size * 0.32f)
                .background(ObsidianBg.copy(alpha = 0.85f), CircleShape)
                .padding(1.dp)
        )
    }
}

@Composable
fun AccessoryEmblem(
    accessory: AccessoryDefinition,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(accessory.accentHex)
    val icon = when (accessory.style) {
        AccessoryStyle.HOLO_CROWN -> Icons.Rounded.WorkspacePremium
        AccessoryStyle.CYBER_WINGS -> Icons.Rounded.RocketLaunch
        AccessoryStyle.VOID_HALO -> Icons.Rounded.AutoAwesome
        AccessoryStyle.DUAL_BLADES -> Icons.Rounded.Security
        AccessoryStyle.NONE -> Icons.Rounded.Face
    }
    RarityEmblemFrame(VoidPurple.copy(alpha = 0.55f), accent, accent, accessory.rarity, size, modifier) {
        Icon(
            imageVector = icon,
            contentDescription = accessory.name,
            tint = accent,
            modifier = Modifier.size(size * 0.58f)
        )
    }
}

@Composable
fun EmoteEmblem(
    emote: EmoteDefinition,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(emote.accentHex)
    val icon = emoteIcon(emote.style)
    RarityEmblemFrame(Color(0xFF191230), accent, accent, emote.rarity, size, modifier) {
        Icon(
            imageVector = icon,
            contentDescription = emote.name,
            tint = accent,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

fun emoteIcon(style: EmoteStyle): ImageVector = when (style) {
    EmoteStyle.SALUDO -> Icons.Rounded.BackHand
    EmoteStyle.VICTORIA_PRO -> Icons.Rounded.EmojiEvents
    EmoteStyle.BAILE_NEON -> Icons.Rounded.MusicNote
    EmoteStyle.FLEX_CYBER -> Icons.Rounded.FitnessCenter
    EmoteStyle.CORONA_GG -> Icons.Rounded.WorkspacePremium
    EmoteStyle.RISA_HOLO -> Icons.Rounded.SentimentVerySatisfied
    EmoteStyle.APLAUSO_VIP -> Icons.Rounded.Celebration
    EmoteStyle.SALTO_ESTELAR -> Icons.Rounded.Star
    EmoteStyle.CORAZON_CYBER -> Icons.Rounded.Favorite
    EmoteStyle.FUEGO_PRO -> Icons.Rounded.LocalFireDepartment
    EmoteStyle.PAZ_NEON -> Icons.Rounded.ThumbUp
    EmoteStyle.DAB_HOLO -> Icons.Rounded.FlashOn
    EmoteStyle.NINJA_POSE -> Icons.Rounded.Security
    EmoteStyle.MENTE_FRIA -> Icons.Rounded.SelfImprovement
}

@Composable
fun BundleEmblem(
    bundle: BundleDefinition,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    val borderColor = Color(bundle.rarity.colorHex)
    RarityEmblemFrame(VoidPurple.copy(alpha = 0.72f), borderColor, TacticalAmber, bundle.rarity, size, modifier) {
        Icon(
            imageVector = Icons.Rounded.CardGiftcard,
            contentDescription = bundle.name,
            tint = borderColor,
            modifier = Modifier.size(size * 0.54f)
        )
        Icon(
            imageVector = Icons.Rounded.Diamond,
            contentDescription = null,
            tint = CyberCyan,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-2).dp, y = (-2).dp)
                .size(size * 0.30f)
                .background(ObsidianBg.copy(alpha = 0.9f), CircleShape)
                .padding(1.dp)
        )
    }
}

@Composable
fun CurrencyRewardEmblem(
    coins: Int,
    diamonds: Int,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val primary = if (diamonds >= 35) CyberCyan else TacticalAmber
    val icon = if (diamonds >= 35) Icons.Rounded.Diamond else Icons.Rounded.MonetizationOn
    val rarity = if (diamonds >= 40) SkinRarity.EPICA else SkinRarity.RARA
    RarityEmblemFrame(Color(0xFF14182B), primary, primary, rarity, size, modifier) {
        Icon(
            imageVector = icon,
            contentDescription = if (diamonds > 0) "Diamantes" else "Monedas",
            tint = primary,
            modifier = Modifier.size(size * 0.54f)
        )
        if (coins > 0 && diamonds > 0) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = null,
                tint = TacticalAmber,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(size * 0.34f)
                    .background(ObsidianBg.copy(alpha = 0.88f), CircleShape)
                    .padding(1.dp)
            )
        }
    }
}

@Composable
fun PassRewardEmblem(
    reward: PassTierReward,
    isPremiumTrack: Boolean,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val skinId = if (isPremiumTrack) reward.premiumSkinId else reward.freeSkinId
    val weaponId = if (isPremiumTrack) reward.premiumWeaponId else null
    val accessoryId = if (isPremiumTrack) reward.premiumAccessoryId else null
    val emoteId = if (isPremiumTrack) reward.premiumEmoteId else reward.freeEmoteId
    when {
        skinId != null -> SkinEmblem(SkinCatalog.byId(skinId), size, modifier)
        weaponId != null -> WeaponEmblem(EconomyCatalog.weaponById(weaponId), size, modifier)
        accessoryId != null -> AccessoryEmblem(EconomyCatalog.accessoryById(accessoryId), size, modifier)
        emoteId != null -> EmoteEmblem(EconomyCatalog.emoteById(emoteId), size, modifier)
        else -> CurrencyRewardEmblem(
            coins = if (isPremiumTrack) reward.premiumCoins else reward.freeCoins,
            diamonds = if (isPremiumTrack) reward.premiumDiamonds else reward.freeDiamonds,
            size = size,
            modifier = modifier
        )
    }
}

@Composable
fun MissionEmblem(
    statKey: MissionStatKey,
    isWeekly: Boolean,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = if (isWeekly) TacticalAmber else CyberCyan
    val icon = when (statKey) {
        MissionStatKey.MATCHES_PLAYED -> Icons.Rounded.SportsEsports
        MissionStatKey.WINS -> Icons.Rounded.EmojiEvents
        MissionStatKey.ELIMINATIONS -> Icons.Rounded.LocalFireDepartment
        MissionStatKey.SHOTS_HIT -> Icons.Rounded.GpsFixed
        MissionStatKey.ABILITIES_USED -> Icons.Rounded.AutoAwesome
        MissionStatKey.DASHES_USED -> Icons.AutoMirrored.Rounded.DirectionsRun
    }
    SectionHeaderBadge(icon = icon, accent = accent, size = size, modifier = modifier)
}

@Composable
fun EventEmblem(
    event: GameEventDefinition,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val skinId = event.skinRewardId
    if (!skinId.isNullOrBlank()) {
        SkinEmblem(SkinCatalog.byId(skinId), size = size, modifier = modifier)
    } else {
        SectionHeaderBadge(icon = Icons.Rounded.Celebration, accent = VoidPurple, size = size, modifier = modifier)
    }
}

@Composable
fun MailEmblem(
    mail: MailMessageDoc,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    if (mail.skinId.isNotBlank()) {
        SkinEmblem(SkinCatalog.byId(mail.skinId), size = size, modifier = modifier)
    } else {
        SectionHeaderBadge(
            icon = if (mail.claimed) Icons.Rounded.MarkEmailRead else Icons.Rounded.Mail,
            accent = if (mail.claimed) MutedIce else TacticalAmber,
            size = size,
            modifier = modifier
        )
    }
}
