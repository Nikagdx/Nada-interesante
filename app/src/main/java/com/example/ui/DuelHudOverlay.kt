package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlayerBadge
import com.example.game.ArenaConfig
import com.example.game.CombatantState
import com.example.game.DuelPhase
import com.example.game.DuelRenderSnapshot
import com.example.game.EconomyCatalog
import com.example.game.EmoteDefinition
import com.example.game.SkinCatalog
import com.example.ui.theme.ArenaOutline
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.IceText
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ShieldMint
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Renewed landscape-first Spanish tactical HUD with badges, special ability cooldown button,
 * dynamic weapon magazine size, configurable aim sensitivity, and crisp hit-marker feedback.
 */
@Composable
fun DuelHudOverlay(
    snapshot: DuelRenderSnapshot,
    isBotMatch: Boolean,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    aimSensitivity: Float = 0.30f,
    isDuoLite: Boolean = false,
    teamCode: String? = null,
    connectionStatus: ConnectionStatus = ConnectionStatus.CONNECTED,
    hudLayout: HudControlsLayout = HudControlsLayout.default(),
    equippedEmote: EmoteDefinition = EconomyCatalog.emoteById("emote_wave"),
    activeEmote: EmoteDefinition? = null,
    onTriggerEmote: () -> Unit = {},
    onHudLayoutChange: (HudControlsLayout) -> Unit = {},
    onResetHudLayout: () -> Unit = {},
    onMoveInput: (right: Float, forward: Float) -> Unit,
    onAimDelta: (deltaYawDeg: Float) -> Unit,
    onFireHeld: (Boolean) -> Unit,
    onDash: () -> Unit,
    onAbility: () -> Unit = {},
    onReload: () -> Unit,
    onPauseToggle: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onRematch: () -> Unit,
    onExitToLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingHud by remember { mutableStateOf(false) }

    BackHandler {
        when {
            editingHud -> {
                editingHud = false
                if (isBotMatch) onPauseToggle(false)
            }
            snapshot.phase == DuelPhase.FINISHED -> onExitToLobby()
            else -> onPauseToggle(!snapshot.paused)
        }
    }

    val accent = Color(snapshot.theme.accentHex)
    val secondary = Color(snapshot.theme.secondaryHex)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactLandscape = maxWidth > maxHeight && maxHeight < 460.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(snapshot.paused, aimSensitivity) {
                    if (!snapshot.paused) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onAimDelta(dragAmount.x * aimSensitivity)
                        }
                    }
                }
        )

        if (snapshot.damageVignette > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                CriticalRed.copy(alpha = (snapshot.damageVignette * 0.55f).coerceIn(0f, 0.55f))
                            )
                        )
                    )
            )
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CrosshairReticle(
                accent = accent,
                hitMarkerAlpha = snapshot.hitMarkerAlpha,
                hitMarkerCritical = snapshot.hitMarkerCritical,
                reloading = snapshot.local.reloading,
                reloadProgress = snapshot.local.reloadProgress,
                recoilKick = snapshot.local.recoilKick
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = if (isCompactLandscape) 6.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TopTacticalBar(
                snapshot = snapshot,
                accent = accent,
                secondary = secondary,
                compact = isCompactLandscape,
                isBotMatch = isBotMatch,
                isDuoLite = isDuoLite,
                teamCode = teamCode,
                connectionStatus = connectionStatus,
                onEditHudClick = {
                    editingHud = true
                    if (isBotMatch) onPauseToggle(true)
                },
                onPauseClick = { onPauseToggle(true) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                val joyP = hudLayout.get(HudControlId.JOYSTICK)
                val density = LocalDensity.current
                VirtualJoystick(
                    accent = accent,
                    sizeDp = (if (isCompactLandscape) 108.dp else 124.dp) * joyP.scale,
                    onVectorChanged = onMoveInput,
                    modifier = Modifier
                        .offset {
                            with(density) {
                                IntOffset(joyP.offsetXdp.dp.roundToPx(), joyP.offsetYdp.dp.roundToPx())
                            }
                        }
                        .graphicsLayer { alpha = joyP.alpha }
                        .testTag("virtual_joystick")
                )

                ActionCluster(
                    local = snapshot.local,
                    accent = accent,
                    compact = isCompactLandscape,
                    hudLayout = hudLayout,
                    equippedEmote = equippedEmote,
                    onTriggerEmote = onTriggerEmote,
                    onFireHeld = onFireHeld,
                    onDash = onDash,
                    onAbility = onAbility,
                    onReload = onReload
                )
            }
        }

        // Floating animated emote feedback banner during combat
        AnimatedVisibility(
            visible = activeEmote != null && !snapshot.paused && !editingHud,
            enter = fadeIn() + scaleIn(initialScale = 0.78f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 74.dp)
        ) {
            val em = activeEmote ?: return@AnimatedVisibility
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianBg.copy(alpha = 0.88f),
                border = BorderStroke(1.6.dp, Color(em.accentHex)),
                modifier = Modifier.testTag("hud_active_emote_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmoteEmblem(emote = em, size = 30.dp)
                    Column {
                        Text(
                            snapshot.local.name.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedIce
                        )
                        Text(
                            em.name.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(em.accentHex),
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !snapshot.paused && !editingHud && (snapshot.phase == DuelPhase.COUNTDOWN || snapshot.phase == DuelPhase.ROUND_END),
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 1.1f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val headline = if (snapshot.phase == DuelPhase.COUNTDOWN) {
                val secs = ceil(snapshot.countdownSec).toInt().coerceAtLeast(1)
                stringResource(R.string.hud_round_countdown, snapshot.roundNumber, secs)
            } else {
                snapshot.winnerLabel.ifBlank { stringResource(R.string.hud_round_over) }
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianBg.copy(alpha = 0.86f),
                border = BorderStroke(1.5.dp, if (snapshot.phase == DuelPhase.COUNTDOWN) accent else TacticalAmber)
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.displaySmall,
                    color = if (snapshot.phase == DuelPhase.COUNTDOWN) accent else TacticalAmber,
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .testTag("round_banner")
                )
            }
        }

        if (snapshot.paused && !editingHud && snapshot.phase != DuelPhase.FINISHED) {
            PauseOverlayDialog(
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                onResume = { onPauseToggle(false) },
                onEditHud = { editingHud = true },
                onToggleSound = onToggleSound,
                onToggleHaptics = onToggleHaptics,
                onExitToLobby = onExitToLobby
            )
        }

        if (editingHud && snapshot.phase != DuelPhase.FINISHED) {
            HudControlsEditorOverlay(
                layout = hudLayout,
                accent = accent,
                compact = isCompactLandscape,
                onLayoutChange = onHudLayoutChange,
                onReset = onResetHudLayout,
                onClose = {
                    editingHud = false
                    if (isBotMatch) onPauseToggle(false)
                }
            )
        }

        if (snapshot.phase == DuelPhase.FINISHED) {
            MatchSummaryOverlay(
                snapshot = snapshot,
                isBotMatch = isBotMatch,
                onRematch = onRematch,
                onExitToLobby = onExitToLobby
            )
        }
    }
}

@Composable
private fun TopTacticalBar(
    snapshot: DuelRenderSnapshot,
    accent: Color,
    secondary: Color,
    compact: Boolean,
    isBotMatch: Boolean = true,
    isDuoLite: Boolean = false,
    teamCode: String? = null,
    connectionStatus: ConnectionStatus = ConnectionStatus.CONNECTED,
    onEditHudClick: () -> Unit = {},
    onPauseClick: () -> Unit
) {
    val timerInt = ceil(snapshot.timerSec).toInt().coerceAtLeast(0)
    val timerText = String.format(Locale.US, "%d:%02d", timerInt / 60, timerInt % 60)
    val timerColor = when {
        snapshot.phase != DuelPhase.ACTIVE -> IceText
        timerInt <= 5 -> CriticalRed
        timerInt <= 15 -> TacticalAmber
        else -> IceText
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FighterVitalsCard(
            actor = snapshot.local,
            barColor = accent,
            alignEnd = false,
            compact = compact,
            modifier = Modifier.weight(1f).testTag("local_vitals_card")
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianBg.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.65f)),
            modifier = Modifier.testTag("round_timer_pill")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${snapshot.localScore}", style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Black)
                    Text("R${snapshot.roundNumber}/${snapshot.maxRounds}", style = MaterialTheme.typography.labelMedium, color = MutedIce)
                    Text("${snapshot.opponentScore}", style = MaterialTheme.typography.titleLarge, color = secondary, fontWeight = FontWeight.Black)
                }
                Text(timerText, style = MaterialTheme.typography.labelLarge, color = timerColor, modifier = Modifier.testTag("hud_timer_text"))
                if (isDuoLite && !teamCode.isNullOrBlank()) {
                    Text(
                        "DÚO • $teamCode",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.testTag("hud_duo_code_pill")
                    )
                }
                if (!isBotMatch) {
                    val statusColor = Color(connectionStatus.colorHex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.testTag("hud_connection_status")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(statusColor, CircleShape)
                        )
                        Text(
                            connectionStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        FighterVitalsCard(
            actor = snapshot.opponent,
            barColor = secondary,
            alignEnd = true,
            compact = compact,
            modifier = Modifier.weight(1f).testTag("opponent_vitals_card")
        )

        Surface(shape = CircleShape, color = ObsidianBg.copy(alpha = 0.82f), border = BorderStroke(1.dp, ArenaOutline)) {
            IconButton(onClick = onEditHudClick, modifier = Modifier.testTag("hud_settings_button")) {
                Icon(Icons.Rounded.Settings, contentDescription = "Editor de controles", tint = TacticalAmber, modifier = Modifier.size(22.dp))
            }
        }

        Surface(shape = CircleShape, color = ObsidianBg.copy(alpha = 0.82f), border = BorderStroke(1.dp, ArenaOutline)) {
            IconButton(onClick = onPauseClick, modifier = Modifier.testTag("hud_pause_button")) {
                Icon(Icons.Rounded.Pause, contentDescription = stringResource(R.string.cd_pause_match), tint = IceText, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun FighterVitalsCard(
    actor: CombatantState,
    barColor: Color,
    alignEnd: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val skin = remember(actor.equippedSkinId) { SkinCatalog.byId(actor.equippedSkinId) }
    val parsedBadges = remember(actor.badges) { actor.badges.mapNotNull { PlayerBadge.fromRaw(it) } }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg.copy(alpha = 0.80f),
        border = BorderStroke(1.dp, barColor.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 6.dp),
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = if (skin.isMythic) "${actor.name} • ${skin.name} ★MÍTICA" else "${actor.name} • ${skin.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (skin.isMythic) Color(skin.rarity.colorHex) else IceText,
                    fontWeight = if (skin.isMythic) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text("${actor.hp}", style = MaterialTheme.typography.labelLarge, color = if (actor.hp <= 25) CriticalRed else barColor, fontWeight = FontWeight.Black)
            }
            if (parsedBadges.isNotEmpty()) {
                BadgeRow(badges = parsedBadges)
            }
            Box(modifier = Modifier.fillMaxWidth().height(if (compact) 6.dp else 8.dp).background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(4.dp))) {
                val hpFrac = (actor.hp.toFloat() / actor.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hpFrac)
                        .height(if (compact) 6.dp else 8.dp)
                        .align(if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart)
                        .background(if (actor.hp <= 25) CriticalRed else barColor, RoundedCornerShape(4.dp))
                )
            }
            Box(modifier = Modifier.fillMaxWidth(0.75f).height(3.dp).background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(2.dp))) {
                val shFrac = (actor.shield.toFloat() / actor.maxShield.coerceAtLeast(1)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(shFrac)
                        .height(3.dp)
                        .align(if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart)
                        .background(ShieldMint, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun CrosshairReticle(
    accent: Color,
    hitMarkerAlpha: Float,
    hitMarkerCritical: Boolean,
    reloading: Boolean,
    reloadProgress: Float,
    recoilKick: Float
) {
    Canvas(modifier = Modifier.size(64.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val spread = 10f + recoilKick * 12f
        if (reloading) {
            drawArc(
                color = TacticalAmber,
                startAngle = -90f,
                sweepAngle = 360f * reloadProgress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(c.x - 22f, c.y - 22f),
                size = Size(44f, 44f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        } else {
            drawLine(accent.copy(alpha = 0.85f), Offset(c.x - spread - 10f, c.y), Offset(c.x - spread, c.y), 2.8f, StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.85f), Offset(c.x + spread, c.y), Offset(c.x + spread + 10f, c.y), 2.8f, StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.85f), Offset(c.x, c.y - spread - 10f), Offset(c.x, c.y - spread), 2.8f, StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.85f), Offset(c.x, c.y + spread), Offset(c.x, c.y + spread + 10f), 2.8f, StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.9f), radius = 2.6f, center = c)
        }
        if (hitMarkerAlpha > 0.03f) {
            val hmColor = (if (hitMarkerCritical) CriticalRed else TacticalAmber).copy(alpha = hitMarkerAlpha)
            val d1 = 7f
            val d2 = 18f + (1f - hitMarkerAlpha) * 8f
            drawLine(hmColor, Offset(c.x - d2, c.y - d2), Offset(c.x - d1, c.y - d1), 3.6f, StrokeCap.Round)
            drawLine(hmColor, Offset(c.x + d1, c.y - d1), Offset(c.x + d2, c.y - d2), 3.6f, StrokeCap.Round)
            drawLine(hmColor, Offset(c.x - d2, c.y + d2), Offset(c.x - d1, c.y + d1), 3.6f, StrokeCap.Round)
            drawLine(hmColor, Offset(c.x + d1, c.y + d1), Offset(c.x + d2, c.y + d2), 3.6f, StrokeCap.Round)
        }
    }
}

@Composable
private fun VirtualJoystick(
    accent: Color,
    sizeDp: androidx.compose.ui.unit.Dp,
    onVectorChanged: (right: Float, forward: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .size(sizeDp)
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.36f
                detectDragGestures(
                    onDragStart = { offset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = offset - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius && dist > 0f) delta * (maxRadius / dist) else delta
                        knobOffset = clamped
                        onVectorChanged(clamped.x / maxRadius, -clamped.y / maxRadius)
                    },
                    onDragEnd = { knobOffset = Offset.Zero; onVectorChanged(0f, 0f) },
                    onDragCancel = { knobOffset = Offset.Zero; onVectorChanged(0f, 0f) },
                    onDrag = { change, _ ->
                        change.consume()
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = change.position - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius && dist > 0f) delta * (maxRadius / dist) else delta
                        knobOffset = clamped
                        onVectorChanged(clamped.x / maxRadius, -clamped.y / maxRadius)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(ObsidianBg.copy(alpha = 0.56f), size.minDimension * 0.46f, center)
            drawCircle(accent.copy(alpha = 0.45f), size.minDimension * 0.46f, center, style = Stroke(2.5f))
            drawCircle(VoidPurple.copy(alpha = 0.85f), size.minDimension * 0.19f, center + knobOffset)
        }
    }
}

@Composable
private fun ActionCluster(
    local: CombatantState,
    accent: Color,
    compact: Boolean,
    hudLayout: HudControlsLayout,
    equippedEmote: EmoteDefinition,
    onTriggerEmote: () -> Unit,
    onFireHeld: (Boolean) -> Unit,
    onDash: () -> Unit,
    onAbility: () -> Unit,
    onReload: () -> Unit
) {
    val skin = remember(local.equippedSkinId) { SkinCatalog.byId(local.equippedSkinId) }
    val abilityColor = Color(skin.ability.colorHex)
    val abilityReady = local.abilityCooldown <= 0f
    val dashReady = local.dashCooldown <= 0f
    val fireSize = if (compact) 74.dp else 84.dp
    val density = LocalDensity.current

    val abilityP = hudLayout.get(HudControlId.ABILITY)
    val reloadP = hudLayout.get(HudControlId.RELOAD)
    val dashP = hudLayout.get(HudControlId.DASH)
    val fireP = hudLayout.get(HudControlId.FIRE)

    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                onClick = onTriggerEmote,
                shape = CircleShape,
                color = Color(equippedEmote.accentHex).copy(alpha = 0.24f),
                border = BorderStroke(1.3.dp, Color(equippedEmote.accentHex)),
                modifier = Modifier.size(48.dp).testTag("hud_emote_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = emoteIcon(equippedEmote.style),
                        contentDescription = "Usar emote ${equippedEmote.name}",
                        tint = Color(equippedEmote.accentHex),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, if (local.reloading) TacticalAmber else ArenaOutline),
                modifier = Modifier.testTag("hud_ammo_pill")
            ) {
                Text(
                    text = if (local.reloading) stringResource(R.string.hud_reloading) else "${local.ammo}/${local.maxAmmo}",
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        local.reloading -> TacticalAmber
                        local.ammo <= 3 -> CriticalRed
                        else -> IceText
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Special Character Ability button
            Surface(
                onClick = onAbility,
                shape = CircleShape,
                color = if (abilityReady) abilityColor.copy(alpha = 0.28f) else ObsidianBg.copy(alpha = 0.72f),
                border = BorderStroke(1.8.dp, if (abilityReady) abilityColor else ArenaOutline),
                modifier = Modifier
                    .offset { with(density) { IntOffset(abilityP.offsetXdp.dp.roundToPx(), abilityP.offsetYdp.dp.roundToPx()) } }
                    .size((56.dp * abilityP.scale).coerceAtLeast(48.dp))
                    .graphicsLayer { alpha = abilityP.alpha }
                    .testTag("hud_ability_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (!abilityReady) {
                        val effectiveCd = com.example.game.MythicPerks.effectiveCooldownSec(skin, 1).coerceAtLeast(0.5f)
                        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                            val frac = (1f - local.abilityCooldown / effectiveCd).coerceIn(0f, 1f)
                            drawArc(abilityColor.copy(alpha = 0.75f), -90f, 360f * frac, false, style = Stroke(4f, cap = StrokeCap.Round))
                        }
                    }
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = stringResource(R.string.cd_ability), tint = if (abilityReady) abilityColor else MutedIce)
                }
            }

            // Reload button
            Surface(
                onClick = onReload,
                shape = CircleShape,
                color = ObsidianBg.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, if (local.ammo < local.maxAmmo) TacticalAmber else ArenaOutline),
                modifier = Modifier
                    .offset { with(density) { IntOffset(reloadP.offsetXdp.dp.roundToPx(), reloadP.offsetYdp.dp.roundToPx()) } }
                    .size((50.dp * reloadP.scale).coerceAtLeast(48.dp))
                    .graphicsLayer { alpha = reloadP.alpha }
                    .testTag("hud_reload_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_reload), tint = if (local.reloading) TacticalAmber else IceText)
                }
            }

            // Dash button
            Surface(
                onClick = onDash,
                shape = CircleShape,
                color = if (dashReady) ShieldMint.copy(alpha = 0.25f) else ObsidianBg.copy(alpha = 0.72f),
                border = BorderStroke(1.5.dp, if (dashReady) ShieldMint else ArenaOutline),
                modifier = Modifier
                    .offset { with(density) { IntOffset(dashP.offsetXdp.dp.roundToPx(), dashP.offsetYdp.dp.roundToPx()) } }
                    .size((54.dp * dashP.scale).coerceAtLeast(48.dp))
                    .graphicsLayer { alpha = dashP.alpha }
                    .testTag("hud_dash_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (!dashReady) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                            val frac = (1f - local.dashCooldown / ArenaConfig.DASH_COOLDOWN_SEC).coerceIn(0f, 1f)
                            drawArc(ShieldMint.copy(alpha = 0.65f), -90f, 360f * frac, false, style = Stroke(4f, cap = StrokeCap.Round))
                        }
                    }
                    Icon(Icons.Rounded.Bolt, contentDescription = stringResource(R.string.cd_dash), tint = if (dashReady) ShieldMint else MutedIce)
                }
            }

            // Primary Hold-to-Fire Trigger
            Surface(
                shape = CircleShape,
                color = CyberMagenta.copy(alpha = 0.88f),
                border = BorderStroke(2.2.dp, accent),
                modifier = Modifier
                    .offset { with(density) { IntOffset(fireP.offsetXdp.dp.roundToPx(), fireP.offsetYdp.dp.roundToPx()) } }
                    .size((fireSize * fireP.scale).coerceAtLeast(48.dp))
                    .graphicsLayer { alpha = fireP.alpha }
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            onFireHeld(true)
                            tryAwaitRelease()
                            onFireHeld(false)
                        })
                    }
                    .testTag("hud_fire_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.GpsFixed, contentDescription = stringResource(R.string.cd_fire), tint = IceText, modifier = Modifier.size((34f * fireP.scale).dp.coerceIn(22.dp, 46.dp)))
                }
            }
        }
    }
}

@Composable
private fun PauseOverlayDialog(
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onResume: () -> Unit,
    onEditHud: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onExitToLobby: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg.copy(alpha = 0.74f)), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(22.dp), color = ArenaSurface, border = BorderStroke(1.2.dp, CyberCyan.copy(alpha = 0.75f)), modifier = Modifier.widthIn(max = 360.dp).padding(20.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.pause_title), style = MaterialTheme.typography.headlineMedium, color = CyberCyan)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onToggleSound, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (soundEnabled) stringResource(R.string.audio_on) else stringResource(R.string.audio_off))
                    }
                    OutlinedButton(onClick = onToggleHaptics, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(if (hapticsEnabled) stringResource(R.string.haptics_on) else stringResource(R.string.haptics_off))
                    }
                }
                OutlinedButton(
                    onClick = onEditHud,
                    border = BorderStroke(1.dp, TacticalAmber),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_edit_hud_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("EDITAR CONTROLES (HUD)", color = TacticalAmber, fontWeight = FontWeight.Black)
                }
                Button(onClick = onResume, colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_match_button")) {
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(onClick = onExitToLobby, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("exit_lobby_button")) {
                    Text(stringResource(R.string.action_exit_lobby), color = CriticalRed)
                }
            }
        }
    }
}

@Composable
private fun MatchSummaryOverlay(
    snapshot: DuelRenderSnapshot,
    isBotMatch: Boolean,
    onRematch: () -> Unit,
    onExitToLobby: () -> Unit
) {
    val won = snapshot.localScore > snapshot.opponentScore
    val isDraw = snapshot.localScore == snapshot.opponentScore
    val localSkin = remember(snapshot.local.equippedSkinId) { SkinCatalog.byId(snapshot.local.equippedSkinId) }
    val rewardSummary = remember(won, isDraw, localSkin.isMythic) {
        when {
            won && localSkin.isMythic -> "+182🪙 • +10💎 • +138 XP Pase (Bono Mítica)"
            won -> "+140🪙 • +8💎 • +110 XP Pase"
            isDraw && localSkin.isMythic -> "+91🪙 • +3💎 • +69 XP Pase (Bono Mítica)"
            isDraw -> "+70🪙 • +2💎 • +55 XP Pase"
            localSkin.isMythic -> "+59🪙 • +2💎 • +69 XP Pase (Bono Mítica)"
            else -> "+45🪙 • +1💎 • +55 XP Pase"
        }
    }
    val accent = if (won) TacticalAmber else if (isDraw) CyberCyan else CyberMagenta
    val accuracy = if (snapshot.local.shotsFired <= 0) 0 else ((snapshot.local.shotsHit.toFloat() / snapshot.local.shotsFired) * 100f).toInt().coerceIn(0, 100)

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg.copy(alpha = 0.80f)), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(24.dp), color = ArenaSurface, border = BorderStroke(1.5.dp, accent), modifier = Modifier.widthIn(max = 420.dp).padding(20.dp)) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(snapshot.winnerLabel.ifBlank { stringResource(R.string.match_over) }, style = MaterialTheme.typography.displaySmall, color = accent, fontWeight = FontWeight.Black)
                Text("${snapshot.localScore} — ${snapshot.opponentScore}", style = MaterialTheme.typography.headlineMedium, color = IceText)
                Text(rewardSummary, style = MaterialTheme.typography.labelMedium, color = ShieldMint, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatColumn(stringResource(R.string.stat_accuracy), "$accuracy%")
                    StatColumn(stringResource(R.string.stat_hits), "${snapshot.local.shotsHit}/${snapshot.local.shotsFired}")
                    StatColumn(stringResource(R.string.stat_damage), "${snapshot.local.damageDealt}")
                }
                if (isBotMatch) {
                    Button(onClick = onRematch, colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg), modifier = Modifier.fillMaxWidth().height(50.dp).testTag("rematch_button")) {
                        Text(stringResource(R.string.action_rematch), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    }
                }
                OutlinedButton(onClick = onExitToLobby, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("summary_lobby_button")) {
                    Text(stringResource(R.string.action_return_lobby), color = IceText)
                }
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = IceText)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MutedIce)
    }
}
