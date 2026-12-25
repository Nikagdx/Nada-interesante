package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
import com.example.data.ProfileProgression
import com.example.game.CharacterAnimState
import com.example.game.EconomyCatalog
import com.example.game.EmoteDefinition
import com.example.game.MythicPerks
import com.example.game.SkinCatalog
import com.example.game.SkinRarity
import com.example.render.CharacterShowcaseView
import com.example.ui.theme.ArenaOutline
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.IceText
import com.example.ui.theme.MutedIce
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ShieldMint
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VoidPurple

/**
 * Interactive 3D Character & Skin Selector showing all 24 distinct Roblox-style anime silhouettes,
 * 360-degree drag rotation, live animation toggles, coin-based character upgrades (NV.1–10),
 * and diamond-only skin unlocks scaled by rarity difficulty.
 */
@Composable
fun CharactersScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    statusMessage: String?,
    effectivePrice: (String, Int, Int) -> Pair<Int, Int>,
    activeEmote: EmoteDefinition? = null,
    onTriggerEmote: (String) -> Unit = {},
    onAssignEmoteSlot: (Int, String) -> Unit = { _, _ -> },
    onEquipSkin: (String) -> Unit,
    onUpgradeSkin: (String) -> Unit = {},
    onPurchaseSkin: (String, Int, Int, Boolean) -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)

    var previewSkinId by remember { mutableStateOf(profile.equippedSkinId) }
    var animState by remember { mutableStateOf(CharacterAnimState.IDLE) }
    var showEmoteWheel by remember { mutableStateOf(false) }

    val previewSkin = remember(previewSkinId) { SkinCatalog.byId(previewSkinId) }
    val weapon = remember(profile.equippedWeaponId) { EconomyCatalog.weaponById(profile.equippedWeaponId) }
    val accessory = remember(profile.equippedAccessoryId) { EconomyCatalog.accessoryById(profile.equippedAccessoryId) }
    val equippedEmote = remember(profile.equippedEmoteId) { EconomyCatalog.emoteById(profile.equippedEmoteId) }
    val owned = previewSkin.id in profile.ownedSkinIds
    val equipped = previewSkin.id == profile.equippedSkinId
    val skinLevel = profile.skinLevelOf(previewSkin.id)
    val upgradeCost = ProfileProgression.skinUpgradeCost(skinLevel)
    val (_, diamondPrice) = effectivePrice(previewSkin.id, previewSkin.defaultCoinPrice, previewSkin.defaultDiamondPrice)

    CyberScreenShell(
        title = "PERSONAJES Y SKINS (${SkinCatalog.all.size})",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.Face,
        titleAccent = CyberCyan
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Left: Skin roster (starters first or sorted by rarity)
            LazyColumn(
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    SkinCatalog.all.sortedWith(compareByDescending<com.example.game.SkinDefinition> { it.id in profile.ownedSkinIds }.thenBy { it.rarity.sortOrder }.thenBy { it.defaultDiamondPrice }),
                    key = { it.id }
                ) { s ->
                    val isSelected = s.id == previewSkinId
                    val isOwned = s.id in profile.ownedSkinIds
                    val isEquipped = s.id == profile.equippedSkinId
                    val rarityColor = Color(s.rarity.colorHex)
                    val sLevel = profile.skinLevelOf(s.id)
                    Surface(
                        onClick = { previewSkinId = s.id },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) rarityColor.copy(alpha = 0.22f) else ArenaSurface.copy(alpha = 0.88f),
                        border = BorderStroke(if (isSelected) 1.6.dp else 1.dp, if (isSelected) rarityColor else ArenaOutline),
                        modifier = Modifier.fillMaxWidth().height(58.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SkinEmblem(skin = s, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.labelLarge, color = IceText, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (isOwned) "NV.$sLevel • ${s.title}" else "${s.rarity.difficultyLabel} • ${s.defaultDiamondPrice}💎",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOwned) ShieldMint else rarityColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                RarityChip(s.rarity)
                                if (isEquipped) Text("EQUIPADA", style = MaterialTheme.typography.labelSmall, color = CyberCyan, fontWeight = FontWeight.Black)
                                else if (isOwned) Text("TUYA", style = MaterialTheme.typography.labelSmall, color = TacticalAmber)
                                else Icon(Icons.Rounded.Lock, contentDescription = "Bloqueada", tint = MutedIce, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // Center: 360 rotatable 3D showcase + animation chips
            Column(modifier = Modifier.weight(1.20f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (activeEmote != null) "Emote: ${activeEmote.name}" else "Arrastra para girar 360°",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeEmote != null) Color(activeEmote.accentHex) else MutedIce,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianBg,
                    border = BorderStroke(
                        1.5.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color(previewSkin.secondaryHex).copy(alpha = 0.85f),
                                Color(previewSkin.accentHex).copy(alpha = 0.45f)
                            )
                        )
                    ),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    CharacterShowcaseView(
                        skin = previewSkin,
                        weapon = weapon,
                        accessory = accessory,
                        animState = animState,
                        activeEmote = activeEmote?.style,
                        autoRotate = false,
                        modifier = Modifier.fillMaxSize().padding(2.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    CharacterAnimState.entries.forEach { st ->
                        val active = st == animState && activeEmote == null
                        val stIcon = when (st) {
                            CharacterAnimState.IDLE -> Icons.Rounded.Person
                            CharacterAnimState.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
                            CharacterAnimState.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
                            CharacterAnimState.COMBAT -> Icons.Rounded.GpsFixed
                            CharacterAnimState.VICTORY -> Icons.Rounded.EmojiEvents
                        }
                        Surface(
                            onClick = { animState = st },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) VoidPurple else ArenaSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) CyberCyan else ArenaOutline),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(stIcon, contentDescription = st.label, tint = if (active) TacticalAmber else MutedIce, modifier = Modifier.size(16.dp))
                                Text(st.label, style = MaterialTheme.typography.labelSmall, color = IceText, maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Surface(
                        onClick = { showEmoteWheel = true },
                        shape = RoundedCornerShape(8.dp),
                        color = Color(equippedEmote.accentHex).copy(alpha = 0.25f),
                        border = BorderStroke(1.2.dp, Color(equippedEmote.accentHex)),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("characters_emote_button")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(emoteIcon(equippedEmote.style), contentDescription = "Abrir rueda de emotes", tint = Color(equippedEmote.accentHex), modifier = Modifier.size(16.dp))
                            Text("RUEDA", style = MaterialTheme.typography.labelSmall, color = IceText, maxLines = 1, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            // Right: Skin details, ability, level upgrade (coins), or diamond-only unlock
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ArenaSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.2.dp, Color(previewSkin.rarity.colorHex).copy(alpha = 0.8f)),
                modifier = Modifier.weight(0.95f).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkinEmblem(skin = previewSkin, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                RarityChip(previewSkin.rarity)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(previewSkin.rarity.colorHex).copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        if (previewSkin.isFreeDefault) "REGALO" else previewSkin.rarity.difficultyLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(previewSkin.rarity.colorHex),
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(previewSkin.name, style = MaterialTheme.typography.titleMedium, color = IceText, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Special Ability card
                    Surface(shape = RoundedCornerShape(10.dp), color = ArenaSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionHeaderBadge(Icons.Rounded.AutoAwesome, Color(previewSkin.ability.colorHex), size = 22.dp)
                                Text(previewSkin.ability.title, style = MaterialTheme.typography.labelMedium, color = Color(previewSkin.ability.colorHex), fontWeight = FontWeight.Black)
                            }
                            Text(previewSkin.ability.description, style = MaterialTheme.typography.bodySmall, color = MutedIce)
                        }
                    }

                    if (previewSkin.isMythic) {
                        val mythicColor = Color(SkinRarity.MITICA.colorHex)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = mythicColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.2.dp, mythicColor.copy(alpha = 0.85f)),
                            modifier = Modifier.fillMaxWidth().testTag("mythic_perks_card")
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    "BENEFICIOS MÍTICOS EXCLUSIVOS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mythicColor,
                                    fontWeight = FontWeight.Black
                                )
                                MythicPerks.perksSummary(previewSkin).forEach { perk ->
                                    Text("• $perk", style = MaterialTheme.typography.labelSmall, color = IceText)
                                }
                                if (previewSkin.killEffectLabel.isNotBlank()) {
                                    Text(
                                        "Efecto eliminación: ${previewSkin.killEffectLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TacticalAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Upgrade stats box (Coins improve owned characters!)
                    Surface(shape = RoundedCornerShape(10.dp), color = ArenaSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("NIVEL DE MEJORA", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontWeight = FontWeight.Black)
                                Text("NV.$skinLevel / ${ProfileProgression.MAX_SKIN_LEVEL}", style = MaterialTheme.typography.labelMedium, color = ShieldMint, fontWeight = FontWeight.Black)
                            }
                            LinearProgressIndicator(
                                progress = { skinLevel.toFloat() / ProfileProgression.MAX_SKIN_LEVEL.toFloat() },
                                color = ShieldMint,
                                trackColor = ObsidianBg,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                            )
                            val bonusDmg = (skinLevel - 1) * 2
                            val bonusVel = (skinLevel - 1) * 3
                            Text(
                                "Daño +$bonusDmg • Vel +$bonusVel% • CD -${"%.2f".format((skinLevel - 1) * 0.35f)}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIce,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    if (owned) {
                        // Coin upgrade button
                        if (skinLevel < ProfileProgression.MAX_SKIN_LEVEL) {
                            Button(
                                onClick = { onUpgradeSkin(previewSkin.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("upgrade_skin_button")
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("MEJORAR ($upgradeCost)", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("NIVEL MÁXIMO", fontWeight = FontWeight.Black)
                            }
                        }
                        if (equipped) {
                            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("EQUIPADA")
                            }
                        } else {
                            Button(
                                onClick = { onEquipSkin(previewSkin.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("equip_skin_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("EQUIPAR", fontWeight = FontWeight.Black)
                            }
                        }
                    } else {
                        // Locked skin: DIAMONDS ONLY!
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(previewSkin.rarity.colorHex).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color(previewSkin.rarity.colorHex).copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "SOLO DIAMANTES • ¡A chambear!",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(previewSkin.rarity.colorHex),
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        Button(
                            onClick = { onPurchaseSkin(previewSkin.id, 0, previewSkin.defaultDiamondPrice, true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(previewSkin.rarity.colorHex),
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("unlock_skin_diamond_button")
                        ) {
                            Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("DESBLOQUEAR ($diamondPrice)", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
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
