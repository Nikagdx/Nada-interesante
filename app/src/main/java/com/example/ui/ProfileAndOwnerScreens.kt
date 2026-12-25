package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CodeAudience
import com.example.data.OwnerAllowlistDoc
import com.example.data.OwnerPolicy
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
import com.example.data.RedeemCodeDoc
import com.example.game.BotDifficulty
import com.example.game.RankCatalog
import com.example.game.SkinCatalog
import kotlinx.coroutines.launch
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
 * Profile & Combat Settings screen featuring editable username, zero-permission Android Photo Picker
 * avatar upload, Creator/Verified/Owner badges, Creator exclusive reward, XP/stats,
 * aim assist slider, sensitivity slider, and configurable bot difficulty.
 */
@Composable
fun ProfileScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    isOwnerSession: Boolean,
    isGuestMode: Boolean = false,
    isLinkingGoogle: Boolean = false,
    statusMessage: String?,
    onUpdateName: (String) -> Unit,
    onUpdateAvatarUri: (String) -> Unit,
    onUpdateAimAssist: (Float) -> Unit,
    onUpdateAimSensitivity: (Float) -> Unit,
    onUpdateBotDifficulty: (BotDifficulty) -> Unit,
    onClaimCreatorReward: () -> Unit,
    onOpenOwnerPanel: () -> Unit,
    onOpenRanking: () -> Unit = {},
    onConnectGoogle: () -> Unit = {},
    onAvatarError: (String) -> Unit = {},
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var savingAvatar by remember { mutableStateOf(false) }

    val rankProgress = remember(profile.monthlyRankPoints) { RankCatalog.progressFor(profile.monthlyRankPoints) }
    val monthLabel = remember(profile.rankMonth) {
        RankCatalog.formatMonthSpanish(profile.rankMonth.ifBlank { RankCatalog.currentMonthKey() })
    }

    val saveNameAction = {
        val cleaned = nameInput.trim()
        when {
            cleaned.length < 2 -> nameError = "El nombre debe tener al menos 2 caracteres."
            cleaned.length > 24 -> nameError = "Máximo 24 caracteres."
            else -> {
                nameError = null
                focusManager.clearFocus()
                onUpdateName(cleaned)
            }
        }
    }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            savingAvatar = true
            scope.launch {
                try {
                    val res = AvatarStorage.saveFromGalleryUri(context, profile.userId, uri)
                    res.onSuccess { localFileUri ->
                        onUpdateAvatarUri(localFileUri)
                    }.onFailure { err ->
                        onAvatarError(err.message ?: "No se pudo guardar la foto de la galería.")
                    }
                } finally {
                    savingAvatar = false
                }
            }
        }
    }

    // Zero-permission Android Photo Picker + GetContent fallback for devices without Photo Picker support
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        handlePickedUri(uri)
    }
    val contentPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        handlePickedUri(uri)
    }

    CyberScreenShell(
        title = "PERFIL Y AJUSTES",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.Person,
        titleAccent = CyberCyan,
        trailingAction = {
            if (isOwnerSession) {
                Button(
                    onClick = onOpenOwnerPanel,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                    modifier = Modifier.height(48.dp).testTag("profile_owner_button")
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("PANEL OWNER", fontWeight = FontWeight.Black)
                }
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Left: Identity, Avatar Picker, Badges & Stats
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ArenaSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, ArenaOutline),
                modifier = Modifier.weight(1f).fillMaxSize()
            ) {
                Column(modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AvatarCircle(profile.avatarUri, modifier = Modifier.size(66.dp), borderColor = if (isOwnerSession) TacticalAmber else CyberCyan)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                            Text("Nivel ${profile.level} • ${profile.displayName}", style = MaterialTheme.typography.titleSmall, color = TacticalAmber, fontWeight = FontWeight.Black)
                            BadgeRow(badges)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }.onFailure {
                                            runCatching { contentPicker.launch("image/*") }
                                                .onFailure { onAvatarError("No se pudo abrir el selector de galería.") }
                                        }
                                    },
                                    enabled = !savingAvatar,
                                    modifier = Modifier.height(48.dp).testTag("profile_pick_avatar_button")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text(if (savingAvatar) "GUARDANDO..." else "GALERÍA", color = CyberCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching { contentPicker.launch("image/*") }
                                            .onFailure { onAvatarError("No se encontró un selector de imágenes.") }
                                    },
                                    enabled = !savingAvatar,
                                    modifier = Modifier.height(48.dp).testTag("profile_pick_file_button")
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Elegir archivo de imagen", tint = TacticalAmber, modifier = Modifier.size(16.dp))
                                }
                                if (profile.avatarUri.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onUpdateAvatarUri("") },
                                        modifier = Modifier.height(48.dp).testTag("profile_clear_avatar_button")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Quitar foto", tint = MutedIce, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (profile.xp.toFloat() / profile.xpToNextLevel.toFloat()).coerceIn(0f, 1f) },
                        color = CyberCyan,
                        trackColor = ArenaSurfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                    if (isGuestMode) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CyberCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.3.dp, CyberCyan),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "CUENTA EN MODO INVITADO",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TacticalAmber,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    "Vincula tu cuenta Google para guardar tus monedas, diamantes, skins y jugar PvP online sin perder tu progreso.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IceText
                                )
                                Button(
                                    onClick = onConnectGoogle,
                                    enabled = !isLinkingGoogle,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyberCyan,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_link_google_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text(
                                        if (isLinkingGoogle) "VINCULANDO CON GOOGLE..." else "VINCULAR CUENTA CON GOOGLE",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                    // Competitive Rank Summary Card
                    Surface(
                        onClick = onOpenRanking,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(rankProgress.current.colorHex).copy(alpha = 0.14f),
                        border = BorderStroke(1.2.dp, Color(rankProgress.current.colorHex).copy(alpha = 0.78f)),
                        modifier = Modifier.fillMaxWidth().testTag("profile_rank_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RankBadgeEmblem(rank = rankProgress.current, size = 38.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${rankProgress.current.name.uppercase()} • ${rankProgress.points} RP",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(rankProgress.current.colorHex),
                                    fontWeight = FontWeight.Black
                                )
                                LinearProgressIndicator(
                                    progress = { rankProgress.progressToNext },
                                    color = Color(rankProgress.current.colorHex),
                                    trackColor = ObsidianBg,
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                                Text(monthLabel, style = MaterialTheme.typography.labelSmall, color = MutedIce)
                            }
                            Icon(Icons.Rounded.Leaderboard, contentDescription = "Ver ranking", tint = TacticalAmber, modifier = Modifier.size(20.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it.take(24)
                                nameError = null
                            },
                            label = { Text("Nombre de usuario") },
                            isError = nameError != null,
                            supportingText = nameError?.let { err -> { Text(err, color = CriticalRed) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { saveNameAction() }),
                            modifier = Modifier.weight(1f).testTag("profile_name_input")
                        )
                        Button(
                            onClick = saveNameAction,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                            modifier = Modifier.height(54.dp).testTag("profile_save_name_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("GUARDAR", fontWeight = FontWeight.Black)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MiniStat("Victorias", "${profile.wins}", Icons.Rounded.EmojiEvents, TacticalAmber)
                        MiniStat("Partidas", "${profile.matchesPlayed}", Icons.Rounded.SportsEsports, CyberCyan)
                        MiniStat("Bajas", "${profile.eliminations}", Icons.Rounded.LocalFireDepartment, CriticalRed)
                        MiniStat("Precisión", "${profile.accuracyPct}%", Icons.Rounded.GpsFixed, ShieldMint)
                    }
                    if (PlayerBadge.CREADOR in badges || isOwnerSession) {
                        Button(
                            onClick = onClaimCreatorReward,
                            enabled = !profile.creatorRewardClaimed,
                            colors = ButtonDefaults.buttonColors(containerColor = VoidPurple, contentColor = IceText),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(if (profile.creatorRewardClaimed) "RECOMPENSA CREADOR RECLAMADA" else "RECLAMAR BONO DE CREADOR", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            // Right: Gameplay controls (Aim Assist, Sensitivity, Bot Difficulty)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ArenaSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, ArenaOutline),
                modifier = Modifier.weight(1f).fillMaxSize()
            ) {
                Column(modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeaderBadge(Icons.Rounded.Settings, CyberCyan, size = 28.dp)
                        Text("CONFIGURACIÓN DE COMBATE", style = MaterialTheme.typography.labelLarge, color = CyberCyan, fontWeight = FontWeight.Black)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                        Text("Asistencia de apuntado: ${(profile.aimAssistStrength * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = IceText)
                    }
                    Slider(value = profile.aimAssistStrength.toFloat(), onValueChange = onUpdateAimAssist, valueRange = 0f..1f)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Text("Sensibilidad de cámara: ${(profile.aimSensitivity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = IceText)
                    }
                    Slider(value = profile.aimSensitivity.toFloat(), onValueChange = onUpdateAimSensitivity, valueRange = 0.12f..0.75f)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = VoidPurple, modifier = Modifier.size(16.dp))
                        Text("Dificultad del Bot", style = MaterialTheme.typography.labelMedium, color = IceText)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        BotDifficulty.entries.forEach { d ->
                            val selected = profile.parsedBotDifficulty() == d
                            Surface(
                                onClick = { onUpdateBotDifficulty(d) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) VoidPurple else ArenaSurfaceElevated,
                                border = BorderStroke(1.dp, if (selected) CyberCyan else ArenaOutline),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(d.label, color = IceText, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, start = 14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeaderBadge(icon = icon, accent = accent, size = 26.dp)
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Black)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedIce)
    }
}

/**
 * Exclusive Owner Control Panel (verified fxrnxntelles@gmail.com only).
 * Supports gifting coins/diamonds, sending skins via mail, creating redeem codes,
 * managing events, overriding shop prices, boosting pass levels, assigning badges,
 * and moderating user accounts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerPanelScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    users: List<PlayerProfile>,
    allowlistedOwners: List<OwnerAllowlistDoc>,
    redeemCodes: List<RedeemCodeDoc> = emptyList(),
    isProtectedOwnerSession: Boolean,
    statusMessage: String?,
    onRefreshUsers: () -> Unit,
    onGiftCurrency: (targetUid: String, coins: Long, diamonds: Long) -> Unit,
    onSendGiftMail: (targetUid: String, title: String, coins: Long, diamonds: Long, skinId: String) -> Unit,
    onCreateCode: (code: String, coins: Long, diamonds: Long, skinId: String, maxUses: Long, audience: String) -> Unit,
    onRedeemCode: (String) -> Unit = {},
    onPublishEvent: (title: String, desc: String, coins: Int, diamonds: Int, skinId: String) -> Unit,
    onOverridePrice: (itemId: String, coins: Int, diamonds: Int) -> Unit,
    onBoostPass: (targetUid: String, tier: Int) -> Unit,
    onToggleBadge: (targetUid: String, badge: PlayerBadge) -> Unit,
    onGrantOwnerByUid: (targetUid: String) -> Unit,
    onAddOwnerEmail: (email: String) -> Unit,
    onRemoveOwnerEmail: (email: String) -> Unit,
    onToggleBan: (targetUid: String) -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)
    val clipboard = LocalClipboardManager.current
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "REGALOS" to Icons.Rounded.CardGiftcard,
        "CÓDIGOS" to Icons.Rounded.ConfirmationNumber,
        "EVENTOS/PRECIOS" to Icons.Rounded.Celebration,
        "USUARIOS" to Icons.Rounded.Group
    )

    var targetUid by remember { mutableStateOf(profile.userId) }
    var coinAmt by remember { mutableStateOf("2500") }
    var diamondAmt by remember { mutableStateOf("250") }
    var skinIdInput by remember { mutableStateOf("king_chaos") }
    var passTierInput by remember { mutableStateOf("10") }
    var ownerEmailInput by remember { mutableStateOf("") }
    var ownerUidInput by remember { mutableStateOf("") }

    var codeText by remember { mutableStateOf("OWNER2026") }
    var maxUsesText by remember { mutableStateOf("100") }
    var codeAudienceInput by remember { mutableStateOf(CodeAudience.OWNER) }
    var codeListFilter by remember { mutableStateOf("ALL") }

    var eventTitle by remember { mutableStateOf("Torneo Relámpago") }
    var eventDesc by remember { mutableStateOf("Reclama tu premio especial del evento.") }
    var priceItemId by remember { mutableStateOf("king_chaos") }
    var priceCoins by remember { mutableStateOf("9000") }
    var priceDiamonds by remember { mutableStateOf("6500") }

    CyberScreenShell(
        title = "PANEL OWNER • ADMINISTRACIÓN",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.Shield,
        titleAccent = TacticalAmber,
        trailingAction = {
            OutlinedButton(onClick = onRefreshUsers, border = BorderStroke(1.dp, TacticalAmber), modifier = Modifier.height(48.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("ACTUALIZAR", color = TacticalAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    Surface(
                        onClick = { tab = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (tab == idx) TacticalAmber else ArenaSurface,
                        border = BorderStroke(1.dp, if (tab == idx) TacticalAmber else ArenaOutline),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(icon, contentDescription = label, tint = if (tab == idx) ObsidianBg else TacticalAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(label, color = if (tab == idx) ObsidianBg else IceText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            when (tab) {
                0 -> Surface(shape = RoundedCornerShape(14.dp), color = ArenaSurface.copy(alpha = 0.92f), modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(targetUid, { targetUid = it }, label = { Text("UID destino") }, singleLine = true, modifier = Modifier.weight(1.4f))
                            OutlinedTextField(coinAmt, { coinAmt = it.filter(Char::isDigit) }, label = { Text("Monedas") }, singleLine = true, modifier = Modifier.weight(0.8f))
                            OutlinedTextField(diamondAmt, { diamondAmt = it.filter(Char::isDigit) }, label = { Text("Diamantes") }, singleLine = true, modifier = Modifier.weight(0.8f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(skinIdInput, { skinIdInput = it.trim() }, label = { Text("ID Skin (ej. senpai_dark)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(passTierInput, { passTierInput = it.filter(Char::isDigit) }, label = { Text("Nivel Pase (1-20)") }, singleLine = true, modifier = Modifier.weight(0.8f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { onGiftCurrency(targetUid, coinAmt.toLongOrNull() ?: 0L, diamondAmt.toLongOrNull() ?: 0L) }, colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg), modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("REGALAR MONEDAS/💎", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                            }
                            Button(onClick = { onSendGiftMail(targetUid, "Regalo Exclusivo", coinAmt.toLongOrNull() ?: 0L, diamondAmt.toLongOrNull() ?: 0L, skinIdInput) }, colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg), modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("ENVIAR POR CORREO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                            }
                            Button(onClick = { onBoostPass(targetUid, passTierInput.toIntOrNull() ?: 10) }, colors = ButtonDefaults.buttonColors(containerColor = VoidPurple, contentColor = IceText), modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("ADELANTAR PASE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
                1 -> {
                    val filteredCodes = remember(redeemCodes, codeListFilter) {
                        if (codeListFilter == "ALL") redeemCodes
                        else redeemCodes.filter { CodeAudience.normalize(it.audience) == codeListFilter }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "owner_create_code_form") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ArenaSurface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, ArenaOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(codeText, { codeText = it.uppercase() }, label = { Text("Código") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(maxUsesText, { maxUsesText = it.filter(Char::isDigit) }, label = { Text("Usos máx.") }, singleLine = true, modifier = Modifier.weight(0.7f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(coinAmt, { coinAmt = it.filter(Char::isDigit) }, label = { Text("Monedas") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(diamondAmt, { diamondAmt = it.filter(Char::isDigit) }, label = { Text("Diamantes") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(skinIdInput, { skinIdInput = it.trim() }, label = { Text("Skin ID") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Rango:", color = MutedIce, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        CodeAudience.ALL.forEach { aud ->
                                            val sel = codeAudienceInput == aud
                                            val audColor = when (aud) {
                                                CodeAudience.OWNER -> TacticalAmber
                                                CodeAudience.ADMIN -> Color(PlayerBadge.ADMIN.colorHex)
                                                CodeAudience.MOD -> Color(PlayerBadge.MOD.colorHex)
                                                else -> CyberCyan
                                            }
                                            Surface(
                                                onClick = { codeAudienceInput = aud },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (sel) audColor else ArenaSurfaceElevated,
                                                border = BorderStroke(1.dp, if (sel) audColor else ArenaOutline),
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                                    Text(aud, color = if (sel) ObsidianBg else audColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            onCreateCode(
                                                codeText,
                                                coinAmt.toLongOrNull() ?: 0L,
                                                diamondAmt.toLongOrNull() ?: 0L,
                                                skinIdInput,
                                                maxUsesText.toLongOrNull() ?: 100L,
                                                codeAudienceInput
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("owner_create_code_button")
                                    ) {
                                        Text("CREAR CÓDIGO ($codeAudienceInput)", fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }

                        item(key = "owner_code_list_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "LISTAS DE CÓDIGOS POR RANGO (MOD • ADMIN • OWNER • TODOS)",
                                    color = TacticalAmber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    listOf("ALL" to "TODAS", CodeAudience.MOD to "MOD", CodeAudience.ADMIN to "ADMIN", CodeAudience.OWNER to "OWNER", CodeAudience.TODOS to "TODOS")
                                        .forEach { (key, label) ->
                                            val sel = codeListFilter == key
                                            Surface(
                                                onClick = { codeListFilter = key },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (sel) CyberCyan else ArenaSurfaceElevated,
                                                border = BorderStroke(1.dp, if (sel) CyberCyan else ArenaOutline),
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                                    Text(label, color = if (sel) ObsidianBg else IceText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, maxLines = 1)
                                                }
                                            }
                                        }
                                }
                            }
                        }

                        items(filteredCodes, key = { "owner_code_${it.code}" }) { c ->
                            val normAud = CodeAudience.normalize(c.audience)
                            val audColor = when (normAud) {
                                CodeAudience.OWNER -> TacticalAmber
                                CodeAudience.ADMIN -> Color(PlayerBadge.ADMIN.colorHex)
                                CodeAudience.MOD -> Color(PlayerBadge.MOD.colorHex)
                                else -> CyberCyan
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ArenaSurface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, audColor.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = audColor.copy(alpha = 0.2f), border = BorderStroke(1.dp, audColor)) {
                                                Text(normAud, color = audColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                            Text(c.code, color = IceText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(c.description, color = MutedIce, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val bonus = buildString {
                                            if (c.coins > 0) append("${c.coins}🪙 ")
                                            if (c.diamonds > 0) append("${c.diamonds}💎 ")
                                            if (c.skinId.isNotBlank()) append("Skin: ${SkinCatalog.byId(c.skinId).name}")
                                        }
                                        if (bonus.isNotBlank()) {
                                            Text(bonus, color = ShieldMint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = { clipboard.setText(AnnotatedString(c.code)) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar ${c.code}", tint = CyberCyan, modifier = Modifier.size(16.dp))
                                        }
                                        OutlinedButton(
                                            onClick = { onCreateCode(c.code, c.coins, c.diamonds, c.skinId, c.maxUses.coerceAtLeast(100L), normAud) },
                                            border = BorderStroke(1.dp, audColor),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("NUBE", color = audColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                        Button(
                                            onClick = { onRedeemCode(c.code) },
                                            colors = ButtonDefaults.buttonColors(containerColor = audColor, contentColor = ObsidianBg),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("CANJEAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = ArenaSurface.copy(alpha = 0.92f), modifier = Modifier.weight(1f).fillMaxSize()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PUBLICAR EVENTO", color = CyberCyan, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black)
                            OutlinedTextField(eventTitle, { eventTitle = it }, label = { Text("Título") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(eventDesc, { eventDesc = it }, label = { Text("Descripción") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Button(onClick = { onPublishEvent(eventTitle, eventDesc, coinAmt.toIntOrNull() ?: 1000, diamondAmt.toIntOrNull() ?: 100, skinIdInput) }, colors = ButtonDefaults.buttonColors(containerColor = VoidPurple, contentColor = IceText), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("PUBLICAR EVENTO", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = ArenaSurface.copy(alpha = 0.92f), modifier = Modifier.weight(1f).fillMaxSize()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PRECIOS DE TIENDA", color = TacticalAmber, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black)
                            OutlinedTextField(priceItemId, { priceItemId = it.trim() }, label = { Text("ID Artículo (${SkinCatalog.all.first().id}...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(priceCoins, { priceCoins = it.filter(Char::isDigit) }, label = { Text("Monedas") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(priceDiamonds, { priceDiamonds = it.filter(Char::isDigit) }, label = { Text("Diamantes") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Button(onClick = { onOverridePrice(priceItemId, priceCoins.toIntOrNull() ?: 0, priceDiamonds.toIntOrNull() ?: 0) }, colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("GUARDAR PRECIO", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
                else -> {
                    val displayed = if (users.isEmpty()) listOf(profile) else users
                    val combinedEmails = (OwnerPolicy.PROTECTED_OWNER_EMAILS.toList() +
                        allowlistedOwners.filter { it.active }.map { OwnerPolicy.normalizeEmail(it.email) })
                        .filter { it.isNotBlank() }
                        .distinct()
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "owner_grant_controls") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ArenaSurface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(18.dp))
                                        Text(
                                            "OTORGAR OWNER PROTEGIDO (NO SE PUEDE QUITAR)",
                                            color = TacticalAmber,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        combinedEmails.forEach { email ->
                                            val permanent = email in OwnerPolicy.PROTECTED_OWNER_EMAILS
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (permanent) TacticalAmber.copy(alpha = 0.16f) else ArenaSurfaceElevated,
                                                border = BorderStroke(1.dp, if (permanent) TacticalAmber else CyberCyan.copy(alpha = 0.7f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Lock,
                                                        contentDescription = null,
                                                        tint = if (permanent) TacticalAmber else CyberCyan,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        if (permanent) "$email • PROTEGIDO" else email,
                                                        color = IceText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    if (!permanent && isProtectedOwnerSession) {
                                                        OutlinedButton(
                                                            onClick = { onRemoveOwnerEmail(email) },
                                                            border = BorderStroke(1.dp, CriticalRed.copy(alpha = 0.6f)),
                                                            modifier = Modifier.height(48.dp)
                                                        ) {
                                                            Text("QUITAR", color = CriticalRed, style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedTextField(
                                            value = ownerEmailInput,
                                            onValueChange = { ownerEmailInput = it },
                                            label = { Text("Correo Google para dar Owner") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1.4f)
                                        )
                                        Button(
                                            onClick = {
                                                val typed = ownerEmailInput.trim()
                                                if (typed.isNotBlank()) {
                                                    onAddOwnerEmail(typed)
                                                    ownerEmailInput = ""
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("owner_grant_email_button")
                                        ) {
                                            Text("DAR OWNER (CORREO)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedTextField(
                                            value = ownerUidInput,
                                            onValueChange = { ownerUidInput = it },
                                            label = { Text("UID de usuario para dar Owner") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1.4f)
                                        )
                                        Button(
                                            onClick = {
                                                val typed = ownerUidInput.trim()
                                                if (typed.isNotBlank()) {
                                                    onGrantOwnerByUid(typed)
                                                    ownerUidInput = ""
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("owner_grant_uid_button")
                                        ) {
                                            Text("DAR OWNER (UID)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }

                        items(displayed, key = { it.userId }) { u ->
                            val isOwnerAccount = OwnerPolicy.isProtectedOwnerAccount(u.email, u.badges)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ArenaSurface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, when {
                                    u.banned -> CriticalRed
                                    isOwnerAccount -> TacticalAmber
                                    else -> ArenaOutline
                                }),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${u.displayName} • NV.${u.level}", color = IceText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black)
                                        if (u.email.isNotBlank()) {
                                            Text(u.email, color = CyberCyan, style = MaterialTheme.typography.labelSmall)
                                        }
                                        Text("ID: ${u.userId} • ${u.coins}🪙 ${u.diamonds}💎", color = MutedIce, style = MaterialTheme.typography.labelSmall)
                                        BadgeRow(u.badges.mapNotNull { PlayerBadge.fromRaw(it) })
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isOwnerAccount) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = TacticalAmber.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, TacticalAmber)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(14.dp))
                                                    Text("OWNER PROTEGIDO", color = TacticalAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        } else {
                                            Button(
                                                onClick = { onGrantOwnerByUid(u.userId) },
                                                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("grant_owner_${u.userId}")
                                            ) {
                                                Text("DAR OWNER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { onToggleBadge(u.userId, PlayerBadge.MOD) },
                                            border = BorderStroke(1.dp, if (PlayerBadge.MOD.name in u.badges) Color(PlayerBadge.MOD.colorHex) else ArenaOutline),
                                            modifier = Modifier.height(48.dp).testTag("toggle_mod_${u.userId}")
                                        ) {
                                            Text("MOD", color = Color(PlayerBadge.MOD.colorHex), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                        OutlinedButton(
                                            onClick = { onToggleBadge(u.userId, PlayerBadge.ADMIN) },
                                            border = BorderStroke(1.dp, if (PlayerBadge.ADMIN.name in u.badges) Color(PlayerBadge.ADMIN.colorHex) else ArenaOutline),
                                            modifier = Modifier.height(48.dp).testTag("toggle_admin_${u.userId}")
                                        ) {
                                            Text("ADMIN", color = Color(PlayerBadge.ADMIN.colorHex), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                        OutlinedButton(onClick = { onToggleBadge(u.userId, PlayerBadge.CREADOR) }, modifier = Modifier.height(48.dp)) {
                                            Text("CREADOR", color = VoidPurple, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                        OutlinedButton(onClick = { onToggleBadge(u.userId, PlayerBadge.VERIFICADO) }, modifier = Modifier.height(48.dp)) {
                                            Text("VERIF.", color = CyberCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                        if (u.userId != profile.userId && !isOwnerAccount) {
                                            OutlinedButton(onClick = { onToggleBan(u.userId) }, border = BorderStroke(1.dp, if (u.banned) ShieldMint else CriticalRed), modifier = Modifier.height(48.dp)) {
                                                Text(if (u.banned) "UNBAN" else "BAN", color = if (u.banned) ShieldMint else CriticalRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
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
    }
}
