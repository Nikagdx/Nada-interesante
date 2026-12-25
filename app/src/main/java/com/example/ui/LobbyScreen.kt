package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import android.content.Intent
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DuelRoomDoc
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
import com.example.data.UserStatsDoc
import com.example.game.ArenaTheme
import com.example.game.BotDifficulty
import com.example.game.CharacterAnimState
import com.example.game.EconomyCatalog
import com.example.game.EmoteDefinition
import com.example.game.RankCatalog
import com.example.game.SkinCatalog
import com.example.render.CharacterShowcaseView
import com.example.ui.theme.ArenaOutline
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.IceText
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple

/**
 * Renewed CYBERCLUB Landscape Lobby featuring a central interactive 3D character showcase,
 * animated cyberpunk city backdrop, compact left navigation hub (including permanent OWNER pill),
 * profile/currency top bar, and prominent golden JUGAR action with PvP & Bot controls.
 */
@Composable
fun LobbyScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    isOwnerSession: Boolean,
    isGuestMode: Boolean,
    unreadMailCount: Int,
    selectedTheme: ArenaTheme,
    selectedMaxRounds: Int,
    openDuelsState: UiState<List<DuelRoomDoc>>,
    statsState: UiState<UserStatsDoc?>,
    isBusy: Boolean,
    statusMessage: String?,
    onSelectTheme: (ArenaTheme) -> Unit,
    onSelectMaxRounds: (Int) -> Unit,
    onSelectBotDifficulty: (BotDifficulty) -> Unit,
    onStartBotDuel: () -> Unit,
    onCreateOnlineDuel: () -> Unit,
    onJoinDuelById: (String) -> Unit,
    onJoinDuelByCode: (String) -> Unit,
    onCreateDuoLite: (String) -> Unit = {},
    onJoinDuoLiteByCode: (String) -> Unit = {},
    onStartRandomMatch: () -> Unit = {},
    onStartDuoLiteRandom: () -> Unit = {},
    activeEmote: EmoteDefinition? = null,
    onTriggerEmote: (String) -> Unit = {},
    onAssignEmoteSlot: (Int, String) -> Unit = { _, _ -> },
    musicEnabled: Boolean = true,
    currentMusicTrack: LobbyTrack = LobbyTrack.NEON_CHILL,
    onToggleMusic: () -> Unit = {},
    onNextMusicTrack: () -> Unit = {},
    onNavigate: (AppDestination) -> Unit,
    onDismissMessage: () -> Unit,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit
) {
    val skin = remember(profile.equippedSkinId) { SkinCatalog.byId(profile.equippedSkinId) }
    val weapon = remember(profile.equippedWeaponId) { EconomyCatalog.weaponById(profile.equippedWeaponId) }
    val accessory = remember(profile.equippedAccessoryId) { EconomyCatalog.accessoryById(profile.equippedAccessoryId) }
    val equippedEmote = remember(profile.equippedEmoteId) { EconomyCatalog.emoteById(profile.equippedEmoteId) }

    var showPvpDialog by remember { mutableStateOf(false) }
    var showDuoLiteDialog by remember { mutableStateOf(false) }
    var showEmoteWheel by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var duoJoinCodeInput by remember { mutableStateOf("") }
    var duoCustomCodeInput by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        CyberCityBackdrop(scrimAlpha = 0.48f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Top bar: Profile avatar + level + badges + currency + sign out
            Row(
                modifier = Modifier.fillMaxWidth().height(50.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ArenaOutline),
                    modifier = Modifier
                        .clickable { onNavigate(AppDestination.Profile) }
                        .testTag("lobby_profile_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AvatarCircle(profile.avatarUri, modifier = Modifier.size(34.dp), borderColor = if (isOwnerSession) TacticalAmber else CyberCyan)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(profile.displayName, style = MaterialTheme.typography.labelMedium, color = IceText, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("NV.${profile.level}", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontWeight = FontWeight.Bold)
                            }
                            if (badges.isNotEmpty()) {
                                BadgeRow(badges)
                            } else {
                                LinearProgressIndicator(
                                    progress = { (profile.xp.toFloat() / profile.xpToNextLevel.toFloat()).coerceIn(0f, 1f) },
                                    color = CyberCyan,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.width(88.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }

                val currentRank = remember(profile.monthlyRankPoints) { RankCatalog.rankFor(profile.monthlyRankPoints) }
                Surface(
                    onClick = { onNavigate(AppDestination.Ranking) },
                    shape = RoundedCornerShape(12.dp),
                    color = ArenaSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.2.dp, Color(currentRank.colorHex).copy(alpha = 0.85f)),
                    modifier = Modifier.height(48.dp).testTag("lobby_rank_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        RankBadgeEmblem(rank = currentRank, size = 26.dp)
                        Column {
                            Text(
                                currentRank.name.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(currentRank.colorHex),
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            Text(
                                "${profile.monthlyRankPoints} RP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIce,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (isGuestMode) {
                    Surface(
                        onClick = onConnectGoogle,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        color = CyberCyan.copy(alpha = 0.22f),
                        border = BorderStroke(1.3.dp, CyberCyan),
                        modifier = Modifier.height(48.dp).testTag("guest_panel_google_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Login,
                                contentDescription = "Vincular con Google",
                                tint = CyberCyan,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                if (isBusy) "VINCULANDO..." else "VINCULAR GOOGLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = IceText,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))
                // Compact lobby music controls (mute/unmute + switch track)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ArenaSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (musicEnabled) CyberCyan.copy(alpha = 0.72f) else ArenaOutline),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleMusic,
                            modifier = Modifier.size(48.dp).testTag("lobby_music_toggle")
                        ) {
                            Icon(
                                imageVector = if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                contentDescription = if (musicEnabled) "Silenciar música" else "Activar música",
                                tint = if (musicEnabled) CyberCyan else MutedIce,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Surface(
                            onClick = onNextMusicTrack,
                            color = Color.Transparent,
                            modifier = Modifier.height(48.dp).testTag("lobby_music_next")
                        ) {
                            Row(
                                modifier = Modifier.padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    currentMusicTrack.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (musicEnabled) IceText else MutedIce,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Siguiente pista",
                                    tint = if (musicEnabled) TacticalAmber else MutedIce,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                CurrencyPill(coins = profile.coins, diamonds = profile.diamonds)

                if (isOwnerSession) {
                    Surface(
                        onClick = { onNavigate(AppDestination.OwnerPanel) },
                        shape = RoundedCornerShape(12.dp),
                        color = TacticalAmber.copy(alpha = 0.24f),
                        border = BorderStroke(1.5.dp, TacticalAmber),
                        modifier = Modifier.height(48.dp).testTag("lobby_owner_button")
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Shield, contentDescription = "Owner", tint = TacticalAmber, modifier = Modifier.size(18.dp))
                            Text("OWNER", style = MaterialTheme.typography.labelMedium, color = TacticalAmber, fontWeight = FontWeight.Black)
                        }
                    }
                }

                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ArenaSurface.copy(alpha = 0.85f))
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = stringResource(R.string.cd_sign_out), tint = MutedIce)
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VoidPurple.copy(alpha = 0.90f),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).clickable { onDismissMessage() }
                ) {
                    Text(statusMessage, color = IceText, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                }
            }

            Spacer(Modifier.height(6.dp))

            // Main middle split: Left compact nav | Center 3D character (no overlap!) | Right play card
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left compact 2-column feature rail
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.width(196.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LobbyNavTile(Icons.Rounded.Face, "PERSONAJES", CyberCyan, Modifier.weight(1f).testTag("nav_characters")) { onNavigate(AppDestination.Characters) }
                        LobbyNavTile(Icons.Rounded.Storefront, "TIENDA", TacticalAmber, Modifier.weight(1f).testTag("nav_shop")) { onNavigate(AppDestination.Shop) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LobbyNavTile(Icons.Rounded.Backpack, "INVENTARIO", VoidPurple, Modifier.weight(1f).testTag("nav_inventory")) { onNavigate(AppDestination.Inventory) }
                        LobbyNavTile(Icons.Rounded.MilitaryTech, "PASE NV.${profile.passTier}", TacticalAmber, Modifier.weight(1f).testTag("nav_pass")) { onNavigate(AppDestination.BattlePass) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LobbyNavTile(Icons.Rounded.EmojiEvents, "MISIONES", CyberCyan, Modifier.weight(1f).testTag("nav_missions")) { onNavigate(AppDestination.Missions) }
                        LobbyNavTile(Icons.Rounded.Celebration, "EVENTOS", VoidPurple, Modifier.weight(1f).testTag("nav_events")) { onNavigate(AppDestination.Events) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LobbyNavTile(Icons.Rounded.Mail, if (unreadMailCount > 0) "CORREO ($unreadMailCount)" else "CORREO", CyberCyan, Modifier.weight(1f).testTag("nav_mail")) { onNavigate(AppDestination.Mail) }
                        LobbyNavTile(Icons.Rounded.Groups, "SALAS PVP", TacticalAmber, Modifier.weight(1f).testTag("nav_pvp")) { showPvpDialog = true }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LobbyNavTile(Icons.Rounded.Leaderboard, "RANKING", TacticalAmber, Modifier.weight(1f).testTag("nav_ranking")) { onNavigate(AppDestination.Ranking) }
                        LobbyNavTile(Icons.Rounded.AutoAwesome, "COACH IA", CyberCyan, Modifier.weight(1f).testTag("nav_ai_coach")) { onNavigate(AppDestination.AiCoach) }
                    }
                }

                // Center dedicated column for 3D character showcase (zero z-order overlap!)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianBg,
                        border = BorderStroke(
                            1.5.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color(skin.secondaryHex).copy(alpha = 0.85f),
                                    Color(skin.accentHex).copy(alpha = 0.45f)
                                )
                            )
                        ),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        CharacterShowcaseView(
                            skin = skin,
                            weapon = weapon,
                            accessory = accessory,
                            animState = CharacterAnimState.IDLE,
                            activeEmote = activeEmote?.style,
                            autoRotate = true,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    }
                    // Nameplate + quick Emote trigger cleanly below the GL surface
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Surface(
                            onClick = { onNavigate(AppDestination.Characters) },
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBg.copy(alpha = 0.86f),
                            border = BorderStroke(1.2.dp, Color(skin.rarity.colorHex).copy(alpha = 0.85f)),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SkinEmblem(skin = skin, size = 32.dp)
                                Column {
                                    Text(
                                        if (activeEmote != null) activeEmote.name.uppercase() else "${skin.name.uppercase()} • NV.${profile.skinLevelOf(skin.id)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (activeEmote != null) Color(activeEmote.accentHex) else IceText,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    RarityChip(activeEmote?.rarity ?: skin.rarity)
                                }
                            }
                        }
                        Surface(
                            onClick = { showEmoteWheel = true },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(equippedEmote.accentHex).copy(alpha = 0.22f),
                            border = BorderStroke(1.4.dp, Color(equippedEmote.accentHex)),
                            modifier = Modifier.height(48.dp).testTag("lobby_emote_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = emoteIcon(equippedEmote.style),
                                    contentDescription = "Abrir rueda de emotes",
                                    tint = Color(equippedEmote.accentHex),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("RUEDA", style = MaterialTheme.typography.labelSmall, color = IceText, fontWeight = FontWeight.Black, maxLines = 1)
                            }
                        }
                    }
                }

                // Right deployment control card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ArenaSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.2.dp, Brush.verticalGradient(listOf(VoidPurple, CyberCyan))),
                    modifier = Modifier.width(228.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                Text("ARENA 3D", style = MaterialTheme.typography.labelLarge, color = CyberCyan, fontWeight = FontWeight.Black)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.Public, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(14.dp))
                                Text("R$selectedMaxRounds", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontWeight = FontWeight.Bold)
                            }
                        }
                        // Arena selector pills
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            ArenaTheme.entries.forEach { t ->
                                val selected = t == selectedTheme
                                Surface(
                                    onClick = { onSelectTheme(t) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) Color(t.accentHex).copy(alpha = 0.25f) else ArenaSurfaceElevated,
                                    border = BorderStroke(1.dp, if (selected) Color(t.accentHex) else ArenaOutline),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
                                        Text(t.displayName.split(" ").first(), style = MaterialTheme.typography.labelSmall, color = if (selected) Color(t.accentHex) else MutedIce, maxLines = 1, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        // Bot difficulty row
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            BotDifficulty.entries.forEach { diff ->
                                val active = profile.parsedBotDifficulty() == diff
                                Surface(
                                    onClick = { onSelectBotDifficulty(diff) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) VoidPurple.copy(alpha = 0.35f) else ArenaSurfaceElevated,
                                    border = BorderStroke(1.dp, if (active) VoidPurple else ArenaOutline),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(diff.label, style = MaterialTheme.typography.labelSmall, color = if (active) IceText else MutedIce, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        // Prominent golden JUGAR + electric-blue ALEATORIO matchmaking buttons
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onStartBotDuel,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1.25f).height(54.dp).testTag("play_bot_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(stringResource(R.string.action_play_big), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, maxLines = 1)
                            }
                            Button(
                                onClick = onStartRandomMatch,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1f).height(54.dp).testTag("lobby_random_match_button")
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = "Emparejamiento aleatorio", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("AZAR", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, maxLines = 1)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onSelectMaxRounds(if (selectedMaxRounds == 3) 5 else 3) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(0.85f).height(48.dp)
                            ) {
                                Text(if (selectedMaxRounds == 3) "BO3" else "BO5", color = IceText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showDuoLiteDialog = true },
                                border = BorderStroke(1.2.dp, VoidPurple),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(1.25f).height(48.dp).testTag("lobby_duo_lite_button")
                            ) {
                                Text("DÚO LITE", color = CyberCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showPvpDialog = true },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(0.9f).height(48.dp).testTag("lobby_pvp_button")
                            ) {
                                Text("PVP", color = TacticalAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPvpDialog) {
        AlertDialog(
            onDismissRequest = { showPvpDialog = false },
            containerColor = ArenaSurface,
            title = { Text(stringResource(R.string.pvp_rooms_title), color = CyberCyan, fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isGuestMode) {
                        Text(stringResource(R.string.guest_mode_online_hint), color = MutedIce, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { showPvpDialog = false; onConnectGoogle() }, colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg), modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.guest_sign_in_cta))
                        }
                    } else {
                        Button(
                            onClick = { showPvpDialog = false; onStartRandomMatch() },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pvp_dialog_random_match_button")
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("EMPAREJAMIENTO ALEATORIO", fontWeight = FontWeight.Black)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { codeInput = it.uppercase().take(6) },
                                label = { Text(stringResource(R.string.room_code_label)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = { showPvpDialog = false; onJoinDuelByCode(codeInput) }, enabled = codeInput.length == 6 && !isBusy, modifier = Modifier.height(54.dp)) {
                                Text(stringResource(R.string.action_join))
                            }
                        }
                        when (openDuelsState) {
                            is UiState.Loading -> Text("Cargando salas...", color = MutedIce)
                            is UiState.Error -> Text(openDuelsState.message, color = Color(0xFFFF4D5A))
                            is UiState.Success -> {
                                if (openDuelsState.data.isEmpty()) {
                                    Text(stringResource(R.string.no_open_rooms), color = MutedIce, style = MaterialTheme.typography.bodySmall)
                                } else {
                                    LazyColumn(modifier = Modifier.height(120.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(openDuelsState.data, key = { it.id }) { room ->
                                            Surface(
                                                onClick = { showPvpDialog = false; onJoinDuelById(room.id) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = ArenaSurfaceElevated,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                    Column {
                                                        Text(room.hostName, color = IceText, fontWeight = FontWeight.Bold)
                                                        Text("${room.code} • ${room.parsedTheme().displayName}", color = MutedIce, style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    Text(stringResource(R.string.action_join), color = CyberCyan, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (!isGuestMode) {
                    Button(onClick = { showPvpDialog = false; onCreateOnlineDuel() }, enabled = !isBusy, colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg)) {
                        Text(stringResource(R.string.action_create_room), fontWeight = FontWeight.Black)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showPvpDialog = false }) { Text(stringResource(R.string.action_cancel), color = MutedIce) }
            }
        )
    }

    if (showDuoLiteDialog) {
        AlertDialog(
            onDismissRequest = { showDuoLiteDialog = false },
            containerColor = ArenaSurface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "DÚO LITE • 2 JUGADORES",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyberCyan,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "Partida rápida con código de equipo y bajo consumo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedIce
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isGuestMode) {
                        Text(
                            "Conecta tu cuenta de Google para crear o unirte a una sala Dúo Lite online con otro jugador.",
                            color = MutedIce,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { showDuoLiteDialog = false; onConnectGoogle() },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(stringResource(R.string.guest_sign_in_cta), fontWeight = FontWeight.Black)
                        }
                    } else {
                        Button(
                            onClick = { showDuoLiteDialog = false; onStartDuoLiteRandom() },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("duo_random_match_button")
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("EMPAREJAR AL AZAR (DÚO LITE)", fontWeight = FontWeight.Black)
                        }
                        Text(
                            "UNIRSE CON CÓDIGO DE EQUIPO",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalAmber,
                            fontWeight = FontWeight.Black
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = duoJoinCodeInput,
                                onValueChange = { raw ->
                                    duoJoinCodeInput = raw.uppercase().filter { it.isLetterOrDigit() && it.code < 128 }.take(6)
                                },
                                label = { Text("Código (6 car.)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("duo_code_input")
                            )
                            Button(
                                onClick = {
                                    showDuoLiteDialog = false
                                    onJoinDuoLiteByCode(duoJoinCodeInput)
                                },
                                enabled = duoJoinCodeInput.length == 6 && !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                                modifier = Modifier.height(54.dp).testTag("duo_join_button")
                            ) {
                                Text("UNIRSE", fontWeight = FontWeight.Black)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VoidPurple.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, VoidPurple.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "CREAR EQUIPO PROPIO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoidPurple,
                                    fontWeight = FontWeight.Black
                                )
                                OutlinedTextField(
                                    value = duoCustomCodeInput,
                                    onValueChange = { raw ->
                                        duoCustomCodeInput = raw.uppercase().filter { it.isLetterOrDigit() && it.code < 128 }.take(6)
                                    },
                                    label = { Text("Código opcional (vacío = aleatorio)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("duo_custom_code_input")
                                )
                                Button(
                                    onClick = {
                                        showDuoLiteDialog = false
                                        onCreateDuoLite(duoCustomCodeInput)
                                        duoCustomCodeInput = ""
                                    },
                                    enabled = (duoCustomCodeInput.isEmpty() || duoCustomCodeInput.length == 6) && !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("duo_create_button")
                                ) {
                                    Text("CREAR EQUIPO", fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDuoLiteDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.action_cancel), color = MutedIce, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showEmoteWheel) {
        EmoteWheelDialog(
            profile = profile,
            onTriggerEmote = onTriggerEmote,
            onAssignSlot = onAssignEmoteSlot,
            onDismiss = { showEmoteWheel = false }
        )
    }
}

@Composable
private fun LobbyNavTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = ArenaSurface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier.height(50.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = IceText, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun WaitingRoomScreen(
    code: String,
    theme: ArenaTheme,
    maxRounds: Int,
    isDuoLite: Boolean = false,
    isMatchmaking: Boolean = false,
    onPlayBotFallback: (() -> Unit)? = null,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg), contentAlignment = Alignment.Center) {
        CyberCityBackdrop(scrimAlpha = 0.72f)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ArenaSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.5.dp, if (isDuoLite || isMatchmaking) VoidPurple else Color(theme.accentHex)),
            modifier = Modifier.padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 32.dp, vertical = 22.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isDuoLite || isMatchmaking) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VoidPurple.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, CyberCyan)
                    ) {
                        Text(
                            if (isMatchmaking) "EMPAREJAMIENTO ALEATORIO" else "DÚO LITE • 2 JUGADORES",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                if (isMatchmaking) {
                    CircularProgressIndicator(
                        color = CyberCyan,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp).testTag("matchmaking_spinner")
                    )
                }
                Text(
                    when {
                        isMatchmaking -> "Buscando rival en línea..."
                        isDuoLite -> "Esperando compañero (1/2)..."
                        else -> stringResource(R.string.waiting_for_rival)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(theme.accentHex),
                    fontWeight = FontWeight.Black
                )
                Text(code, style = MaterialTheme.typography.displayMedium, color = TacticalAmber, fontWeight = FontWeight.Black)
                Text(
                    when {
                        isMatchmaking -> "${theme.displayName} • Mejor de $maxRounds • También puedes compartir el código"
                        isDuoLite -> "${theme.displayName} • Mejor de $maxRounds • Sinc. Lite"
                        else -> "${theme.displayName} • Mejor de $maxRounds"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedIce
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(code))
                            copied = true
                        },
                        border = BorderStroke(1.dp, CyberCyan),
                        modifier = Modifier.height(48.dp).testTag("waiting_copy_code_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar código", tint = CyberCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "COPIADO" else "COPIAR", color = CyberCyan, fontWeight = FontWeight.Black)
                    }
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Únete a mi sala Dúo Lite en Cyberclub Duel con el código de equipo: $code"
                                )
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Compartir código de equipo"))
                        },
                        border = BorderStroke(1.dp, TacticalAmber),
                        modifier = Modifier.height(48.dp).testTag("waiting_share_code_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Compartir código", tint = TacticalAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("COMPARTIR", color = TacticalAmber, fontWeight = FontWeight.Black)
                    }
                }
                if (isMatchmaking && onPlayBotFallback != null) {
                    Button(
                        onClick = onPlayBotFallback,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                        modifier = Modifier.height(48.dp).testTag("waiting_play_bot_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JUGAR CONTRA BOT AHORA", fontWeight = FontWeight.Black)
                    }
                }
                OutlinedButton(onClick = onCancel, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.action_cancel_room), color = Color(0xFFFF4D5A), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
