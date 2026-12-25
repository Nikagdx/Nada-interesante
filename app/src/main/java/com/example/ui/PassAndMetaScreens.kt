package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CodeAudience
import com.example.data.MailMessageDoc
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
import com.example.data.ProfileProgression
import com.example.data.RedeemCodeDoc
import com.example.game.EconomyCatalog
import com.example.game.GameEventDefinition
import com.example.game.MissionDefinition
import com.example.game.PassTierReward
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

@Composable
fun BattlePassScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    statusMessage: String?,
    onUnlockPremium: () -> Unit,
    onBuyTiers: (Int) -> Unit,
    onClaimTier: (PassTierReward, Boolean) -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)
    val maxBuyableTiers = (ProfileProgression.MAX_PASS_TIER - profile.passTier.coerceIn(1L, ProfileProgression.MAX_PASS_TIER)).toInt()
    var showBuyDialog by remember { mutableStateOf(false) }
    var selectedTiersToBuy by remember { mutableStateOf(1) }

    CyberScreenShell(
        title = "PASE DE BATALLA • NV.${profile.passTier}/20",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.MilitaryTech,
        titleAccent = TacticalAmber,
        trailingAction = {
            if (!profile.passPremium) {
                Button(
                    onClick = onUnlockPremium,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PREMIUM ${ProfileProgression.PREMIUM_PASS_DIAMONDS} 💎", fontWeight = FontWeight.Black)
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "XP ${profile.passXp}/${profile.xpToNextPassTier}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyberCyan,
                    fontWeight = FontWeight.Bold
                )
                LinearProgressIndicator(
                    progress = { (profile.passXp.toFloat() / profile.xpToNextPassTier.toFloat()).coerceIn(0f, 1f) },
                    color = TacticalAmber,
                    trackColor = ArenaSurfaceElevated,
                    modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                )
                Text(
                    if (profile.passPremium) "PREMIUM ACTIVO" else "PASE GRATIS",
                    color = if (profile.passPremium) TacticalAmber else MutedIce,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black
                )
                if (maxBuyableTiers > 0) {
                    Button(
                        onClick = {
                            selectedTiersToBuy = 1.coerceAtMost(maxBuyableTiers)
                            showBuyDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VoidPurple, contentColor = IceText),
                        border = BorderStroke(1.dp, CyberCyan),
                        modifier = Modifier.height(48.dp).testTag("buy_pass_tiers_button")
                    ) {
                        Icon(Icons.Rounded.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "+ NIVELES (${ProfileProgression.PASS_TIER_DIAMONDS}💎)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ShieldMint.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, ShieldMint)
                    ) {
                        Text(
                            "NIVEL MÁX.",
                            color = ShieldMint,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(EconomyCatalog.passTiers, key = { it.tier }) { r ->
                    val unlocked = profile.passTier >= r.tier
                    val freeClaimed = "F_${r.tier}" in profile.claimedPassTiers
                    val premClaimed = "P_${r.tier}" in profile.claimedPassTiers
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ArenaSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.2.dp, if (unlocked) TacticalAmber else ArenaOutline),
                        modifier = Modifier.width(154.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                r.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (unlocked) TacticalAmber else MutedIce,
                                fontWeight = FontWeight.Black
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ArenaSurfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("GRATIS", style = MaterialTheme.typography.labelSmall, color = CyberCyan, fontWeight = FontWeight.Black)
                                    PassRewardEmblem(reward = r, isPremiumTrack = false, size = 44.dp)
                                    Text(
                                        r.freeSkinId?.let { SkinCatalog.byId(it).name }
                                            ?: r.freeEmoteId?.let { EconomyCatalog.emoteById(it).name }
                                            ?: "${r.freeCoins}🪙 ${if (r.freeDiamonds > 0) "+${r.freeDiamonds}💎" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IceText,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Button(
                                        onClick = { onClaimTier(r, false) },
                                        enabled = unlocked && !freeClaimed,
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        if (freeClaimed) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Reclamado", modifier = Modifier.size(16.dp))
                                        } else {
                                            Text("RECLAMAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VoidPurple.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(12.dp))
                                        Text("PREMIUM", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontWeight = FontWeight.Black)
                                    }
                                    PassRewardEmblem(reward = r, isPremiumTrack = true, size = 44.dp)
                                    val label = r.premiumSkinId?.let { SkinCatalog.byId(it).name }
                                        ?: r.premiumWeaponId?.let { EconomyCatalog.weaponById(it).name }
                                        ?: r.premiumAccessoryId?.let { EconomyCatalog.accessoryById(it).name }
                                        ?: r.premiumEmoteId?.let { EconomyCatalog.emoteById(it).name }
                                        ?: "${r.premiumCoins}🪙 +${r.premiumDiamonds}💎"
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IceText,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Button(
                                        onClick = { onClaimTier(r, true) },
                                        enabled = unlocked && profile.passPremium && !premClaimed,
                                        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        when {
                                            premClaimed -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Reclamado", modifier = Modifier.size(16.dp))
                                            !profile.passPremium -> Icon(Icons.Rounded.Lock, contentDescription = "Requiere Premium", modifier = Modifier.size(16.dp))
                                            else -> Text("RECLAMAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                            if (!unlocked) {
                                val needed = (r.tier - profile.passTier.toInt()).coerceAtLeast(1)
                                OutlinedButton(
                                    onClick = {
                                        selectedTiersToBuy = needed.coerceAtMost(maxBuyableTiers)
                                        showBuyDialog = true
                                    },
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.8f)),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("unlock_tier_${r.tier}_button")
                                ) {
                                    Text(
                                        "SUBIR +$needed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberCyan,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBuyDialog && maxBuyableTiers > 0) {
        BuyPassTiersDialog(
            profile = profile,
            maxBuyable = maxBuyableTiers,
            selectedCount = selectedTiersToBuy.coerceIn(1, maxBuyableTiers),
            onCountChange = { selectedTiersToBuy = it.coerceIn(1, maxBuyableTiers) },
            onConfirm = { count ->
                showBuyDialog = false
                onBuyTiers(count)
            },
            onDismiss = { showBuyDialog = false }
        )
    }
}

@Composable
private fun BuyPassTiersDialog(
    profile: PlayerProfile,
    maxBuyable: Int,
    selectedCount: Int,
    onCountChange: (Int) -> Unit,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val totalCost = selectedCount.toLong() * ProfileProgression.PASS_TIER_DIAMONDS
    val targetTier = (profile.passTier + selectedCount).coerceAtMost(ProfileProgression.MAX_PASS_TIER)
    val canAfford = profile.diamonds >= totalCost
    val unlockedRewardsCount = EconomyCatalog.passTiers.count { it.tier in (profile.passTier + 1)..targetTier }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurface,
        titleContentColor = IceText,
        textContentColor = MutedIce,
        title = {
            Text(
                "COMPRAR NIVELES DEL PASE",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = TacticalAmber
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "NV.${profile.passTier} → NV.$targetTier",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = CyberCyan
                    )
                    Text(
                        "Saldo: ${profile.diamonds} 💎",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (canAfford) IceText else CriticalRed
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onCountChange(selectedCount - 1) },
                        enabled = selectedCount > 1,
                        border = BorderStroke(1.dp, ArenaOutline),
                        modifier = Modifier.height(48.dp).width(56.dp).testTag("pass_tier_minus_button")
                    ) {
                        Text("−", style = MaterialTheme.typography.titleMedium, color = IceText, fontWeight = FontWeight.Black)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaSurfaceElevated,
                        border = BorderStroke(1.dp, VoidPurple),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "+$selectedCount ${if (selectedCount == 1) "NIVEL" else "NIVELES"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = IceText,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onCountChange(selectedCount + 1) },
                        enabled = selectedCount < maxBuyable,
                        border = BorderStroke(1.dp, ArenaOutline),
                        modifier = Modifier.height(48.dp).width(56.dp).testTag("pass_tier_plus_button")
                    ) {
                        Text("+", style = MaterialTheme.typography.titleMedium, color = IceText, fontWeight = FontWeight.Black)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(1 to "+1", 5 to "+5", maxBuyable to "MÁX")
                    presets.forEach { (preset, label) ->
                        val clamped = preset.coerceIn(1, maxBuyable)
                        val active = selectedCount == clamped
                        OutlinedButton(
                            onClick = { onCountChange(clamped) },
                            border = BorderStroke(1.dp, if (active) TacticalAmber else ArenaOutline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) TacticalAmber.copy(alpha = 0.16f) else Color.Transparent,
                                contentColor = if (active) TacticalAmber else IceText
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(label, fontWeight = FontWeight.Black)
                        }
                    }
                }

                Text(
                    "Desbloquea $unlockedRewardsCount ${if (unlockedRewardsCount == 1) "nivel nuevo" else "niveles nuevos"} (${ProfileProgression.PASS_TIER_DIAMONDS} 💎 c/u).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedIce
                )
                if (!canAfford) {
                    Text(
                        "Diamantes insuficientes para esta cantidad.",
                        style = MaterialTheme.typography.labelMedium,
                        color = CriticalRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedCount) },
                enabled = canAfford,
                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg),
                modifier = Modifier.height(48.dp).testTag("confirm_buy_pass_tiers_button")
            ) {
                Text("COMPRAR ($totalCost 💎)", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("CANCELAR", color = MutedIce, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun MissionsScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    statusMessage: String?,
    onClaimMission: (MissionDefinition) -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)
    CyberScreenShell(
        title = "MISIONES DIARIAS Y SEMANALES",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.EmojiEvents,
        titleAccent = CyberCyan
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EconomyCatalog.missions, key = { it.id }) { m ->
                val prog = ProfileProgression.missionProgress(profile, m).coerceAtMost(m.target.toLong())
                val claimed = m.id in profile.claimedMissionIds
                val done = prog >= m.target
                Surface(shape = RoundedCornerShape(14.dp), color = ArenaSurface.copy(alpha = 0.90f), border = BorderStroke(1.dp, if (done) ShieldMint else ArenaOutline), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MissionEmblem(statKey = m.statKey, isWeekly = m.isWeekly, size = 44.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${if (m.isWeekly) "SEMANAL" else "DIARIA"} • ${m.title}", style = MaterialTheme.typography.labelLarge, color = if (m.isWeekly) TacticalAmber else CyberCyan, fontWeight = FontWeight.Black)
                            Text("${m.description} ($prog/${m.target})", style = MaterialTheme.typography.bodySmall, color = MutedIce)
                            LinearProgressIndicator(
                                progress = { (prog.toFloat() / m.target.toFloat()).coerceIn(0f, 1f) },
                                color = if (done) ShieldMint else CyberCyan,
                                trackColor = ArenaSurfaceElevated,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                            Text("Recompensa: ${m.coinReward}🪙 • ${m.diamondReward}💎 • ${m.passXpReward} XP", style = MaterialTheme.typography.labelSmall, color = IceText)
                        }
                        Button(onClick = { onClaimMission(m) }, enabled = done && !claimed, colors = ButtonDefaults.buttonColors(containerColor = ShieldMint, contentColor = ObsidianBg), modifier = Modifier.height(48.dp)) {
                            Icon(if (claimed) Icons.Rounded.CheckCircle else Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (claimed) "COBRADA" else "RECLAMAR", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EventsScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    events: List<GameEventDefinition>,
    statusMessage: String?,
    onClaimEvent: (GameEventDefinition) -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)
    CyberScreenShell(
        title = "EVENTOS Y RECOMPENSAS",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.Celebration,
        titleAccent = VoidPurple
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(events.filter { it.active }, key = { it.id }) { e ->
                val claimed = e.id in profile.claimedEventIds
                Surface(shape = RoundedCornerShape(16.dp), color = ArenaSurface.copy(alpha = 0.92f), border = BorderStroke(1.2.dp, VoidPurple), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EventEmblem(event = e, size = 50.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(e.badgeText, style = MaterialTheme.typography.labelSmall, color = TacticalAmber, fontWeight = FontWeight.Black)
                            Text(e.title, style = MaterialTheme.typography.titleMedium, color = IceText, fontWeight = FontWeight.Black)
                            Text(e.description, style = MaterialTheme.typography.bodySmall, color = MutedIce)
                            val skinBonus = e.skinRewardId?.let { " + Skin ${SkinCatalog.byId(it).name}" } ?: ""
                            Text("${e.coinReward}🪙 • ${e.diamondReward}💎$skinBonus", style = MaterialTheme.typography.labelMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
                        }
                        Button(onClick = { onClaimEvent(e) }, enabled = !claimed, colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg), modifier = Modifier.height(48.dp)) {
                            Icon(if (claimed) Icons.Rounded.CheckCircle else Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (claimed) "RECLAMADO" else "RECLAMAR", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MailScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    mailList: List<MailMessageDoc>,
    redeemCodes: List<RedeemCodeDoc> = emptyList(),
    statusMessage: String?,
    onClaimMail: (MailMessageDoc) -> Unit,
    onRedeemCode: (String) -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)
    var codeInput by remember { mutableStateOf("") }
    val isOwner = PlayerBadge.OWNER in badges
    val eligibleCodes = remember(redeemCodes, badges) {
        redeemCodes
            .filter { it.active && CodeAudience.canUse(it.audience, badges, isOwner) }
            .sortedByDescending {
                when (CodeAudience.normalize(it.audience)) {
                    CodeAudience.OWNER -> 3
                    CodeAudience.ADMIN -> 2
                    CodeAudience.MOD -> 1
                    else -> 0
                }
            }
    }
    CyberScreenShell(
        title = "CORREO Y CÓDIGOS",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.Mail,
        titleAccent = CyberCyan
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeaderBadge(icon = Icons.Rounded.ConfirmationNumber, accent = TacticalAmber, size = 40.dp)
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().take(24) },
                    label = { Text("Canjear código (ej. CYBER2026)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onRedeemCode(codeInput); codeInput = "" }, colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg), modifier = Modifier.height(54.dp)) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CANJEAR", fontWeight = FontWeight.Black)
                }
            }
            if (eligibleCodes.isNotEmpty()) {
                Text(
                    text = if (PlayerBadge.MOD in badges || PlayerBadge.ADMIN in badges || isOwner) {
                        "CÓDIGOS DISPONIBLES PARA TU RANGO (MOD • ADMIN • OWNER • TODOS)"
                    } else {
                        "CÓDIGOS PROMOCIONALES ACTIVOS"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalAmber,
                    fontWeight = FontWeight.Black
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    items(eligibleCodes, key = { "mail_code_${it.code}" }) { c ->
                        val normAud = CodeAudience.normalize(c.audience)
                        val accent = when (normAud) {
                            CodeAudience.OWNER -> TacticalAmber
                            CodeAudience.ADMIN -> Color(PlayerBadge.ADMIN.colorHex)
                            CodeAudience.MOD -> Color(PlayerBadge.MOD.colorHex)
                            else -> CyberCyan
                        }
                        val redeemed = c.code.uppercase() in profile.redeemedCodes
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ArenaSurface.copy(alpha = 0.92f),
                            border = BorderStroke(1.2.dp, accent.copy(alpha = if (redeemed) 0.35f else 0.9f)),
                            modifier = Modifier.width(235.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "$normAud • ${c.code}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val rewardText = buildString {
                                        if (c.coins > 0) append("${c.coins}🪙 ")
                                        if (c.diamonds > 0) append("${c.diamonds}💎 ")
                                        if (c.skinId.isNotBlank()) append("Skin ${SkinCatalog.byId(c.skinId).name}")
                                    }
                                    Text(rewardText, style = MaterialTheme.typography.labelSmall, color = IceText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = { onRedeemCode(c.code) },
                                    enabled = !redeemed,
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianBg),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        if (redeemed) "LISTO" else "CANJEAR",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(mailList, key = { it.id }) { m ->
                    Surface(shape = RoundedCornerShape(14.dp), color = ArenaSurface.copy(alpha = 0.90f), border = BorderStroke(1.dp, if (m.claimed) ArenaOutline else TacticalAmber), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MailEmblem(mail = m, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, style = MaterialTheme.typography.titleSmall, color = IceText, fontWeight = FontWeight.Black)
                                Text("${m.senderName} • ${m.body}", style = MaterialTheme.typography.bodySmall, color = MutedIce)
                                val bonus = buildString {
                                    if (m.coins > 0) append("${m.coins}🪙 ")
                                    if (m.diamonds > 0) append("${m.diamonds}💎 ")
                                    if (m.skinId.isNotBlank()) append("Skin: ${SkinCatalog.byId(m.skinId).name}")
                                }
                                if (bonus.isNotBlank()) Text(bonus, style = MaterialTheme.typography.labelMedium, color = TacticalAmber, fontWeight = FontWeight.Bold)
                            }
                            if (m.claimed) {
                                OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.height(48.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("RECLAMADO")
                                }
                            } else {
                                Button(onClick = { onClaimMail(m) }, colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianBg), modifier = Modifier.height(48.dp)) {
                                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("COBRAR", fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
