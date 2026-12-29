package com.example.ui.components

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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var consentAccepted by remember(signature) { mutableStateOf(signature != null) }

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
        }
    }
}
