package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArenaOutline
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.IceText
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ShieldMint
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple
import kotlin.math.roundToInt

/**
 * Full-screen interactive touch HUD editor rendered directly over the paused arena.
 * Users can tap any control to select it, drag it freely across the screen, tweak its
 * scale and opacity in real time with sliders, reset to defaults, and auto-save locally.
 */
@Composable
fun HudControlsEditorOverlay(
    layout: HudControlsLayout,
    accent: Color,
    compact: Boolean,
    onLayoutChange: (HudControlsLayout) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    var selectedId by remember { mutableStateOf(HudControlId.JOYSTICK) }
    val selectedPlacement = layout.get(selectedId)
    val latestLayout by rememberUpdatedState(layout)
    val density = LocalDensity.current

    val joyBase = if (compact) 108.dp else 124.dp
    val fireBase = if (compact) 74.dp else 84.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.62f))
            .testTag("hud_editor_overlay")
    ) {
        // Subtle alignment grid so players can line up controls symmetrically
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridColor = CyberCyan.copy(alpha = 0.08f)
            val cols = 12
            val rows = 6
            for (i in 1 until cols) {
                val x = size.width * i / cols
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (j in 1 until rows) {
                val y = size.height * j / rows
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            drawLine(
                TacticalAmber.copy(alpha = 0.18f),
                Offset(size.width / 2f, 0f),
                Offset(size.width / 2f, size.height),
                strokeWidth = 2f
            )
        }

        // Bottom live draggable layer matching exact gameplay anchor positions
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = if (compact) 6.dp else 10.dp)
        ) {
            // Draggable Joystick
            val joyP = layout.get(HudControlId.JOYSTICK)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset {
                        with(density) {
                            IntOffset(joyP.offsetXdp.dp.roundToPx(), joyP.offsetYdp.dp.roundToPx())
                        }
                    }
                    .size(joyBase * joyP.scale)
                    .graphicsLayer { alpha = joyP.alpha }
                    .pointerInput(HudControlId.JOYSTICK) {
                        detectTapGestures { selectedId = HudControlId.JOYSTICK }
                    }
                    .pointerInput(HudControlId.JOYSTICK) {
                        detectDragGestures(
                            onDragStart = { selectedId = HudControlId.JOYSTICK },
                            onDrag = { change, drag ->
                                change.consume()
                                val dxDp = drag.x / density.density
                                val dyDp = drag.y / density.density
                                onLayoutChange(
                                    latestLayout.update(HudControlId.JOYSTICK) {
                                        it.copy(offsetXdp = it.offsetXdp + dxDp, offsetYdp = it.offsetYdp + dyDp)
                                    }
                                )
                            }
                        )
                    }
                    .testTag("editor_control_joystick")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val ringColor = if (selectedId == HudControlId.JOYSTICK) TacticalAmber else accent
                    drawCircle(ObsidianBg.copy(alpha = 0.62f), size.minDimension * 0.46f, center)
                    drawCircle(ringColor, size.minDimension * 0.46f, center, style = Stroke(if (selectedId == HudControlId.JOYSTICK) 4f else 2.5f))
                    drawCircle(VoidPurple.copy(alpha = 0.85f), size.minDimension * 0.19f, center)
                }
                Text(
                    "JOYSTICK",
                    style = MaterialTheme.typography.labelSmall,
                    color = IceText,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Draggable Action Buttons anchored BottomEnd with identical layout spacing
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditableActionButton(
                    id = HudControlId.ABILITY,
                    placement = layout.get(HudControlId.ABILITY),
                    baseSize = 56.dp,
                    icon = Icons.Rounded.AutoAwesome,
                    tint = VoidPurple,
                    selected = selectedId == HudControlId.ABILITY,
                    onSelect = { selectedId = HudControlId.ABILITY },
                    onDragDp = { dx, dy ->
                        onLayoutChange(
                            latestLayout.update(HudControlId.ABILITY) {
                                it.copy(offsetXdp = it.offsetXdp + dx, offsetYdp = it.offsetYdp + dy)
                            }
                        )
                    }
                )
                EditableActionButton(
                    id = HudControlId.RELOAD,
                    placement = layout.get(HudControlId.RELOAD),
                    baseSize = 50.dp,
                    icon = Icons.Rounded.Refresh,
                    tint = TacticalAmber,
                    selected = selectedId == HudControlId.RELOAD,
                    onSelect = { selectedId = HudControlId.RELOAD },
                    onDragDp = { dx, dy ->
                        onLayoutChange(
                            latestLayout.update(HudControlId.RELOAD) {
                                it.copy(offsetXdp = it.offsetXdp + dx, offsetYdp = it.offsetYdp + dy)
                            }
                        )
                    }
                )
                EditableActionButton(
                    id = HudControlId.DASH,
                    placement = layout.get(HudControlId.DASH),
                    baseSize = 54.dp,
                    icon = Icons.Rounded.Bolt,
                    tint = ShieldMint,
                    selected = selectedId == HudControlId.DASH,
                    onSelect = { selectedId = HudControlId.DASH },
                    onDragDp = { dx, dy ->
                        onLayoutChange(
                            latestLayout.update(HudControlId.DASH) {
                                it.copy(offsetXdp = it.offsetXdp + dx, offsetYdp = it.offsetYdp + dy)
                            }
                        )
                    }
                )
                EditableActionButton(
                    id = HudControlId.FIRE,
                    placement = layout.get(HudControlId.FIRE),
                    baseSize = fireBase,
                    icon = Icons.Rounded.GpsFixed,
                    tint = CyberMagenta,
                    fillColor = CyberMagenta.copy(alpha = 0.85f),
                    selected = selectedId == HudControlId.FIRE,
                    onSelect = { selectedId = HudControlId.FIRE },
                    onDragDp = { dx, dy ->
                        onLayoutChange(
                            latestLayout.update(HudControlId.FIRE) {
                                it.copy(offsetXdp = it.offsetXdp + dx, offsetYdp = it.offsetYdp + dy)
                            }
                        )
                    }
                )
            }

            // Compact top floating inspector bar for Scale, Opacity, Reset, and Done
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ArenaSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, TacticalAmber.copy(alpha = 0.8f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(if (compact) 0.96f else 0.88f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "EDITOR DE CONTROLES • ${selectedId.label.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TacticalAmber,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            Text(
                                "Arrastra cualquier control • Guardado automático",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIce,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onReset,
                            border = BorderStroke(1.dp, ArenaOutline),
                            modifier = Modifier.height(48.dp).testTag("hud_editor_reset_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Restablecer", tint = IceText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("RESTABLECER", color = IceText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                            modifier = Modifier.height(48.dp).testTag("hud_editor_done_button")
                        ) {
                            Text("LISTO", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Tamaño ${(selectedPlacement.scale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Slider(
                                value = selectedPlacement.scale,
                                onValueChange = { value ->
                                    onLayoutChange(latestLayout.update(selectedId) { it.copy(scale = value) })
                                },
                                valueRange = HudControlPlacement.MIN_SCALE..HudControlPlacement.MAX_SCALE,
                                colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan),
                                modifier = Modifier.weight(1f).testTag("hud_editor_scale_slider")
                            )
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Opacidad ${(selectedPlacement.alpha * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalAmber,
                                fontWeight = FontWeight.Bold
                            )
                            Slider(
                                value = selectedPlacement.alpha,
                                onValueChange = { value ->
                                    onLayoutChange(latestLayout.update(selectedId) { it.copy(alpha = value) })
                                },
                                valueRange = HudControlPlacement.MIN_ALPHA..HudControlPlacement.MAX_ALPHA,
                                colors = SliderDefaults.colors(thumbColor = TacticalAmber, activeTrackColor = TacticalAmber),
                                modifier = Modifier.weight(1f).testTag("hud_editor_opacity_slider")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableActionButton(
    id: HudControlId,
    placement: HudControlPlacement,
    baseSize: Dp,
    icon: ImageVector,
    tint: Color,
    selected: Boolean,
    fillColor: Color = tint.copy(alpha = 0.25f),
    onSelect: () -> Unit,
    onDragDp: (dxDp: Float, dyDp: Float) -> Unit
) {
    val density = LocalDensity.current
    val scaledSize = (baseSize * placement.scale).coerceAtLeast(48.dp)
    Surface(
        shape = CircleShape,
        color = fillColor,
        border = BorderStroke(if (selected) 3.dp else 1.8.dp, if (selected) TacticalAmber else tint),
        modifier = Modifier
            .offset {
                with(density) {
                    IntOffset(placement.offsetXdp.dp.roundToPx(), placement.offsetYdp.dp.roundToPx())
                }
            }
            .size(scaledSize)
            .graphicsLayer { alpha = placement.alpha }
            .pointerInput(id) { detectTapGestures { onSelect() } }
            .pointerInput(id) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDrag = { change, drag ->
                        change.consume()
                        onDragDp(drag.x / density.density, drag.y / density.density)
                    }
                )
            }
            .testTag("editor_control_${id.name.lowercase()}")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = id.label,
                tint = if (fillColor == tint.copy(alpha = 0.25f)) tint else IceText,
                modifier = Modifier.size((24f * placement.scale).dp.coerceIn(18.dp, 38.dp))
            )
        }
    }
}
