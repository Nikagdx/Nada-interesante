package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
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

@Immutable
data class AiCoachMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

/**
 * Real-time Gemini tactical coach screen powered by Firebase AI Logic.
 * Streams personalized duel strategy, farming tips, and emote/loadout advice in Spanish.
 */
@Composable
fun AiCoachScreen(
    profile: PlayerProfile,
    badges: List<PlayerBadge>,
    messages: List<AiCoachMessage>,
    isGenerating: Boolean,
    errorMessage: String?,
    statusMessage: String?,
    onSendPrompt: (String) -> Unit,
    onRetryLast: () -> Unit,
    onClearChat: () -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit
) {
    BackHandler(onBack = onBack)

    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = remember {
        listOf(
            "¿Qué estrategia va mejor con mi skin?",
            "¿Cómo consigo diamantes más rápido?",
            "¿Me conviene mejorar mi personaje ahora?",
            "¿Cómo ganar en dificultad Difícil?",
            "Recomiéndame un emote y arma pro"
        )
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    CyberScreenShell(
        title = "COACH IA GEMINI",
        profile = profile,
        badges = badges,
        statusMessage = statusMessage,
        onBack = onBack,
        onDismissMessage = onDismissMessage,
        titleIcon = Icons.Rounded.AutoAwesome,
        titleAccent = CyberCyan
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Quick tactical prompt chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickPrompts.forEachIndexed { idx, prompt ->
                    Surface(
                        onClick = { if (!isGenerating) onSendPrompt(prompt) },
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaSurfaceElevated,
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                        modifier = Modifier.height(48.dp).testTag("ai_quick_prompt_$idx")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall,
                                color = IceText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearChat,
                        enabled = !isGenerating,
                        modifier = Modifier.size(48.dp).testTag("ai_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Limpiar chat",
                            tint = MutedIce
                        )
                    }
                }
            }

            // Conversation list
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ArenaSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, ArenaOutline),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SectionHeaderBadge(Icons.Rounded.Psychology, CyberCyan, size = 54.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "¡Pregúntale a tu Cyber Coach!",
                            style = MaterialTheme.typography.titleMedium,
                            color = IceText,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Analiza tu skin equipada, nivel, arma, diamantes y rueda de emotes para darte consejos reales en tiempo real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedIce
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (msg.isUser) VoidPurple.copy(alpha = 0.42f) else ArenaSurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (msg.isUser) VoidPurple else CyberCyan.copy(alpha = 0.65f)
                                    ),
                                    modifier = Modifier.widthIn(max = 560.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (msg.isUser) Icons.Rounded.Psychology else Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = if (msg.isUser) TacticalAmber else CyberCyan,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (msg.isUser) profile.displayName.uppercase() else "CYBER COACH",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (msg.isUser) TacticalAmber else CyberCyan,
                                                fontWeight = FontWeight.Black
                                            )
                                            if (msg.isStreaming) {
                                                Spacer(Modifier.width(4.dp))
                                                CircularProgressIndicator(
                                                    color = ShieldMint,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = msg.text.ifBlank { "Pensando estrategia..." },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IceText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CriticalRed.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, CriticalRed),
                    modifier = Modifier.fillMaxWidth().testTag("ai_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = IceText,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onRetryLast,
                            enabled = !isGenerating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CriticalRed,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.height(48.dp).testTag("ai_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reintentar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(300) },
                    label = { Text("Pregunta sobre tácticas, skins o emotes") },
                    singleLine = true,
                    enabled = !isGenerating,
                    modifier = Modifier.weight(1f).testTag("ai_coach_input")
                )
                Button(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotEmpty() && !isGenerating) {
                            input = ""
                            onSendPrompt(trimmed)
                        }
                    },
                    enabled = input.isNotBlank() && !isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberCyan,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier.height(54.dp).testTag("ai_coach_send")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = ObsidianBg,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar")
                        Spacer(Modifier.width(4.dp))
                        Text("ENVIAR", fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
