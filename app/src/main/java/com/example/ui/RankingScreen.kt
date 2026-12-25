package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
import com.example.data.RankingEntryDoc
import com.example.game.RankCatalog
import com.example.game.RankTier
import com.example.game.SkinCatalog
import com.example.ui.theme.ArenaOutline
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.IceText
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ShieldMint
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple

/**
 * Monthly Ranking & Competitive Ranks screen.
 * Displays real Firestore monthly leaderboard entries ordered by RP (no fake players),
 * plus a full breakdown of all 7 competitive ranks from Bronce to Cyber Leyenda.
 */
@Composable
fun RankingScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    isGuestMode: Boolean,
    rankingState: UiState<List<RankingEntryDoc>>,
    statusMessage: String?,
    onRefresh: () -> Unit,
    onConnectGoogle: () -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableIntStateOf(0) }
    val monthKey = remember(profile.rankMonth) { profile.rankMonth.ifBlank { RankCatalog.currentMonthKey() } }
    val monthLabel = remember(monthKey) { RankCatalog.formatMonthSpanish(monthKey) }
    val rankProgress = remember(profile.monthlyRankPoints) { RankCatalog.progressFor(profile.monthlyRankPoints) }

    CyberScreenShell(
        title = "RANKING • ${monthLabel.uppercase()}",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.Leaderboard,
        titleAccent = TacticalAmber,
        trailingAction = {
            if (!isGuestMode) {
                OutlinedButton(
                    onClick = onRefresh,
                    border = BorderStroke(1.dp, CyberCyan),
                    modifier = Modifier.height(48.dp).testTag("ranking_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar", tint = CyberCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ACTUALIZAR", color = CyberCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                }
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Left summary panel: My current Rank & Monthly Progress
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ArenaSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.4.dp, Color(rankProgress.current.colorHex).copy(alpha = 0.85f)),
                modifier = Modifier.width(248.dp).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RankBadgeEmblem(rank = rankProgress.current, size = 62.dp)
                    Text(
                        text = rankProgress.current.name.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(rankProgress.current.colorHex),
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "${rankProgress.points} RP • $monthLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = IceText,
                        fontWeight = FontWeight.Bold
                    )
                    LinearProgressIndicator(
                        progress = { rankProgress.progressToNext },
                        color = Color(rankProgress.current.colorHex),
                        trackColor = ObsidianBg,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = if (rankProgress.next != null) {
                            "Faltan ${rankProgress.pointsNeededForNext} RP para ${rankProgress.next.name}"
                        } else {
                            "¡Estás en el rango máximo!"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedIce
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${profile.monthlyWins}", style = MaterialTheme.typography.titleSmall, color = TacticalAmber, fontWeight = FontWeight.Black)
                            Text("Victorias", style = MaterialTheme.typography.labelSmall, color = MutedIce)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${profile.monthlyMatches}", style = MaterialTheme.typography.titleSmall, color = CyberCyan, fontWeight = FontWeight.Black)
                            Text("Partidas", style = MaterialTheme.typography.labelSmall, color = MutedIce)
                        }
                    }
                    Text(
                        text = "Victoria: +35 RP • +3/baja\nEmpate: +12 RP • Derrota: +4 RP",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShieldMint
                    )
                }
            }

            // Right side: Tabs (TOP MENSUAL / RANGOS)
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { tab = 0 },
                        shape = RoundedCornerShape(10.dp),
                        color = if (tab == 0) TacticalAmber else ArenaSurface,
                        border = BorderStroke(1.dp, if (tab == 0) TacticalAmber else ArenaOutline),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("ranking_tab_leaderboard")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = if (tab == 0) ObsidianBg else TacticalAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("TOP MENSUAL", color = if (tab == 0) ObsidianBg else IceText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
                        }
                    }
                    Surface(
                        onClick = { tab = 1 },
                        shape = RoundedCornerShape(10.dp),
                        color = if (tab == 1) CyberCyan else ArenaSurface,
                        border = BorderStroke(1.dp, if (tab == 1) CyberCyan else ArenaOutline),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("ranking_tab_tiers")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.MilitaryTech, contentDescription = null, tint = if (tab == 1) ObsidianBg else CyberCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("RANGOS (${RankCatalog.tiers.size})", color = if (tab == 1) ObsidianBg else IceText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
                        }
                    }
                }

                if (tab == 0) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ArenaSurface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, ArenaOutline),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        when {
                            isGuestMode -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        "Tu progreso local: ${profile.displayName} • ${profile.monthlyRankPoints} RP (${rankProgress.current.name})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = IceText,
                                        fontWeight = FontWeight.Black
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Conecta Google para competir en el ranking mensual global contra otros jugadores.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedIce
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = onConnectGoogle,
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                                        modifier = Modifier.height(48.dp).testTag("ranking_connect_google")
                                    ) {
                                        Text("CONECTAR GOOGLE", fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                            rankingState is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = CyberCyan)
                            }
                            rankingState is UiState.Error -> Column(
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(rankingState.message, color = CriticalRed, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = onRefresh, modifier = Modifier.height(48.dp)) { Text("Reintentar") }
                            }
                            rankingState is UiState.Success -> {
                                val entries = rankingState.data
                                if (entries.isEmpty()) {
                                    Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            "¡Aún no hay jugadores registrados este mes! Juega una partida para liderar el ranking de $monthLabel.",
                                            color = MutedIce,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        itemsIndexed(entries, key = { _, e -> e.userId }) { idx, entry ->
                                            val isMe = entry.userId == profile.userId
                                            val rank = RankCatalog.rankFor(entry.rankPoints)
                                            val posColor = when (idx) {
                                                0 -> TacticalAmber
                                                1 -> Color(0xFFC0D0E0)
                                                2 -> Color(0xFFCD7F32)
                                                else -> MutedIce
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isMe) VoidPurple.copy(alpha = 0.28f) else ArenaSurfaceElevated,
                                                border = BorderStroke(
                                                    if (isMe || idx < 3) 1.4.dp else 1.dp,
                                                    if (isMe) CyberCyan else if (idx < 3) posColor else ArenaOutline
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(32.dp)
                                                            .clip(CircleShape)
                                                            .background(posColor.copy(alpha = 0.20f))
                                                            .border(1.dp, posColor, CircleShape),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            "#${idx + 1}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = posColor,
                                                            fontWeight = FontWeight.Black
                                                        )
                                                    }
                                                    if (isMe && profile.avatarUri.isNotBlank()) {
                                                        AvatarCircle(profile.avatarUri, modifier = Modifier.size(38.dp), borderColor = Color(rank.colorHex))
                                                    } else {
                                                        SkinEmblem(SkinCatalog.byId(entry.equippedSkinId), size = 38.dp)
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Text(
                                                                if (isMe) "${entry.displayName} (Tú)" else entry.displayName,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = IceText,
                                                                fontWeight = FontWeight.Black,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            BadgeRow(entry.badges.mapNotNull { PlayerBadge.fromRaw(it) })
                                                        }
                                                        Text(
                                                            "${rank.name} • NV.${entry.level} • ${entry.wins} victorias",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(rank.colorHex),
                                                            maxLines = 1
                                                        )
                                                    }
                                                    Text(
                                                        "${entry.rankPoints} RP",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = TacticalAmber,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(RankCatalog.tiers, key = { _, t -> t.id }) { _, tier ->
                            val isCurrent = tier.id == rankProgress.current.id
                            val unlocked = profile.monthlyRankPoints >= tier.minPoints
                            val color = Color(tier.colorHex)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isCurrent) color.copy(alpha = 0.22f) else ArenaSurface.copy(alpha = 0.90f),
                                border = BorderStroke(if (isCurrent) 1.6.dp else 1.dp, if (isCurrent || unlocked) color else ArenaOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RankBadgeEmblem(rank = tier, size = 44.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tier.name, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Black)
                                        Text(tier.description, style = MaterialTheme.typography.bodySmall, color = MutedIce)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = color.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, color.copy(alpha = 0.7f))
                                    ) {
                                        Text(
                                            text = if (isCurrent) "ACTUAL" else "${tier.minPoints}+ RP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = color,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RankBadgeEmblem(
    rank: RankTier,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp
) {
    val color = Color(rank.colorHex)
    val icon = when (rank.id) {
        "leyenda" -> Icons.Rounded.WorkspacePremium
        "maestro", "diamante" -> Icons.Rounded.EmojiEvents
        "platino", "oro" -> Icons.Rounded.MilitaryTech
        else -> Icons.Rounded.Shield
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f))
            .border(1.8.dp, color, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = rank.name, tint = color, modifier = Modifier.size(size * 0.56f))
    }
}
