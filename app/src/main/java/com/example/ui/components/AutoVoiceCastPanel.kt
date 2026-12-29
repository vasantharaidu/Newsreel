package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BroadcastAudioMixer
import com.example.data.BroadcastMixConfig
import com.example.data.BroadcastMixResult
import com.example.data.CharacterCastAssignment
import com.example.data.ComedySkitPack
import com.example.data.ComedySkitPacks
import com.example.data.EngineAvailabilityStatus
import com.example.data.NeuralVoiceCatalog
import com.example.data.NeuralVoiceOption
import com.example.data.ScriptVoiceAnalysis
import com.example.data.StitchedAudioResult
import com.example.data.VoiceProviderEngine
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor
import java.util.Locale

@Composable
fun AutoVoiceCastPanel(
    category: String,
    engineStatus: EngineAvailabilityStatus,
    autoCastEnabled: Boolean,
    analysis: ScriptVoiceAnalysis,
    customSkitText: String,
    useCustomSkit: Boolean,
    dialoguePace: Float,
    turnPauseMs: Int,
    mixConfig: BroadcastMixConfig,
    isPreviewingVoiceId: String?,
    isRenderingMaster: Boolean,
    renderProgress: Float,
    renderStatusText: String,
    lastResult: StitchedAudioResult?,
    lastMixResult: BroadcastMixResult?,
    onToggleAutoCast: (Boolean) -> Unit,
    onOverrideSpeakerVoice: (String, NeuralVoiceOption) -> Unit,
    onPreviewVoice: (CharacterCastAssignment) -> Unit,
    onUseCustomSkitChange: (Boolean) -> Unit,
    onCustomSkitTextChange: (String) -> Unit,
    onLoadSampleSkit: () -> Unit,
    onApplyComedyPack: (ComedySkitPack) -> Unit,
    onDialoguePaceChange: (Float) -> Unit,
    onTurnPauseMsChange: (Int) -> Unit,
    onMixConfigChange: (BroadcastMixConfig) -> Unit,
    onRenderMasterBroadcast: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showNormalizationPreview by remember { mutableStateOf(false) }
    var showSkitEditor by remember { mutableStateOf(false) }

    val activeEngineColor = when (engineStatus.activeEngine) {
        VoiceProviderEngine.CUSTOM_CLONE_SERVER -> VoiceCyan
        VoiceProviderEngine.SARVAM_AI -> StudioGreen
        VoiceProviderEngine.ELEVENLABS -> VoiceCyan
        VoiceProviderEngine.GEMINI_AUDIO -> CaptionAmber
        VoiceProviderEngine.ON_DEVICE_NEURAL -> MaterialTheme.colorScheme.secondary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, activeEngineColor.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Engine Badge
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
                    Icon(
                        imageVector = if (analysis.isMultiSpeaker) Icons.Filled.Groups else Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = activeEngineColor
                    )
                    Column {
                        Text(
                            text = if (analysis.isMultiSpeaker) "Multi-Character Cast & Sync" else "Auto-Voice Broadcast Engine",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = engineStatus.summaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = activeEngineColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = VoiceCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = analysis.languageMix.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = VoiceCyan,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Zero-key ready status pill (Sarvam/ElevenLabs are purely optional upgrades)
            if (!engineStatus.sarvamConfigured && !engineStatus.elevenLabsConfigured) {
                Surface(
                    color = StudioGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioGreen.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No API keys needed — works free with built-in Gemini Expressive TTS & On-Device Tamil/English voices.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            // Auto-Select / Auto-Cast toggle row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (analysis.isMultiSpeaker) "Auto-Cast Characters" else "Auto-Select Anchor Voice",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = if (analysis.isMultiSpeaker) {
                            "${analysis.characterCast.size} distinct speaker(s) detected • no repeat voices"
                        } else {
                            "Routes Tamil, Tanglish & English by news category"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoCastEnabled,
                    onCheckedChange = onToggleAutoCast,
                    modifier = Modifier.testTag("auto_cast_toggle")
                )
            }

            // Ready-made Copyright-Safe Comedy & Viral Skit Packs
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Funny Skit & Layout Packs (Copyright-Safe)",
                    style = MaterialTheme.typography.labelLarge,
                    color = CaptionAmber
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComedySkitPacks.packs.forEach { pack ->
                        Surface(
                            onClick = {
                                onApplyComedyPack(pack)
                                showSkitEditor = true
                            },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(pack.accentColor.hex).copy(alpha = 0.55f)),
                            modifier = Modifier
                                .width(156.dp)
                                .testTag("comedy_pack_${pack.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${pack.emoji} ${pack.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pack.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pack.badgeText} • Safe",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Quick Multi-Character Skit Mode button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        onLoadSampleSkit()
                        showSkitEditor = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("load_tanglish_skit_button")
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Try Tea-Shop Skit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(
                    onClick = { showSkitEditor = !showSkitEditor },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (useCustomSkit) "Edit Skit" else "Custom Skit")
                    Icon(
                        imageVector = if (showSkitEditor) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Toggle custom skit script editor"
                    )
                }
            }

            AnimatedVisibility(visible = showSkitEditor) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customSkitText,
                        onValueChange = {
                            onCustomSkitTextChange(it)
                            if (!useCustomSkit && it.isNotBlank()) onUseCustomSkitChange(true)
                        },
                        label = { Text("Dialogue Script (Master:, Buyer 1:, Buyer 2:)") },
                        placeholder = { Text("Master: Vanakkam bhai!\nBuyer 1: One SP tea master!") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_skit_script_input")
                    )
                    if (useCustomSkit) {
                        TextButton(
                            onClick = { onUseCustomSkitChange(false) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Switch back to active Short script", color = VoiceCyan)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Character Cast Rows / Single Anchor Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                analysis.characterCast.forEach { assignment ->
                    CharacterCastRow(
                        assignment = assignment,
                        isPreviewing = isPreviewingVoiceId == assignment.assignedVoice.id,
                        onPreview = { onPreviewVoice(assignment) },
                        onOverrideVoice = { voice ->
                            onOverrideSpeakerVoice(assignment.normalizedKey, voice)
                        }
                    )
                }
            }

            // Expandable Tanglish & Broadcast Normalization preview
            if (analysis.lines.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pre-Processor (${analysis.normalizedPreviewCount} normalizations)",
                        style = MaterialTheme.typography.labelMedium,
                        color = VoiceCyan
                    )
                    TextButton(
                        onClick = { showNormalizationPreview = !showNormalizationPreview },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (showNormalizationPreview) "Hide" else "Inspect")
                        Icon(
                            if (showNormalizationPreview) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Inspect normalized script"
                        )
                    }
                }
                AnimatedVisibility(visible = showNormalizationPreview) {
                    Surface(
                        color = StudioObsidian,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            analysis.lines.take(5).forEach { line ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${line.speaker} • ${line.emotionCue.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CaptionAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = line.processedText,
                                        fontFamily = scriptFontFamilyFor(line.processedText),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkPrimary
                                    )
                                    if (line.appliedRules.isNotEmpty()) {
                                        Text(
                                            text = "Applied: ${line.appliedRules.joinToString(" · ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Humanizing Pacing & Turn Pause sliders
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Pace: ${String.format(Locale.US, "%.2f", dialoguePace)}x  •  Turn Pause: ${turnPauseMs}ms",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = dialoguePace,
                    onValueChange = onDialoguePaceChange,
                    valueRange = 0.94f..1.18f
                )
                Slider(
                    value = turnPauseMs.toFloat(),
                    onValueChange = { onTurnPauseMsChange(it.toInt()) },
                    valueRange = 200f..450f
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 5. Broadcast Mix & Auto-Ducking SFX Panel
            BroadcastMixCard(
                category = category,
                config = mixConfig,
                onConfigChange = onMixConfigChange
            )

            // Primary Render Button
            Button(
                onClick = onRenderMasterBroadcast,
                enabled = !isRenderingMaster,
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeEngineColor,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("render_broadcast_master_button")
            ) {
                if (isRenderingMaster) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = StudioObsidian,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = renderStatusText.ifBlank { "Rendering Broadcast Master…" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Render Voiceover + Mix + Synced SRT")
                }
            }

            if (isRenderingMaster) {
                LinearProgressIndicator(
                    progress = { renderProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            }

            // Export Summary + SRT / JSON Share
            if (lastResult != null) {
                Surface(
                    color = StudioGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StudioGreen.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val mixBadge = lastMixResult?.let {
                            " • ${String.format(Locale.US, "%.1f", it.measuredLufs)} LUFS • ${it.sfxCueCount} SFX"
                        }.orEmpty()
                        Text(
                            text = "Master Track Ready (${lastResult.totalDurationMs / 1000}s)$mixBadge",
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioGreen
                        )
                        Text(
                            text = "${lastResult.usedProviderSummary} • ${lastResult.lineTimings.size} lines • ${lastResult.wordTimings.size} word timings synced to captions",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Synced Captions (SRT)")
                                        putExtra(Intent.EXTRA_TEXT, lastResult.srtContent)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share SRT Captions"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_srt_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share SRT")
                            }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Word Timestamps JSON", lastResult.jsonContent))
                                    onNotify("Copied word-level JSON timestamps!")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_json_timestamps_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy JSON")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterCastRow(
    assignment: CharacterCastAssignment,
    isPreviewing: Boolean,
    onPreview: () -> Unit,
    onOverrideVoice: (NeuralVoiceOption) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val speakerColor = Color(assignment.colorHex)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, speakerColor.copy(alpha = 0.4f)),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(speakerColor)
                    )
                    Text(
                        text = assignment.speakerName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = speakerColor
                    )
                    Surface(
                        color = speakerColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = assignment.primaryEmotion.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onPreview,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("preview_voice_${assignment.normalizedKey}")
                ) {
                    if (isPreviewing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = speakerColor
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Preview 3-second sample for ${assignment.speakerName}",
                            tint = speakerColor
                        )
                    }
                }
            }

            Text(
                text = assignment.reason,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box {
                OutlinedButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("voice_dropdown_${assignment.normalizedKey}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${assignment.assignedVoice.displayName} • ${assignment.assignedVoice.toneTag}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ExpandMore, contentDescription = "Change voice")
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    NeuralVoiceCatalog.voices.forEach { voice ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "${voice.displayName} (${voice.gender.label}, ${voice.ageFeel.label})",
                                        fontWeight = if (voice.id == assignment.assignedVoice.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = voice.bestFor,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onOverrideVoice(voice)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastMixCard(
    category: String,
    config: BroadcastMixConfig,
    onConfigChange: (BroadcastMixConfig) -> Unit
) {
    val bgmLabel = remember(category) { BroadcastAudioMixer.recommendBgmLabelForCategory(category) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (config.broadcastMixEnabled) BroadcastRed.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    Icon(Icons.Filled.Tune, contentDescription = null, tint = BroadcastRed)
                    Column {
                        Text(
                            text = "Broadcast Mix & Auto-Ducking",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "$bgmLabel • -14 LUFS / -1.0 dBTP",
                            style = MaterialTheme.typography.labelSmall,
                            color = CaptionAmber
                        )
                    }
                }
                Switch(
                    checked = config.broadcastMixEnabled,
                    onCheckedChange = { onConfigChange(config.copy(broadcastMixEnabled = it)) },
                    modifier = Modifier.testTag("broadcast_mix_toggle")
                )
            }

            AnimatedVisibility(visible = config.broadcastMixEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Music Level: ${(config.musicLevel * 100).toInt()}% (swells -6 to -9 dB in pauses)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = config.musicLevel,
                        onValueChange = { onConfigChange(config.copy(musicLevel = it)) },
                        valueRange = 0f..1f
                    )

                    Text(
                        text = "SFX Level: ${(config.sfxLevel * 100).toInt()}% (hook chime, cuts, stat pop, outro)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = config.sfxLevel,
                        onValueChange = { onConfigChange(config.copy(sfxLevel = it)) },
                        valueRange = 0f..1f
                    )

                    Text(
                        text = "Auto-Ducking: ${(config.duckingStrength * 100).toInt()}% (-18 to -22 dB during speech)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = config.duckingStrength,
                        onValueChange = { onConfigChange(config.copy(duckingStrength = it)) },
                        valueRange = 0.2f..1f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Vocal EQ Carve (1–3.5 kHz dip on BGM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary
                        )
                        Switch(
                            checked = config.eqCarveEnabled,
                            onCheckedChange = { onConfigChange(config.copy(eqCarveEnabled = it)) },
                            modifier = Modifier.testTag("eq_carve_toggle")
                        )
                    }
                }
            }
        }
    }
}
