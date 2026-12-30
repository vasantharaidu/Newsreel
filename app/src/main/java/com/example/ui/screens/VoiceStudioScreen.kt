package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AutoVoiceRouter
import com.example.data.BroadcastMixConfig
import com.example.data.BroadcastMixResult
import com.example.data.CharacterCastAssignment
import com.example.data.CloneServerConfig
import com.example.data.ComedySkitPack
import com.example.data.EngineAvailabilityStatus
import com.example.data.MatchedVoiceSignature
import com.example.data.NeuralVoiceOption
import com.example.data.ShortProject
import com.example.data.StitchedAudioResult
import com.example.ui.components.AutoVoiceCastPanel
import com.example.ui.components.MyVoiceMatcherCard
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor
import java.util.Locale

private data class FreeVoicePreset(
    val label: String,
    val pitch: Float,
    val rate: Float
)

private val FREE_VOICE_PRESETS = listOf(
    FreeVoicePreset("News Anchor", 0.98f, 0.96f),
    FreeVoicePreset("Prime Newsroom", 0.93f, 0.95f),
    FreeVoicePreset("Deep Breaking", 0.86f, 0.94f),
    FreeVoicePreset("Fast Shorts", 1.04f, 1.12f),
    FreeVoicePreset("Warm Digest", 0.97f, 0.95f)
)

@Composable
fun VoiceStudioScreen(
    activeShort: ShortProject?,
    isRecording: Boolean,
    isGeneratingFreeTts: Boolean,
    amplitude: Float,
    engineStatus: EngineAvailabilityStatus,
    autoCastEnabled: Boolean,
    voiceOverridesBySpeaker: Map<String, NeuralVoiceOption>,
    customSkitText: String,
    useCustomSkit: Boolean,
    dialoguePace: Float,
    turnPauseMs: Int,
    mixConfig: BroadcastMixConfig,
    isPreviewingVoiceId: String?,
    isRenderingMaster: Boolean,
    renderProgress: Float,
    renderStatusText: String,
    lastStitchedResult: StitchedAudioResult?,
    lastMixResult: BroadcastMixResult?,
    onToggleAutoCast: (Boolean) -> Unit,
    onOverrideSpeakerVoice: (String, NeuralVoiceOption) -> Unit,
    onPreviewCastVoice: (ShortProject, CharacterCastAssignment) -> Unit,
    onUseCustomSkitChange: (Boolean) -> Unit,
    onCustomSkitTextChange: (String) -> Unit,
    onLoadSampleSkit: () -> Unit,
    onApplyComedyPack: (ShortProject, ComedySkitPack) -> Unit,
    onDialoguePaceChange: (Float) -> Unit,
    onTurnPauseMsChange: (Int) -> Unit,
    onMixConfigChange: (BroadcastMixConfig) -> Unit,
    onRenderMasterBroadcast: (ShortProject) -> Unit,
    voiceSignature: MatchedVoiceSignature?,
    useMatchedVoiceSignature: Boolean,
    isRecordingMatcherSample: Boolean,
    isAnalyzingSample: Boolean,
    isPolishingMicAudio: Boolean,
    onToggleUseMatchedSignature: (Boolean) -> Unit,
    onStartMatcherRecord: () -> Unit,
    onStopMatcherRecord: () -> Unit,
    onImportMatcherSample: (Uri) -> Unit,
    onClearVoiceSignature: () -> Unit,
    onPolishMicAudio: (ShortProject) -> Unit,
    cloneServerConfig: CloneServerConfig,
    isTestingCloneServer: Boolean,
    onSaveCloneServer: (CloneServerConfig) -> Unit,
    onTestCloneServer: (String, String) -> Unit,
    onGenerateFreeVoiceover: (ShortProject, Float, Float) -> Unit,
    onImportVoiceoverAudio: (String, Uri) -> Unit,
    onStartShortRecording: (String) -> Unit,
    onStopShortRecording: (String) -> Unit,
    onPreviewShortVoice: (ShortProject) -> Unit,
    isRegeneratingLineIdx: Int? = null,
    onRegenerateSentenceLine: (ShortProject, Int, String, Float, Int) -> Unit = { _, _, _, _, _ -> },
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var voiceModeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = AI Voice, 1 = Record Mic, 2 = Clone & File
    var freePitch by remember { mutableFloatStateOf(0.98f) }
    var freeRate by remember { mutableFloatStateOf(0.96f) }
    var selectedPresetLabel by remember { mutableStateOf("News Anchor") }
    var showMultiSpeakerCast by remember { mutableStateOf(false) }
    var showSentenceFixer by remember { mutableStateOf(false) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && activeShort != null) {
            onImportVoiceoverAudio(activeShort.id, uri)
        }
    }

    val samplePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportMatcherSample(uri)
    }

    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingAction?.invoke()
        } else {
            onNotify("Microphone permission is needed to record your own voiceover.")
        }
        pendingAction = null
    }

    fun runWithMicPermission(action: () -> Unit) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) action() else {
            pendingAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StudioSectionHeader(
                title = "Voiceover Studio",
                subtitle = "100% Free • Choose AI Voice, Record Your Own, or Import Audio"
            )
        }

        if (activeShort == null) {
            item {
                StudioEmptyState(
                    icon = Icons.Filled.Mic,
                    title = "Select or generate a video",
                    subtitle = "Head to Discover to pick a story, then add your voiceover here."
                )
            }
            return@LazyColumn
        }

        // Ready Voice Status Strip
        if (activeShort.localVoiceoverReady) {
            item {
                Surface(
                    color = StudioGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StudioGreen)
                            Column {
                                Text(
                                    text = "Voiceover Ready (${activeShort.audioDurationMs / 1000}s)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StudioGreen
                                )
                                Text(
                                    text = activeShort.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onPreviewShortVoice(activeShort) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("play_ready_voiceover_button")
                        ) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Play voiceover")
                        }
                    }
                }
            }
        }

        // 3-Way Focused Voice Mode Selector
        item {
            val modes = listOf("AI Voice", "Record Mic", "Clone & File")
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_mode_selector")
            ) {
                modes.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = voiceModeTab == idx,
                        onClick = { voiceModeTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                        modifier = Modifier.testTag("voice_tab_${idx}")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        // MODE 0: AI VOICE (1-Tap Instant Voiceover + Expandable Cast & Sentence Fixer)
        if (voiceModeTab == 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = StudioGreen)
                                Text(
                                    text = "Instant ${activeShort.languageEnum.label} Voice",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                            }
                            Surface(
                                color = StudioGreen.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text(
                                    text = "OFFLINE • FREE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StudioGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FREE_VOICE_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = selectedPresetLabel == preset.label,
                                    onClick = {
                                        selectedPresetLabel = preset.label
                                        freePitch = preset.pitch
                                        freeRate = preset.rate
                                    },
                                    label = { Text(preset.label) }
                                )
                            }
                        }

                        Text(
                            text = "Tone: ${String.format(Locale.US, "%.2f", freePitch)}x  •  Speed: ${String.format(Locale.US, "%.2f", freeRate)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = freePitch,
                            onValueChange = {
                                selectedPresetLabel = "Custom"
                                freePitch = it
                            },
                            valueRange = 0.7f..1.35f
                        )
                        Slider(
                            value = freeRate,
                            onValueChange = {
                                selectedPresetLabel = "Custom"
                                freeRate = it
                            },
                            valueRange = 0.75f..1.35f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onGenerateFreeVoiceover(activeShort, freePitch, freeRate) },
                                enabled = !isGeneratingFreeTts,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioGreen,
                                    contentColor = Color(0xFF06150E)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("generate_free_tts_button")
                            ) {
                                if (isGeneratingFreeTts) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color(0xFF06150E),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generating Audio…")
                                } else {
                                    Icon(Icons.Filled.GraphicEq, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Generate Voiceover")
                                }
                            }

                            OutlinedButton(
                                onClick = { onPreviewShortVoice(activeShort) },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("preview_free_tts_button")
                            ) {
                                Icon(Icons.Filled.VolumeUp, contentDescription = "Preview voiceover")
                            }
                        }
                    }
                }
            }

            // Expandable Multi-Speaker Cast & Expressive Mix
            item {
                val activeScript = if (useCustomSkit && customSkitText.isNotBlank()) {
                    customSkitText
                } else {
                    activeShort.fullNarrationScript
                }
                val voiceAnalysis = remember(
                    activeScript,
                    activeShort.category,
                    voiceOverridesBySpeaker,
                    turnPauseMs
                ) {
                    AutoVoiceRouter.analyzeScript(
                        scriptText = activeScript,
                        category = activeShort.category,
                        overridesBySpeaker = voiceOverridesBySpeaker,
                        defaultPauseMs = turnPauseMs
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showMultiSpeakerCast = !showMultiSpeakerCast },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Multi-Speaker Cast & Studio Mix", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Expressive dialogue, auto-casting & comedy skit packs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                imageVector = if (showMultiSpeakerCast) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showMultiSpeakerCast) "Collapse multi-speaker studio" else "Expand multi-speaker studio",
                                tint = CaptionAmber
                            )
                        }

                        AnimatedVisibility(visible = showMultiSpeakerCast) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                AutoVoiceCastPanel(
                                    category = activeShort.category,
                                    engineStatus = engineStatus,
                                    autoCastEnabled = autoCastEnabled,
                                    analysis = voiceAnalysis,
                                    customSkitText = customSkitText,
                                    useCustomSkit = useCustomSkit,
                                    dialoguePace = dialoguePace,
                                    turnPauseMs = turnPauseMs,
                                    mixConfig = mixConfig,
                                    isPreviewingVoiceId = isPreviewingVoiceId,
                                    isRenderingMaster = isRenderingMaster,
                                    renderProgress = renderProgress,
                                    renderStatusText = renderStatusText,
                                    lastResult = lastStitchedResult,
                                    lastMixResult = lastMixResult,
                                    onToggleAutoCast = onToggleAutoCast,
                                    onOverrideSpeakerVoice = onOverrideSpeakerVoice,
                                    onPreviewVoice = { assignment -> onPreviewCastVoice(activeShort, assignment) },
                                    onUseCustomSkitChange = onUseCustomSkitChange,
                                    onCustomSkitTextChange = onCustomSkitTextChange,
                                    onLoadSampleSkit = onLoadSampleSkit,
                                    onApplyComedyPack = { pack -> onApplyComedyPack(activeShort, pack) },
                                    onDialoguePaceChange = onDialoguePaceChange,
                                    onTurnPauseMsChange = onTurnPauseMsChange,
                                    onMixConfigChange = onMixConfigChange,
                                    onRenderMasterBroadcast = { onRenderMasterBroadcast(activeShort) },
                                    onNotify = onNotify
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Single-Sentence Fixer
            item {
                val rawLines = remember(activeShort.id, activeShort.fullNarrationScript) {
                    activeShort.fullNarrationScript
                        .split(Regex("(?<=[.!?।\\n])\\s+|\\n+"))
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .take(20)
                }
                var sentencePauseMs by remember { mutableIntStateOf(350) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showSentenceFixer = !showSentenceFixer },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Fix Pronunciation Line by Line", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Edit & re-generate any single sentence (${rawLines.size} lines)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                imageVector = if (showSentenceFixer) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showSentenceFixer) "Hide sentence editor" else "Show sentence editor",
                                tint = CaptionAmber
                            )
                        }

                        AnimatedVisibility(visible = showSentenceFixer) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Pause Between Sentences: ${sentencePauseMs}ms",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(200, 350, 500).forEach { ms ->
                                        FilterChip(
                                            selected = sentencePauseMs == ms,
                                            onClick = { sentencePauseMs = ms },
                                            label = { Text("${ms}ms Pause") }
                                        )
                                    }
                                }

                                rawLines.forEachIndexed { idx, originalLine ->
                                    var lineDraft by remember(activeShort.id, idx, originalLine) {
                                        mutableStateOf(originalLine)
                                    }
                                    val isLineLoading = isRegeneratingLineIdx == idx
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = lineDraft,
                                            onValueChange = { lineDraft = it },
                                            label = { Text("Line ${idx + 1}") },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(lineDraft)),
                                            minLines = 1,
                                            maxLines = 3,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = {
                                                onRegenerateSentenceLine(activeShort, idx, lineDraft, dialoguePace, sentencePauseMs)
                                            },
                                            enabled = isRegeneratingLineIdx == null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("regen_line_button_$idx")
                                        ) {
                                            if (isLineLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text("Regenerating Line ${idx + 1}…")
                                            } else {
                                                Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Regen Line ${idx + 1}")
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

        // MODE 1: RECORD MIC TELEPROMPTER
        if (voiceModeTab == 1) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Teleprompter Script", style = MaterialTheme.typography.titleMedium, color = CaptionAmber)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activeShort.fullNarrationScript,
                                fontFamily = scriptFontFamilyFor(activeShort.fullNarrationScript),
                                style = MaterialTheme.typography.bodyLarge,
                                color = InkPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        VoiceWaveformVisualizer(
                            amplitude = amplitude,
                            isActive = isRecording,
                            barColor = if (isRecording) BroadcastRed else VoiceCyan,
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                        )

                        Button(
                            onClick = {
                                if (isRecording) {
                                    onStopShortRecording(activeShort.id)
                                } else {
                                    runWithMicPermission {
                                        onStartShortRecording("short_vo_${activeShort.id}_${System.currentTimeMillis()}.m4a")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("record_short_voiceover_button")
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRecording) "Stop & Save Recording" else "Start Recording My Voice")
                        }

                        if (activeShort.localVoiceoverReady) {
                            OutlinedButton(
                                onClick = { onPolishMicAudio(activeShort) },
                                enabled = !isPolishingMicAudio,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                if (isPolishingMicAudio) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Polishing Audio…")
                                } else {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = CaptionAmber)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enhance & Balance Recorded Voice")
                                }
                            }
                        }
                    }
                }
            }
        }

        // MODE 2: CLONE & AUDIO FILE IMPORT
        if (voiceModeTab == 2) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Use Existing Voice Audio File", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            text = "Pick an MP3, WAV, or M4A recording from your phone to attach as the narration track.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("import_voiceover_audio_button")
                        ) {
                            Icon(Icons.Filled.AudioFile, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Import Audio File")
                        }
                    }
                }
            }

            item {
                MyVoiceMatcherCard(
                    signature = voiceSignature,
                    useMatchedSignature = useMatchedVoiceSignature,
                    isRecordingSample = isRecordingMatcherSample,
                    isAnalyzingSample = isAnalyzingSample,
                    isPolishingMicAudio = isPolishingMicAudio,
                    hasReadyMicAudio = activeShort.localVoiceoverReady,
                    amplitude = amplitude,
                    onToggleUseSignature = onToggleUseMatchedSignature,
                    onStartRecordSample = {
                        runWithMicPermission { onStartMatcherRecord() }
                    },
                    onStopRecordSample = onStopMatcherRecord,
                    onPickSampleFile = { samplePicker.launch(arrayOf("audio/*")) },
                    onClearSignature = onClearVoiceSignature,
                    onPolishRecordedVoiceover = { onPolishMicAudio(activeShort) },
                    cloneServerConfig = cloneServerConfig,
                    isTestingCloneServer = isTestingCloneServer,
                    onSaveCloneServer = onSaveCloneServer,
                    onTestCloneServer = onTestCloneServer,
                    onNotify = onNotify
                )
            }
        }
    }
}
