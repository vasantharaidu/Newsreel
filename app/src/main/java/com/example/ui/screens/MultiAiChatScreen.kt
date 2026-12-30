package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ShortProject
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor

data class AiHubChatMessage(
    val id: String,
    val isUser: Boolean,
    val persona: String,
    val text: String
)

private val AI_PERSONAS = listOf("Gemini", "ChatGPT", "Claude", "Meta AI")

private val QUICK_PROMPTS = listOf(
    "Write a 30s Tamil viral hook",
    "Suggest thumbnail text",
    "Generate image prompt",
    "Find funny angle"
)

@Composable
fun MultiAiChatScreen(
    activeShort: ShortProject?,
    selectedPersona: String,
    messages: List<AiHubChatMessage>,
    isSending: Boolean,
    onSelectPersona: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendReplyToScript: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("multi_ai_chat_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StudioSectionHeader(
            title = "Multi-AI Studio Chat",
            subtitle = "Switch assistant personas & send any reply straight to your video script"
        )

        // AI Model Persona Switcher Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AI_PERSONAS.forEach { persona ->
                val selected = selectedPersona == persona
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPersona(persona) },
                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(persona) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioViolet,
                        selectedLabelColor = InkPrimary,
                        selectedLeadingIconColor = VoiceCyan
                    ),
                    modifier = Modifier.testTag("ai_persona_${persona.lowercase().replace(" ", "_")}")
                )
            }
        }

        // Quick-Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QUICK_PROMPTS.forEachIndexed { idx, prompt ->
                FilterChip(
                    selected = false,
                    onClick = { onSendMessage(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("ai_quick_prompt_$idx")
                )
            }
        }

        if (activeShort != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Active Project Context: ${activeShort.title}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CaptionAmber,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Messages History
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$selectedPersona Assistant Ready",
                                style = MaterialTheme.typography.titleMedium,
                                color = VoiceCyan
                            )
                            Text(
                                text = "Tap a quick-prompt chip above or ask anything about hooks, Tamil/English scripts, thumbnail ideas, or monetization angles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (msg.isUser) {
                            StudioViolet.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (msg.isUser) StudioViolet.copy(alpha = 0.6f) else StudioBorder
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (msg.isUser) "You → ${msg.persona}" else msg.persona,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg.isUser) CaptionAmber else VoiceCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = msg.text,
                            fontFamily = scriptFontFamilyFor(msg.text),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary
                        )
                        if (!msg.isUser) {
                            OutlinedButton(
                                onClick = { onSendReplyToScript(msg.text) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("send_ai_reply_to_script_${msg.id}")
                            ) {
                                Icon(Icons.Filled.PostAdd, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send to Script", color = StudioGreen)
                            }
                        }
                    }
                }
            }
        }

        // Composer Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Ask $selectedPersona for hooks, titles, or scripts…") },
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input")
            )
            Button(
                onClick = {
                    val trimmed = draft.trim()
                    if (trimmed.isNotBlank()) {
                        draft = ""
                        onSendMessage(trimmed)
                    }
                },
                enabled = draft.isNotBlank() && !isSending,
                colors = ButtonDefaults.buttonColors(containerColor = VoiceCyan, contentColor = Color(0xFF04141A)),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("ai_chat_send_button")
            ) {
                if (isSending) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF04141A), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
                }
            }
        }
    }
}
