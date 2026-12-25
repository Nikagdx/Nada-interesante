package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PlayerProfile
import com.example.game.EconomyCatalog
import com.example.game.EmoteDefinition
import com.example.ui.theme.ArenaOutline
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.IceText
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive 6-slot radial Emote Wheel ("Rueda de Emotes").
 * - In Play mode, tapping any filled slot immediately performs that emote on the 3D character.
 * - In Edit mode (or tapping an empty slot), lets the player assign any owned emote to that slot.
 */
@Composable
fun EmoteWheelDialog(
    profile: PlayerProfile,
    initialEditSlot: Int? = null,
    onTriggerEmote: (String) -> Unit,
    onAssignSlot: (slotIndex: Int, emoteId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingSlot by remember { mutableStateOf(initialEditSlot) }
    var editMode by remember { mutableStateOf(initialEditSlot != null) }

    val wheelSlots = remember(profile.emoteWheelIds) {
        (0 until EconomyCatalog.EMOTE_WHEEL_SIZE).map { idx ->
            profile.emoteWheelIds.getOrNull(idx).orEmpty()
        }
    }
    val ownedEmotes = remember(profile.ownedEmoteIds) {
        EconomyCatalog.emotes.filter { it.id in profile.ownedEmoteIds }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.78f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ArenaSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, CyberCyan.copy(alpha = 0.85f)),
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .clickable(enabled = false) {}
                    .testTag("emote_wheel_dialog")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: 6-slot radial wheel
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SectionHeaderBadge(Icons.Rounded.SentimentVerySatisfied, Color(0xFFFF66CC), size = 26.dp)
                            Column {
                                Text(
                                    "RUEDA DE EMOTES",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IceText,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    if (editMode) "Toca una ranura para equipar" else "Toca un emote para usarlo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedIce
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                onClick = {
                                    editMode = !editMode
                                    if (!editMode) editingSlot = null
                                    else if (editingSlot == null) editingSlot = wheelSlots.indexOfFirst { it.isBlank() }.takeIf { it >= 0 } ?: 0
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (editMode) TacticalAmber else ArenaSurfaceElevated,
                                border = BorderStroke(1.dp, if (editMode) TacticalAmber else ArenaOutline),
                                modifier = Modifier.height(48.dp).testTag("emote_wheel_edit_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Editar rueda",
                                        tint = if (editMode) ObsidianBg else TacticalAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        if (editMode) "LISTO" else "EDITAR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (editMode) ObsidianBg else IceText,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }

                        BoxWithConstraints(
                            modifier = Modifier.size(238.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val wheelPx = with(LocalDensity.current) { maxWidth.toPx() }
                            val center = wheelPx / 2f
                            val orbitPx = wheelPx * 0.34f
                            val slotSizeDp = 64.dp
                            val slotHalfPx = with(LocalDensity.current) { (slotSizeDp / 2).toPx() }

                            // Decorative neon wheel rings and spokes
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = CyberCyan.copy(alpha = 0.22f),
                                    radius = orbitPx,
                                    style = Stroke(width = 3f)
                                )
                                drawCircle(
                                    color = VoidPurple.copy(alpha = 0.28f),
                                    radius = size.minDimension * 0.16f
                                )
                                for (i in 0 until EconomyCatalog.EMOTE_WHEEL_SIZE) {
                                    val angleRad = (-90.0 + i * 60.0) * (PI / 180.0)
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.10f),
                                        start = Offset(center, center),
                                        end = Offset(
                                            center + (orbitPx * cos(angleRad)).toFloat(),
                                            center + (orbitPx * sin(angleRad)).toFloat()
                                        ),
                                        strokeWidth = 2f
                                    )
                                }
                            }

                            // Center close button
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(ArenaSurfaceElevated)
                                    .testTag("emote_wheel_close")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = MutedIce)
                            }

                            // 6 Radial Slots
                            wheelSlots.forEachIndexed { idx, emoteId ->
                                val angleRad = (-90.0 + idx * 60.0) * (PI / 180.0)
                                val x = (orbitPx * cos(angleRad) - slotHalfPx + center).roundToInt()
                                val y = (orbitPx * sin(angleRad) - slotHalfPx + center).roundToInt()
                                val emote: EmoteDefinition? = emoteId.takeIf { it.isNotBlank() }?.let { EconomyCatalog.emoteById(it) }
                                val isSelectedForEdit = editingSlot == idx
                                val accent = if (emote != null) Color(emote.accentHex) else MutedIce

                                Surface(
                                    onClick = {
                                        if (editMode || emote == null) {
                                            editMode = true
                                            editingSlot = idx
                                        } else {
                                            onTriggerEmote(emote.id)
                                            onDismiss()
                                        }
                                    },
                                    shape = CircleShape,
                                    color = when {
                                        isSelectedForEdit -> TacticalAmber.copy(alpha = 0.28f)
                                        emote != null -> accent.copy(alpha = 0.20f)
                                        else -> ArenaSurfaceElevated.copy(alpha = 0.85f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelectedForEdit) 2.4.dp else 1.5.dp,
                                        color = if (isSelectedForEdit) TacticalAmber else accent.copy(alpha = 0.85f)
                                    ),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset { IntOffset(x, y) }
                                        .size(slotSizeDp)
                                        .testTag("emote_wheel_slot_$idx")
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        if (emote != null) {
                                            Icon(
                                                imageVector = emoteIcon(emote.style),
                                                contentDescription = emote.name,
                                                tint = accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = emote.name.split(" ").first(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = IceText,
                                                fontWeight = FontWeight.Black,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Asignar emote",
                                                tint = MutedIce,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                "#${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedIce
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right: Owned emotes picker when editing a slot (or quick summary)
                    if (editMode) {
                        val targetSlot = editingSlot ?: 0
                        Column(
                            modifier = Modifier.width(235.dp).height(280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "RANURA #${targetSlot + 1} • ELIGE UN EMOTE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalAmber,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                "Desbloqueados: ${ownedEmotes.size}/${EconomyCatalog.emotes.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIce
                            )
                            LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(EconomyCatalog.emotes, key = { it.id }) { em ->
                                    val owned = em.id in profile.ownedEmoteIds
                                    val inThisSlot = wheelSlots.getOrNull(targetSlot) == em.id
                                    val slotIdx = wheelSlots.indexOf(em.id)
                                    val accent = Color(em.accentHex)
                                    Surface(
                                        onClick = {
                                            if (owned) {
                                                onAssignSlot(targetSlot, em.id)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            inThisSlot -> TacticalAmber.copy(alpha = 0.24f)
                                            owned -> ArenaSurfaceElevated
                                            else -> ObsidianBg.copy(alpha = 0.65f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (inThisSlot) TacticalAmber else if (owned) accent.copy(alpha = 0.6f) else ArenaOutline
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            EmoteEmblem(emote = em, size = 32.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    em.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (owned) IceText else MutedIce,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    when {
                                                        inThisSlot -> "En esta ranura"
                                                        slotIdx >= 0 -> "Ranura #${slotIdx + 1}"
                                                        owned -> "Toca para equipar"
                                                        else -> "Tienda: ${em.defaultCoinPrice}🪙 / ${em.defaultDiamondPrice}💎"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (inThisSlot) TacticalAmber else if (owned) accent else MutedIce,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (!owned) {
                                                Icon(Icons.Rounded.Lock, contentDescription = "Bloqueado", tint = MutedIce, modifier = Modifier.size(16.dp))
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
