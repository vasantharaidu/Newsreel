package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.CloneServerConfig
import com.example.data.MatchedVoiceSignature
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.VoiceCyan

@Composable
fun MyVoiceMatcherCard(
    signature: MatchedVoiceSignature?,
    useMatchedSignature: Boolean,
    isRecordingSample: Boolean,
    isAnalyzingSample: Boolean,
    isPolishingMicAudio: Boolean,
    hasReadyMicAudio: Boolean,
    amplitude: Float,
    onToggleUseSignature: (Boolean) -> Unit,
    onStartRecordSample: () -> Unit,
    onStopRecordSample: () -> Unit,
    onPickSampleFile: () -> Unit,
    onClearSignature: () -> Unit,
    onPolishRecordedVoiceover: () -> Unit,
    cloneServerConfig: CloneServerConfig,
    isTestingCloneServer: Boolean,
    onSaveCloneServer: (CloneServerConfig) -> Unit,
    onTestCloneServer: (String, String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var consentAccepted by remember(signature) { mutableStateOf(signature != null) }
    var showServerPanel by remember { mutableStateOf(cloneServerConfig.isReady) }
    var serverUrlInput by remember(cloneServerConfig.serverUrl) { mutableStateOf(cloneServerConfig.serverUrl) }
    var serverTokenInput by remember(cloneServerConfig.bearerToken) { mutableStateOf(cloneServerConfig.bearerToken) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            1.dp,
            if (signature != null && useMatchedSignature) VoiceCyan.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = VoiceCyan)
                    Column {
                        Text(
                            text = "My Voice Sample Matcher",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "100% Free • Matches your pitch & pace with zero API keys",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioGreen
                        )
                    }
                }
                if (signature != null) {
                    IconButton(
                        onClick = onClearSignature,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("clear_voice_sample_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove saved voice sample",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "Record a 10–20s sample of your voice to match automated narration toward your tone & speed. (Exact digital voice cloning requires a paid external cloning service — for 100% your real voice free, use Live Mic + Broadcast Polish below.)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Consent check
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = consentAccepted,
                    onCheckedChange = { consentAccepted = it },
                    modifier = Modifier.testTag("voice_sample_consent_checkbox")
                )
                Text(
                    text = "This is my own voice (or I have permission to use it).",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (isRecordingSample) {
                VoiceWaveformVisualizer(
                    amplitude = amplitude,
                    isActive = true,
                    barColor = BroadcastRed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (isRecordingSample) {
                            onStopRecordSample()
                        } else if (!consentAccepted) {
                            onNotify("Please confirm consent before recording a voice sample.")
                        } else {
                            onStartRecordSample()
                        }
                    },
                    enabled = !isAnalyzingSample,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecordingSample) BroadcastRed else VoiceCyan,
                        contentColor = if (isRecordingSample) InkPrimary else StudioObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_voice_sample_button")
                ) {
                    if (isAnalyzingSample) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = StudioObsidian
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Analyzing…")
                    } else {
                        Icon(
                            imageVector = if (isRecordingSample) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRecordingSample) "Stop & Match" else "Record Sample")
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (!consentAccepted) {
                            onNotify("Please confirm consent before uploading a voice sample.")
                        } else {
                            onPickSampleFile()
                        }
                    },
                    enabled = !isAnalyzingSample && !isRecordingSample,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("upload_voice_sample_button")
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload")
                }
            }

            // Saved Voice Signature Card
            if (signature != null) {
                Surface(
                    color = VoiceCyan.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VoiceCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = VoiceCyan, modifier = Modifier.size(18.dp))
                                Text(
                                    text = signature.toneLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = VoiceCyan
                                )
                            }
                            Switch(
                                checked = useMatchedSignature,
                                onCheckedChange = onToggleUseSignature,
                                modifier = Modifier.testTag("use_matched_voice_toggle")
                            )
                        }
                        Text(
                            text = signature.summaryReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary
                        )
                    }
                }
            }

            // Polish Recorded Mic Narration through Broadcast Mix (-14 LUFS, ducked BGM, SFX)
            if (hasReadyMicAudio) {
                OutlinedButton(
                    onClick = onPolishRecordedVoiceover,
                    enabled = !isPolishingMicAudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("polish_mic_broadcast_button")
                ) {
                    if (isPolishingMicAudio) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = CaptionAmber
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Mastering with Ducking & SFX…")
                    } else {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = CaptionAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Polish Active Voiceover with Broadcast Mix", color = CaptionAmber)
                    }
                }
            }
            // Optional Self-Hosted Open-Source AI Voice Clone Server (IndicF5 / XTTS-v2)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = if (cloneServerConfig.isReady) StudioGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (cloneServerConfig.isReady) "Custom Clone Server: ON" else "True AI Clone Server (Optional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (cloneServerConfig.isReady) StudioGreen else InkPrimary
                    )
                }
                TextButton(
                    onClick = { showServerPanel = !showServerPanel },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (showServerPanel) "Hide" else "Connect")
                    Icon(
                        if (showServerPanel) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Toggle custom clone server setup"
                    )
                }
            }

            AnimatedVisibility(visible = showServerPanel) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Connect your own open-source IndicF5 / XTTS-v2 server (starter included in voice_clone_server/) to generate fresh Tamil & English audio in your exact cloned voice — zero paid API fees.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = serverUrlInput,
                        onValueChange = { serverUrlInput = it },
                        label = { Text("HTTPS Server URL") },
                        placeholder = { Text("https://your-space.hf.space") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clone_server_url_input")
                    )
                    OutlinedTextField(
                        value = serverTokenInput,
                        onValueChange = { serverTokenInput = it },
                        label = { Text("Bearer Token (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clone_server_token_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Use Cloned Voice Server",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary
                        )
                        Switch(
                            checked = cloneServerConfig.enabled,
                            onCheckedChange = { enabled ->
                                if (enabled && !consentAccepted) {
                                    onNotify("Confirm self-consent checkbox above first.")
                                } else {
                                    onSaveCloneServer(
                                        cloneServerConfig.copy(
                                            serverUrl = serverUrlInput.trim().trimEnd('/'),
                                            bearerToken = serverTokenInput.trim(),
                                            enabled = enabled
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("clone_server_enable_toggle")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onTestCloneServer(serverUrlInput, serverTokenInput)
                            },
                            enabled = !isTestingCloneServer,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_clone_server_button")
                        ) {
                            if (isTestingCloneServer) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Testing…")
                            } else {
                                Text("Test & Save")
                            }
                        }
                    }
                    if (cloneServerConfig.lastStatus.isNotBlank()) {
                        Text(
                            text = cloneServerConfig.lastStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cloneServerConfig.lastStatus.startsWith("Connected")) StudioGreen else CaptionAmber
                        )
                    }
                }
            }
        }
    }
}
