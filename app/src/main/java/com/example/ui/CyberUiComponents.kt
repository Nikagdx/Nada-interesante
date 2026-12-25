package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
import com.example.game.SkinRarity
import com.example.ui.theme.ArenaOutline
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.IceText
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple

@Composable
fun CyberCityBackdrop(modifier: Modifier = Modifier, scrimAlpha: Float = 0.62f) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.img_cyberclub_city_lobby_1798175494589),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianBg.copy(alpha = scrimAlpha + 0.14f),
                            ArenaSurface.copy(alpha = scrimAlpha * 0.68f),
                            ObsidianBg.copy(alpha = scrimAlpha + 0.24f)
                        )
                    )
                )
        )
    }
}

@Composable
fun CyberScreenShell(
    title: String,
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    statusMessage: String?,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit,
    titleIcon: ImageVector? = null,
    titleAccent: Color = CyberCyan,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        CyberCityBackdrop(scrimAlpha = 0.72f)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ArenaSurface.copy(alpha = 0.9f))
                        .border(1.dp, ArenaOutline, RoundedCornerShape(12.dp))
                        .testTag("subscreen_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = CyberCyan)
                }
                if (titleIcon != null) {
                    SectionHeaderBadge(icon = titleIcon, accent = titleAccent, size = 34.dp)
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = IceText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                CurrencyPill(coins = profile.coins, diamonds = profile.diamonds)
                if (trailingAction != null) trailingAction()
            }
            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VoidPurple.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clickable { onDismissMessage() }
                ) {
                    Text(
                        text = statusMessage,
                        color = IceText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun CurrencyPill(coins: Long, diamonds: Long, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(ArenaSurface.copy(alpha = 0.92f))
            .border(1.dp, TacticalAmber.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.MonetizationOn, contentDescription = "Monedas", tint = TacticalAmber, modifier = Modifier.size(16.dp))
            Text(text = coins.toString(), style = MaterialTheme.typography.labelMedium, color = TacticalAmber, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.Diamond, contentDescription = "Diamantes", tint = CyberCyan, modifier = Modifier.size(16.dp))
            Text(text = diamonds.toString(), style = MaterialTheme.typography.labelMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun BadgeRow(badges: List<PlayerBadge>, modifier: Modifier = Modifier) {
    if (badges.isEmpty()) return
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        badges.forEach { badge ->
            val color = Color(badge.colorHex)
            val icon = when (badge) {
                PlayerBadge.OWNER -> Icons.Rounded.Shield
                PlayerBadge.ADMIN -> Icons.Rounded.Security
                PlayerBadge.MOD -> Icons.Rounded.VerifiedUser
                PlayerBadge.CREADOR -> Icons.Rounded.Star
                PlayerBadge.VERIFICADO -> Icons.Rounded.Verified
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(color.copy(alpha = 0.2f))
                    .border(1.dp, color.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(icon, contentDescription = badge.label, tint = color, modifier = Modifier.size(11.dp))
                Text(badge.label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun AvatarCircle(avatarUri: String, modifier: Modifier = Modifier, borderColor: Color = CyberCyan) {
    val model: Any? = remember(avatarUri) {
        when {
            avatarUri.isBlank() -> null
            avatarUri.startsWith("file://") -> {
                val file = java.io.File(android.net.Uri.parse(avatarUri).path.orEmpty())
                if (file.exists() && file.length() > 0L) file else null
            }
            avatarUri.startsWith("/") -> {
                val file = java.io.File(avatarUri)
                if (file.exists() && file.length() > 0L) file else null
            }
            else -> android.net.Uri.parse(avatarUri)
        }
    }
    var loadFailed by remember(avatarUri) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(ArenaSurfaceElevated)
            .border(2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (model != null && !loadFailed) {
            AsyncImage(
                model = model,
                contentDescription = "Avatar de jugador",
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                onSuccess = { loadFailed = false },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Rounded.Person, contentDescription = "Avatar", tint = MutedIce, modifier = Modifier.fillMaxSize(0.65f))
        }
    }
}

@Composable
fun RarityChip(rarity: SkinRarity, modifier: Modifier = Modifier) {
    val color = Color(rarity.colorHex)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = rarity.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Black
        )
    }
}
