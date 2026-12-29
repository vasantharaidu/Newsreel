package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BackgroundPreset
import com.example.data.CaptionAccentColor
import com.example.data.CaptionAnimation
import com.example.data.CaptionFontStyle
import com.example.data.CaptionPosition
import com.example.data.CaptionSegment
import com.example.data.ColorFilterPreset
import com.example.data.MusicTrack
import com.example.data.NewsTemplate
import com.example.data.PresentationSlide
import com.example.data.ProjectWorkspaceData
import com.example.data.SafeRealPhoto
import com.example.data.SceneMotion
import com.example.data.ShortProject
import com.example.data.StoryboardScene
import com.example.data.StructuredEightPartScript
import com.example.data.TransitionStyle
import com.example.data.UiState
import com.example.data.VideoEditConfig
import com.example.data.VideoLayoutStyle
import com.example.data.YouTubeFormat
import coil.compose.AsyncImage
import com.example.ui.components.EightPartScriptEditorSection
import com.example.ui.components.ImportedVideoSection
import com.example.ui.components.PresentationSlidesSection
import com.example.ui.components.ProTimelineEditor
import com.example.ui.components.StoryboardDirectorSection
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.VideoFramePreview
import com.example.ui.components.presetDrawableRes
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor
import kotlinx.coroutines.delay

private enum class StudioMode(val label: String) {
    QUICK("Quick Mode"),
    PRO("Pro Studio")
}

private data class EditorSnapshot(
    val config: VideoEditConfig,
    val captions: List<CaptionSegment>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortEditorScreen(
    activeShort: ShortProject?,
    workspace: ProjectWorkspaceData,
    channelHandle: String,
    isPreviewingMusic: Boolean,
    safePhotosState: UiState<List<SafeRealPhoto>>,
    isApplyingSafePhoto: Boolean,
    isGeneratingStoryboard: Boolean,
    isAnalyzingVideo: Boolean,
    onUpdateEditConfig: (String, VideoEditConfig) -> Unit,
    onSaveContent: (
        shortId: String,
        hook: String,
        scriptBody: String,
        cta: String,
        youtubeTitle: String,
        thumbnailHook: String,
        preset: BackgroundPreset,
        captions: List<CaptionSegment>
    ) -> Unit,
    onUpdateCaptionStyling: (String, CaptionPosition, CaptionFontStyle) -> Unit,
    onSaveEightPartScript: (ShortProject, StructuredEightPartScript) -> Unit,
    onSaveVersionSnapshot: (ShortProject, String) -> Unit,
    onGenerateStoryboard: (ShortProject) -> Unit,
    onApproveStoryboard: (String, Boolean) -> Unit,
    onUpdateStoryboardScene: (String, StoryboardScene) -> Unit,
    onUpsertSlide: (String, PresentationSlide) -> Unit,
    onDeleteSlide: (String, String) -> Unit,
    onImportUserVideo: (String, Uri) -> Unit,
    onUpdateImportedVideoEdits: (String, Long, Long, Int, String) -> Unit,
    onAnalyzeImportedVideo: (ShortProject) -> Unit,
    onToggleMusicPreview: (MusicTrack, Float) -> Unit,
    onImportCustomMusic: (String, VideoEditConfig, android.net.Uri) -> Unit,
    onImportCustomImage: (String, VideoEditConfig, android.net.Uri) -> Unit,
    onSearchSafePhotos: (String) -> Unit,
    onApplySafePhoto: (ShortProject, VideoEditConfig, SafeRealPhoto) -> Unit,
    isBuildingSlideshow: Boolean,
    onAutoBuildSlideshow: (ShortProject, VideoEditConfig) -> Unit,
    onAddPhotoToSlideshow: (ShortProject, VideoEditConfig, SafeRealPhoto) -> Unit,
    onRemoveSlideshowImage: (String, VideoEditConfig, String) -> Unit,
    onApplyBrandKit: (String, VideoEditConfig) -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onOpenExportHub: () -> Unit
) {
    if (activeShort == null) {
        StudioEmptyState(
            icon = Icons.Filled.ViewQuilt,
            title = "Select or generate a Short",
            subtitle = "Pick a Tamil or English news headline on the News Desk tab to launch the full video editor with layouts, music, and animations.",
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    var studioMode by remember { mutableStateOf(StudioMode.QUICK) }
    var previewFormat by remember(activeShort.id) {
        mutableStateOf(if (activeShort.isWidescreenVideo) YouTubeFormat.LANDSCAPE_16_9 else YouTubeFormat.SHORTS_9_16)
    }
    var isPlaying by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0.0f) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var timelineZoom by remember { mutableFloatStateOf(1.0f) }

    var editConfig by remember(activeShort.id) { mutableStateOf(activeShort.editConfig) }
    var lastSyncedConfig by remember(activeShort.id) { mutableStateOf(activeShort.editConfig) }
    var hasLocalPendingConfig by remember(activeShort.id) { mutableStateOf(false) }

    LaunchedEffect(activeShort.id, activeShort.editConfig) {
        if (!hasLocalPendingConfig && activeShort.editConfig != editConfig) {
            editConfig = activeShort.editConfig
            lastSyncedConfig = activeShort.editConfig
        }
    }

    LaunchedEffect(activeShort.id, editConfig, hasLocalPendingConfig) {
        if (hasLocalPendingConfig && editConfig != lastSyncedConfig) {
            delay(350L)
            lastSyncedConfig = editConfig
            hasLocalPendingConfig = false
            onUpdateEditConfig(activeShort.id, editConfig)
        }
    }

    var hook by remember(activeShort.id) { mutableStateOf(activeShort.hook) }
    var scriptBody by remember(activeShort.id) { mutableStateOf(activeShort.scriptBody) }
    var cta by remember(activeShort.id) { mutableStateOf(activeShort.cta) }
    var youtubeTitle by remember(activeShort.id) { mutableStateOf(activeShort.youtubeTitle) }
    var thumbnailHook by remember(activeShort.id) { mutableStateOf(activeShort.thumbnailHook) }
    var preset by remember(activeShort.id) { mutableStateOf(activeShort.presetEnum) }
    var captions by remember(activeShort.id) { mutableStateOf(activeShort.captions) }

    var undoStack by remember(activeShort.id) { mutableStateOf<List<EditorSnapshot>>(emptyList()) }
    var redoStack by remember(activeShort.id) { mutableStateOf<List<EditorSnapshot>>(emptyList()) }

    fun pushUndoSnapshot() {
        undoStack = (undoStack + EditorSnapshot(editConfig, captions)).takeLast(20)
        redoStack = emptyList()
    }

    fun applyConfig(next: VideoEditConfig, recordUndo: Boolean = true, immediateSync: Boolean = true) {
        if (recordUndo && next != editConfig) {
            pushUndoSnapshot()
        }
        editConfig = next
        if (immediateSync) {
            hasLocalPendingConfig = false
            lastSyncedConfig = next
            onUpdateEditConfig(activeShort.id, next)
        } else {
            hasLocalPendingConfig = true
        }
    }

    fun applyCaptions(next: List<CaptionSegment>, recordUndo: Boolean = true) {
        if (recordUndo) {
            pushUndoSnapshot()
        }
        captions = next
        onSaveContent(activeShort.id, hook, scriptBody, cta, youtubeTitle, thumbnailHook, preset, next)
    }

    fun performUndo() {
        val last = undoStack.lastOrNull() ?: return
        redoStack = redoStack + EditorSnapshot(editConfig, captions)
        undoStack = undoStack.dropLast(1)
        editConfig = last.config
        lastSyncedConfig = last.config
        hasLocalPendingConfig = false
        captions = last.captions
        onUpdateEditConfig(activeShort.id, last.config)
        onSaveContent(activeShort.id, hook, scriptBody, cta, youtubeTitle, thumbnailHook, preset, last.captions)
    }

    fun performRedo() {
        val next = redoStack.lastOrNull() ?: return
        undoStack = undoStack + EditorSnapshot(editConfig, captions)
        redoStack = redoStack.dropLast(1)
        editConfig = next.config
        lastSyncedConfig = next.config
        hasLocalPendingConfig = false
        captions = next.captions
        onUpdateEditConfig(activeShort.id, next.config)
        onSaveContent(activeShort.id, hook, scriptBody, cta, youtubeTitle, thumbnailHook, preset, next.captions)
    }

    fun applyTemplatePreset(template: NewsTemplate) {
        val mapped = when (template) {
            NewsTemplate.BREAKING_RED_BANNER -> editConfig.copy(
                templatePreset = template.name,
                layoutStyle = VideoLayoutStyle.TICKER_BROADCAST.name,
                captionAccentColor = CaptionAccentColor.AMBER_GOLD.name,
                badgeText = "BREAKING",
                showTickerBar = true,
                showWaveform = true,
                showProgressBar = true
            )
            NewsTemplate.MINIMAL_TECH_DARK -> editConfig.copy(
                templatePreset = template.name,
                layoutStyle = VideoLayoutStyle.MINIMAL_CARD.name,
                captionAccentColor = CaptionAccentColor.NEON_CYAN.name,
                badgeText = "UPDATE",
                showTickerBar = false,
                showWaveform = true,
                showProgressBar = true
            )
            NewsTemplate.SPORTS_PULSE -> editConfig.copy(
                templatePreset = template.name,
                layoutStyle = VideoLayoutStyle.FULL_CINEMATIC.name,
                captionAccentColor = CaptionAccentColor.SIGNAL_RED.name,
                badgeText = "LIVE",
                showTickerBar = true,
                showWaveform = true,
                showProgressBar = true
            )
            NewsTemplate.DAILY_DIGEST_CLEAN -> editConfig.copy(
                templatePreset = template.name,
                layoutStyle = VideoLayoutStyle.SPLIT_HEADLINE.name,
                captionAccentColor = CaptionAccentColor.CLEAN_WHITE.name,
                badgeText = "EXCLUSIVE",
                showTickerBar = true,
                showWaveform = false,
                showProgressBar = true
            )
        }
        applyConfig(mapped)
    }

    fun splitCaptionAtPlayhead() {
        if (captions.isEmpty()) return
        val totalMs = (captions.lastOrNull()?.endMs ?: activeShort.audioDurationMs).coerceAtLeast(4000L)
        val currentMs = (progress * totalMs).toLong()
        val idx = captions.indexOfFirst { currentMs in it.startMs..it.endMs }.takeIf { it >= 0 } ?: (captions.size / 2)
        val seg = captions[idx]
        val words = seg.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val midMs = ((seg.startMs + seg.endMs) / 2L).coerceIn(seg.startMs + 400L, (seg.endMs - 400L).coerceAtLeast(seg.startMs + 400L))
        if (words.size < 2 || seg.endMs - seg.startMs < 1200L) return
        val half = words.size / 2
        val first = seg.copy(endMs = midMs, text = words.take(half).joinToString(" "))
        val second = seg.copy(startMs = midMs, text = words.drop(half).joinToString(" "))
        val updated = captions.toMutableList().apply {
            removeAt(idx)
            add(idx, first)
            add(idx + 1, second)
        }
        applyCaptions(updated)
    }

    fun duplicateLastCaption() {
        val last = captions.lastOrNull() ?: CaptionSegment(0L, 3000L, activeShort.title)
        val dur = (last.endMs - last.startMs).coerceIn(1500L, 8000L)
        val copy = last.copy(startMs = last.endMs, endMs = last.endMs + dur)
        applyCaptions(captions + copy)
    }

    val musicPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCustomMusic(activeShort.id, editConfig, uri)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportCustomImage(activeShort.id, editConfig, uri)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportUserVideo(activeShort.id, uri)
        }
    }

    var viewerQuestionInput by remember(activeShort.id, activeShort.editConfig.viewerQuestion) {
        mutableStateOf(editConfig.viewerQuestion)
    }
    var optionAInput by remember(activeShort.id, activeShort.editConfig.viewerOptionA) {
        mutableStateOf(editConfig.viewerOptionA)
    }
    var optionBInput by remember(activeShort.id, activeShort.editConfig.viewerOptionB) {
        mutableStateOf(editConfig.viewerOptionB)
    }
    var showSafePhotoSheet by remember { mutableStateOf(false) }

    fun openSafePhotoBrowser() {
        val seedQuery = activeShort.category.takeIf { it.isNotBlank() } ?: "India news"
        showSafePhotoSheet = true
        onSearchSafePhotos(seedQuery)
    }

    LaunchedEffect(isPlaying, activeShort.id, editConfig.playbackSpeed) {
        while (isPlaying) {
            val step = (0.015f * editConfig.playbackSpeed.toFloat()).coerceIn(0.006f, 0.036f)
            progress = (progress + step) % 1.0f
            delay(120L)
        }
    }

    val previewShort = remember(activeShort, hook, scriptBody, cta, thumbnailHook, preset, captions, editConfig) {
        activeShort.copy(
            hook = hook,
            scriptBody = scriptBody,
            cta = cta,
            thumbnailHook = thumbnailHook,
            backgroundPreset = preset.name,
            captions = captions,
            editConfig = editConfig
        )
    }

    val editorTabs = listOf(
        "Layout" to Icons.Filled.ViewQuilt,
        "Motion" to Icons.Filled.Animation,
        "Style" to Icons.Filled.Palette,
        "Audio" to Icons.Filled.Tune,
        "Script" to Icons.Filled.Edit,
        "Storyboard" to Icons.Filled.Movie,
        "Slides" to Icons.Filled.ViewCarousel,
        "8-Part" to Icons.Filled.Description,
        "Video" to Icons.Filled.VideoLibrary
    )

    val badgeOptions = listOf("BREAKING", "LIVE", "EXCLUSIVE", "UPDATE", "")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            // Top Studio Mode Switcher: Quick Mode (Canva-style) vs Pro Studio Mode (Timeline)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_mode_switcher")
            ) {
                StudioMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = studioMode == mode,
                        onClick = { studioMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = StudioMode.entries.size),
                        modifier = Modifier.testTag("studio_mode_${mode.name.lowercase()}")
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item {
            // Format Ratio Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.AspectRatio, contentDescription = null, tint = CaptionAmber, modifier = Modifier.size(18.dp))
                YouTubeFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = previewFormat == fmt,
                        onClick = { previewFormat = fmt },
                        label = { Text("${fmt.ratioLabel} ${fmt.displayName.substringAfter(" ")}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.testTag("preview_format_${fmt.ratioLabel}")
                    )
                }
            }
        }

        item {
            // Interactive Live Preview Canvas
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                VideoFramePreview(
                    short = previewShort,
                    format = previewFormat,
                    channelHandle = channelHandle,
                    isPlaying = isPlaying,
                    previewProgress = progress,
                    workspace = workspace,
                    modifier = if (previewFormat == YouTubeFormat.LANDSCAPE_16_9) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .heightIn(max = 310.dp)
                            .fillMaxWidth(if (previewFormat == YouTubeFormat.SHORTS_9_16) 0.56f else 0.72f)
                    }
                )
            }
        }

        item {
            // Playback Transport Bar & Timeline Scrub
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier.testTag("editor_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                            tint = InkPrimary
                        )
                    }
                    Slider(
                        value = progress,
                        onValueChange = {
                            isPlaying = false
                            progress = it
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(progress * (previewShort.audioDurationMs / 1000f)).toInt()}s / ${previewShort.audioDurationMs / 1000}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoiceCyan,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }

        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val formatLabel = when {
                            activeShort.isFullVideo -> "FULL VIDEO (8m+)"
                            activeShort.isNewsline -> "NEWSLINE (4–6m)"
                            else -> "SHORT (1m+)"
                        }
                        Text(
                            text = "$formatLabel • ${activeShort.wordCount} words • ${activeShort.estimatedMinutesLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = CaptionAmber
                        )
                        val srcLabel = activeShort.sourceName.ifBlank { "Custom News Desk" }
                        val authorPart = if (activeShort.sourceAuthor.isNotBlank()) " • By ${activeShort.sourceAuthor}" else ""
                        val timePart = if (activeShort.sourcePublishedLabel.isNotBlank()) " • ${activeShort.sourcePublishedLabel}" else ""
                        Text(
                            text = "Source: $srcLabel$authorPart$timePart",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            maxLines = 2
                        )
                        if (activeShort.sourceImageCredit.isNotBlank()) {
                            Text(
                                text = "Image credit: ${activeShort.sourceImageCredit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VoiceCyan,
                                maxLines = 1
                            )
                        }
                    }
                    if (activeShort.sourceUrl.startsWith("https://")) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activeShort.sourceUrl)))
                                }
                            },
                            modifier = Modifier.testTag("editor_open_source_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Read original article",
                                tint = VoiceCyan
                            )
                        }
                    }
                }
            }
        }

        if (studioMode == StudioMode.QUICK) {
            item {
                // Canva-Style 1-Click News Templates
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("1-Click News Templates", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NewsTemplate.entries.forEach { tpl ->
                                val selected = editConfig.templateEnum == tpl
                                Surface(
                                    color = if (selected) Color(tpl.accentHex).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color(tpl.accentHex) else StudioBorder
                                    ),
                                    modifier = Modifier
                                        .width(156.dp)
                                        .clickable { applyTemplatePreset(tpl) }
                                        .testTag("template_card_${tpl.name.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(tpl.accentHex))
                                        )
                                        Text(
                                            text = tpl.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = tpl.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Text("Broadcast Badge", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            badgeOptions.forEach { badge ->
                                val label = badge.ifBlank { "NONE" }
                                FilterChip(
                                    selected = editConfig.badgeText.equals(badge, ignoreCase = true),
                                    onClick = { applyConfig(editConfig.copy(badgeText = badge)) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("badge_chip_${label.lowercase()}")
                                )
                            }
                        }

                        ToggleRow("9:16 YouTube Shorts Safe Zones", editConfig.showSafeZones) {
                            applyConfig(editConfig.copy(showSafeZones = it))
                        }
                        ToggleRow("Karaoke Word-Highlight Captions", editConfig.karaokeCaptions) {
                            applyConfig(editConfig.copy(karaokeCaptions = it))
                        }
                    }
                }
            }

            item {
                // Visual Gallery + Multi-Scene Slideshow + Zero-Permission Photo Picker Card
                VisualGalleryCard(
                    selectedPreset = preset,
                    customImageFileName = editConfig.customImageFileName,
                    slideshowImages = editConfig.slideshowImageList,
                    slideshowEnabled = editConfig.slideshowEnabled,
                    isBuildingSlideshow = isBuildingSlideshow,
                    onSelectPreset = { p ->
                        preset = p
                        if (editConfig.customImageFileName.isNotBlank() || editConfig.slideshowEnabled) {
                            applyConfig(editConfig.copy(customImageFileName = "", slideshowEnabled = false))
                        }
                        onSaveContent(activeShort.id, hook, scriptBody, cta, youtubeTitle, thumbnailHook, p, captions)
                    },
                    onPickPhoto = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSearchRealFreePhotos = ::openSafePhotoBrowser,
                    onAutoBuildSlideshow = { onAutoBuildSlideshow(activeShort, editConfig) },
                    onToggleSlideshow = { enabled -> applyConfig(editConfig.copy(slideshowEnabled = enabled)) },
                    onRemoveSlideshowImage = { fileName -> onRemoveSlideshowImage(activeShort.id, editConfig, fileName) },
                    onClearCustomPhoto = {
                        applyConfig(editConfig.copy(customImageFileName = ""))
                    },
                    onApplyBrandKit = { onApplyBrandKit(activeShort.id, editConfig) }
                )
            }

            item {
                // Viewer Question & A/B Poll Card
                ViewerQuestionEditorCard(
                    enabled = editConfig.showViewerQuestion,
                    question = viewerQuestionInput,
                    optionA = optionAInput,
                    optionB = optionBInput,
                    onToggleEnabled = { applyConfig(editConfig.copy(showViewerQuestion = it)) },
                    onQuestionChange = { viewerQuestionInput = it },
                    onOptionAChange = { optionAInput = it },
                    onOptionBChange = { optionBInput = it },
                    onApplyQuickQuestion = { q, a, b ->
                        viewerQuestionInput = q
                        optionAInput = a
                        optionBInput = b
                        applyConfig(
                            editConfig.copy(
                                showViewerQuestion = true,
                                viewerQuestion = q,
                                viewerOptionA = a,
                                viewerOptionB = b
                            )
                        )
                    },
                    onSaveQuestion = {
                        applyConfig(
                            editConfig.copy(
                                viewerQuestion = viewerQuestionInput.trim(),
                                viewerOptionA = optionAInput.trim().ifBlank { "YES" },
                                viewerOptionB = optionBInput.trim().ifBlank { "NO" }
                            )
                        )
                    }
                )
            }
        } else {
            item {
                // KineMaster / PowerDirector-Style 6-Track Pro Timeline
                ProTimelineEditor(
                    short = previewShort,
                    progress = progress,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    zoomScale = timelineZoom,
                    onUndo = ::performUndo,
                    onRedo = ::performRedo,
                    onZoomChange = { timelineZoom = it },
                    onSplitAtPlayhead = ::splitCaptionAtPlayhead,
                    onDuplicateLastBeat = ::duplicateLastCaption,
                    onDeleteBeat = { idx ->
                        if (captions.size > 1 && idx in captions.indices) {
                            applyCaptions(captions.toMutableList().also { it.removeAt(idx) })
                        }
                    },
                    onToggleVoiceMute = { applyConfig(editConfig.copy(voiceMuted = !editConfig.voiceMuted)) },
                    onToggleMusicMute = { applyConfig(editConfig.copy(musicMuted = !editConfig.musicMuted)) },
                    onSeek = {
                        isPlaying = false
                        progress = it
                    }
                )
            }
        }

        item {
            // Quick Action Row: Storyboard, Voiceover & Export
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (studioMode == StudioMode.QUICK) {
                    OutlinedButton(
                        onClick = {
                            studioMode = StudioMode.PRO
                            selectedTab = 5
                            if (workspace.storyboard.isEmpty() && !isGeneratingStoryboard) {
                                onGenerateStoryboard(activeShort)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("quick_open_storyboard_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (workspace.storyboard.isEmpty()) "AI Storyboard, Slides & 3D Map Studio"
                            else "Open Storyboard (${workspace.storyboard.size} scenes • ${workspace.slides.size} slides)"
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenVoiceStudio,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("editor_open_voice_button")
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (activeShort.localVoiceoverReady) "Voice Ready" else "Add Voice")
                    }
                    Button(
                        onClick = onOpenExportHub,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("editor_open_export_button")
                    ) {
                        Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export All")
                    }
                }
            }
        }

        if (studioMode == StudioMode.PRO) {
            item {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = InkPrimary,
                    edgePadding = 0.dp
                ) {
                    editorTabs.forEachIndexed { idx, (label, icon) ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(label, style = MaterialTheme.typography.labelLarge) },
                            icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("editor_tab_${label.lowercase()}")
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (selectedTab) {
                            0 -> {
                                // LAYOUT & TEMPLATES TAB
                                Text("News Template", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NewsTemplate.entries.forEach { tpl ->
                                        FilterChip(
                                            selected = editConfig.templateEnum == tpl,
                                            onClick = { applyTemplatePreset(tpl) },
                                            label = { Text(tpl.label) }
                                        )
                                    }
                                }

                                Text("Frame Layout", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VideoLayoutStyle.entries.forEach { style ->
                                        FilterChip(
                                            selected = editConfig.layoutEnum == style,
                                            onClick = { applyConfig(editConfig.copy(layoutStyle = style.name)) },
                                            label = { Text(style.label) }
                                        )
                                    }
                                }

                                Text("Studio Background Image", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BackgroundPreset.entries.forEach { p ->
                                        FilterChip(
                                            selected = preset == p && editConfig.customImageFileName.isBlank(),
                                            onClick = {
                                                preset = p
                                                if (editConfig.customImageFileName.isNotBlank()) {
                                                    applyConfig(editConfig.copy(customImageFileName = ""))
                                                }
                                                onSaveContent(activeShort.id, hook, scriptBody, cta, youtubeTitle, thumbnailHook, p, captions)
                                            },
                                            label = { Text(p.label) }
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = ::openSafePhotoBrowser,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Search Real Free Photos (PD / CC0)")
                                }
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (editConfig.customImageFileName.isNotBlank()) "Change Custom Photo" else "Pick Photo from Device")
                                }

                                Text("Broadcast Badge", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    badgeOptions.forEach { badge ->
                                        val label = badge.ifBlank { "NONE" }
                                        FilterChip(
                                            selected = editConfig.badgeText.equals(badge, ignoreCase = true),
                                            onClick = { applyConfig(editConfig.copy(badgeText = badge)) },
                                            label = { Text(label) }
                                        )
                                    }
                                }

                                ToggleRow("9:16 YouTube Shorts Safe Zones", editConfig.showSafeZones) {
                                    applyConfig(editConfig.copy(showSafeZones = it))
                                }
                                ToggleRow("Breaking News Ticker", editConfig.showTickerBar) {
                                    applyConfig(editConfig.copy(showTickerBar = it))
                                }
                                ToggleRow("Animated Audio Spectrum", editConfig.showWaveform) {
                                    applyConfig(editConfig.copy(showWaveform = it))
                                }
                                ToggleRow("Bottom Progress Bar", editConfig.showProgressBar) {
                                    applyConfig(editConfig.copy(showProgressBar = it))
                                }
                            }

                            1 -> {
                                // MOTION, TRANSITIONS & COLOR FILTERS TAB
                                Text("Caption Animation", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CaptionAnimation.entries.forEach { anim ->
                                        FilterChip(
                                            selected = editConfig.animationEnum == anim,
                                            onClick = { applyConfig(editConfig.copy(captionAnimation = anim.name)) },
                                            label = { Text(anim.label) }
                                        )
                                    }
                                }

                                Text("Scene Transition", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TransitionStyle.entries.forEach { tr ->
                                        FilterChip(
                                            selected = editConfig.transitionEnum == tr,
                                            onClick = { applyConfig(editConfig.copy(transitionStyle = tr.name)) },
                                            label = { Text(tr.label) },
                                            modifier = Modifier.testTag("transition_chip_${tr.name.lowercase()}")
                                        )
                                    }
                                }

                                Text("Color Filter Preset", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ColorFilterPreset.entries.forEach { flt ->
                                        FilterChip(
                                            selected = editConfig.filterEnum == flt,
                                            onClick = { applyConfig(editConfig.copy(colorFilter = flt.name)) },
                                            label = { Text(flt.label) },
                                            modifier = Modifier.testTag("filter_chip_${flt.name.lowercase()}")
                                        )
                                    }
                                }

                                Text("Background Motion", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SceneMotion.entries.forEach { m ->
                                        FilterChip(
                                            selected = editConfig.motionEnum == m,
                                            onClick = { applyConfig(editConfig.copy(sceneMotion = m.name)) },
                                            label = { Text(m.label) }
                                        )
                                    }
                                }

                                Text(
                                    text = "Playback Speed: ${String.format("%.2fx", editConfig.playbackSpeed)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0).forEach { spd ->
                                        FilterChip(
                                            selected = kotlin.math.abs(editConfig.playbackSpeed - spd) < 0.05,
                                            onClick = { applyConfig(editConfig.copy(playbackSpeed = spd)) },
                                            label = { Text("${spd}x") }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Pro Color Grade & Polish", style = MaterialTheme.typography.titleMedium, color = CaptionAmber)
                                    androidx.compose.material3.TextButton(
                                        onClick = {
                                            applyConfig(
                                                editConfig.copy(
                                                    brightnessAdjust = 0.0,
                                                    contrastAdjust = 1.0,
                                                    saturationAdjust = 1.0,
                                                    overlayOpacity = 0.85
                                                )
                                            )
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Reset")
                                    }
                                }
                                Text(
                                    text = "Brightness: ${String.format("%+.0f%%", editConfig.brightnessAdjust * 100)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.brightnessAdjust.toFloat().coerceIn(-0.4f, 0.4f),
                                    onValueChange = { applyConfig(editConfig.copy(brightnessAdjust = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = -0.4f..0.4f
                                )
                                Text(
                                    text = "Contrast: ${String.format("%.2fx", editConfig.contrastAdjust)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.contrastAdjust.toFloat().coerceIn(0.6f, 1.5f),
                                    onValueChange = { applyConfig(editConfig.copy(contrastAdjust = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = 0.6f..1.5f
                                )
                                Text(
                                    text = "Saturation: ${String.format("%.2fx", editConfig.saturationAdjust)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.saturationAdjust.toFloat().coerceIn(0.2f, 1.8f),
                                    onValueChange = { applyConfig(editConfig.copy(saturationAdjust = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = 0.2f..1.8f
                                )
                                Text(
                                    text = "Overlay Opacity: ${(editConfig.overlayOpacity * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.overlayOpacity.toFloat().coerceIn(0.2f, 1f),
                                    onValueChange = { applyConfig(editConfig.copy(overlayOpacity = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = 0.2f..1f
                                )
                                ToggleRow("Intro Bumper Animation", editConfig.introBumperEnabled) {
                                    applyConfig(editConfig.copy(introBumperEnabled = it))
                                }
                                ToggleRow("Outro Subscribe Bumper", editConfig.outroBumperEnabled) {
                                    applyConfig(editConfig.copy(outroBumperEnabled = it))
                                }
                                ToggleRow("Show News Source Credit Badge", editConfig.showSourceCredit) {
                                    applyConfig(editConfig.copy(showSourceCredit = it))
                                }
                            }

                            2 -> {
                                // STYLE & CAPTIONS TAB
                                Text("Caption Accent Color", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CaptionAccentColor.entries.forEach { c ->
                                        val selected = editConfig.accentColorEnum == c
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(Color(c.hex))
                                                .border(
                                                    width = if (selected) 3.dp else 1.dp,
                                                    color = if (selected) InkPrimary else StudioBorder,
                                                    shape = CircleShape
                                                )
                                                .clickable { applyConfig(editConfig.copy(captionAccentColor = c.name)) }
                                        )
                                    }
                                }

                                ToggleRow("Karaoke Word-Highlight Captions", editConfig.karaokeCaptions) {
                                    applyConfig(editConfig.copy(karaokeCaptions = it))
                                }

                                Text("Caption Position", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CaptionPosition.entries.forEach { pos ->
                                        FilterChip(
                                            selected = workspace.captionPosition == pos,
                                            onClick = { onUpdateCaptionStyling(activeShort.id, pos, workspace.captionFontStyle) },
                                            label = { Text(pos.label) },
                                            modifier = Modifier.testTag("caption_pos_${pos.name.lowercase()}")
                                        )
                                    }
                                }

                                Text("Caption Typography", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CaptionFontStyle.entries.forEach { font ->
                                        FilterChip(
                                            selected = workspace.captionFontStyle == font,
                                            onClick = { onUpdateCaptionStyling(activeShort.id, workspace.captionPosition, font) },
                                            label = { Text(font.label) },
                                            modifier = Modifier.testTag("caption_font_${font.name.lowercase()}")
                                        )
                                    }
                                }

                                Text(
                                    text = "Caption Size: ${(editConfig.captionScale * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.captionScale.toFloat(),
                                    onValueChange = { applyConfig(editConfig.copy(captionScale = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = 0.8f..1.35f
                                )

                                OutlinedTextField(
                                    value = thumbnailHook,
                                    onValueChange = { thumbnailHook = it },
                                    label = { Text("Thumbnail Hook Banner") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = youtubeTitle,
                                    onValueChange = { youtubeTitle = it },
                                    label = { Text("YouTube SEO Title") },
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        onSaveContent(activeShort.id, hook, scriptBody, cta, youtubeTitle, thumbnailHook, preset, captions)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save Style & Title")
                                }
                            }

                            3 -> {
                                // PRO AUDIO STUDIO TAB (Adobe Audition-style EQ & Cleanup + Mixer)
                                Text("Pro Audio Studio — Voice Cleanup & EQ", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                ToggleRow("High-Pass Filter (Remove Rumble)", editConfig.highPassEnabled) {
                                    applyConfig(editConfig.copy(highPassEnabled = it))
                                }
                                ToggleRow("Presence Boost (Clearer Tamil/EN Vocals)", editConfig.presenceBoostEnabled) {
                                    applyConfig(editConfig.copy(presenceBoostEnabled = it))
                                }
                                ToggleRow("Mute Voiceover Track", editConfig.voiceMuted) {
                                    applyConfig(editConfig.copy(voiceMuted = it))
                                }
                                ToggleRow("Mute Background Music Track", editConfig.musicMuted) {
                                    applyConfig(editConfig.copy(musicMuted = it))
                                }
                                ToggleRow("Auto-Duck Music Under Voice", editConfig.autoDuckMusic) {
                                    applyConfig(editConfig.copy(autoDuckMusic = it))
                                }
                                ToggleRow("Audio Fade In", editConfig.fadeInEnabled) {
                                    applyConfig(editConfig.copy(fadeInEnabled = it))
                                }
                                ToggleRow("Audio Fade Out", editConfig.fadeOutEnabled) {
                                    applyConfig(editConfig.copy(fadeOutEnabled = it))
                                }

                                Text(
                                    text = "Noise Gate Threshold: ${(editConfig.noiseGateLevel * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.noiseGateLevel.toFloat(),
                                    onValueChange = { applyConfig(editConfig.copy(noiseGateLevel = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = 0f..0.8f
                                )

                                Text(
                                    text = "Voiceover Volume: ${(editConfig.voiceVolume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.voiceVolume.toFloat(),
                                    onValueChange = { applyConfig(editConfig.copy(voiceVolume = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = 0f..1f
                                )

                                Text(
                                    text = "Music Volume: ${(editConfig.musicVolume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary
                                )
                                Slider(
                                    value = editConfig.musicVolume.toFloat(),
                                    onValueChange = { applyConfig(editConfig.copy(musicVolume = it.toDouble()), recordUndo = false, immediateSync = false) },
                                    valueRange = 0f..0.7f
                                )

                                Text("Background Music Bed (Royalty-Free)", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MusicTrack.entries.forEach { track ->
                                        val selected = editConfig.musicEnum == track
                                        Surface(
                                            color = if (selected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (selected) VoiceCyan else StudioBorder
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { applyConfig(editConfig.copy(musicTrack = track.name)) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(track.label, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                                    Text(
                                                        text = if (track.bpm > 0) "${track.mood} • ${track.bpm} BPM" else track.mood,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (track != MusicTrack.NONE) {
                                                    IconButton(
                                                        onClick = {
                                                            applyConfig(editConfig.copy(musicTrack = track.name))
                                                            onToggleMusicPreview(track, editConfig.musicVolume.toFloat())
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isPreviewingMusic && selected) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                            contentDescription = "Preview music track",
                                                            tint = VoiceCyan
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { musicPicker.launch(arrayOf("audio/*")) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.AudioFile, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        editConfig.customMusicFileName.ifBlank { "Import Custom Music Track" },
                                        maxLines = 1
                                    )
                                }
                            }

                            4 -> {
                                // SCRIPT & BEAT TIMELINE TAB
                                OutlinedTextField(
                                    value = hook,
                                    onValueChange = { hook = it },
                                    label = { Text("Opening Hook (0–3s)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = scriptBody,
                                    onValueChange = { scriptBody = it },
                                    label = { Text("Main Narration Script (Tamil / English)") },
                                    minLines = 3,
                                    maxLines = 7,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = scriptFontFamilyFor(scriptBody)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = cta,
                                    onValueChange = { cta = it },
                                    label = { Text("Closing CTA") },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Caption Timeline Beats (${captions.size})", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                    IconButton(
                                        onClick = {
                                            val start = captions.lastOrNull()?.endMs ?: 0L
                                            applyCaptions(captions + CaptionSegment(start, start + 3000L, "New caption beat"))
                                        }
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Add caption beat", tint = CaptionAmber)
                                    }
                                }

                                captions.forEachIndexed { idx, seg ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = seg.text,
                                            onValueChange = { updated ->
                                                captions = captions.toMutableList().also {
                                                    it[idx] = seg.copy(text = updated)
                                                }
                                            },
                                            label = { Text("${seg.startMs / 1000}s–${seg.endMs / 1000}s") },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = scriptFontFamilyFor(seg.text)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                if (captions.size > 1) {
                                                    applyCaptions(captions.toMutableList().also { it.removeAt(idx) })
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove caption beat", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        onSaveContent(activeShort.id, hook, scriptBody, cta, youtubeTitle, thumbnailHook, preset, captions)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("save_script_button")
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Save Script & Captions")
                                }
                            }

                            5 -> {
                                StoryboardDirectorSection(
                                    workspace = workspace,
                                    isGenerating = isGeneratingStoryboard,
                                    onGenerateStoryboard = { onGenerateStoryboard(activeShort) },
                                    onApproveStoryboard = { approved -> onApproveStoryboard(activeShort.id, approved) },
                                    onUpdateScene = { scene -> onUpdateStoryboardScene(activeShort.id, scene) }
                                )
                            }

                            6 -> {
                                PresentationSlidesSection(
                                    shortId = activeShort.id,
                                    slides = workspace.slides,
                                    onUpsertSlide = { slide -> onUpsertSlide(activeShort.id, slide) },
                                    onDeleteSlide = { slideId -> onDeleteSlide(activeShort.id, slideId) }
                                )
                            }

                            7 -> {
                                EightPartScriptEditorSection(
                                    shortId = activeShort.id,
                                    eightPart = workspace.eightPartScript,
                                    onSaveEightPart = { updated -> onSaveEightPartScript(activeShort, updated) },
                                    onSaveSnapshot = { label -> onSaveVersionSnapshot(activeShort, label) }
                                )
                            }

                            8 -> {
                                ImportedVideoSection(
                                    workspace = workspace,
                                    isAnalyzing = isAnalyzingVideo,
                                    onPickVideo = {
                                        videoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    onUpdateVideoEdits = { trimStart, trimEnd, rotDeg, cropMode ->
                                        onUpdateImportedVideoEdits(activeShort.id, trimStart, trimEnd, rotDeg, cropMode)
                                    },
                                    onAnalyzeVideo = { onAnalyzeImportedVideo(activeShort) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSafePhotoSheet) {
        SafeRealPhotoBrowserSheet(
            initialQuery = activeShort.category.ifBlank { "India news" },
            photosState = safePhotosState,
            isApplying = isApplyingSafePhoto,
            onSearch = onSearchSafePhotos,
            onSelectPhoto = { photo ->
                onApplySafePhoto(activeShort, editConfig, photo)
                showSafePhotoSheet = false
            },
            onAddToSlideshow = { photo ->
                onAddPhotoToSlideshow(activeShort, editConfig, photo)
            },
            onDismiss = { showSafePhotoSheet = false }
        )
    }
}

@Composable
private fun VisualGalleryCard(
    selectedPreset: BackgroundPreset,
    customImageFileName: String,
    slideshowImages: List<String>,
    slideshowEnabled: Boolean,
    isBuildingSlideshow: Boolean,
    onSelectPreset: (BackgroundPreset) -> Unit,
    onPickPhoto: () -> Unit,
    onSearchRealFreePhotos: () -> Unit,
    onAutoBuildSlideshow: () -> Unit,
    onToggleSlideshow: (Boolean) -> Unit,
    onRemoveSlideshowImage: (String) -> Unit,
    onClearCustomPhoto: () -> Unit,
    onApplyBrandKit: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val imagesDir = remember(context) { java.io.File(context.filesDir, "images") }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Image, contentDescription = "Background images", tint = VoiceCyan, modifier = Modifier.size(18.dp))
                    Text("Images & Multi-Scene Slideshow", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                }
                if (customImageFileName.isNotBlank()) {
                    OutlinedButton(onClick = onClearCustomPhoto, modifier = Modifier.height(48.dp)) {
                        Text("Reset")
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BackgroundPreset.entries.forEach { p ->
                    val selected = selectedPreset == p && customImageFileName.isBlank() && !slideshowEnabled
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .width(74.dp)
                            .clickable { onSelectPreset(p) }
                            .testTag("bg_thumb_${p.name.lowercase()}")
                    ) {
                        AsyncImage(
                            model = presetDrawableRes(p),
                            contentDescription = p.label,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 74.dp, height = 104.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) CaptionAmber else StudioBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                        )
                        Text(
                            text = p.label.substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) CaptionAmber else InkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Multi-scene real photo slideshow section
            if (slideshowImages.isNotEmpty()) {
                ToggleRow(
                    label = "Auto-Switch Scenes (${slideshowImages.size} photos)",
                    checked = slideshowEnabled,
                    onCheckedChange = onToggleSlideshow
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slideshowImages.forEachIndexed { idx, fileName ->
                        val file = remember(fileName) {
                            val candidate = java.io.File(imagesDir, java.io.File(fileName).name)
                            val safe = runCatching {
                                candidate.canonicalPath.startsWith(imagesDir.canonicalPath + java.io.File.separator)
                            }.getOrDefault(false)
                            candidate.takeIf { safe && it.exists() }
                        }
                        Box(modifier = Modifier.size(width = 76.dp, height = 96.dp)) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Slideshow scene ${idx + 1}",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, VoiceCyan, RoundedCornerShape(10.dp))
                            )
                            Surface(
                                color = Color(0xCC0B0E14),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = "S${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoiceCyan,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveSlideshowImage(fileName) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("remove_slide_$idx")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Remove slide ${idx + 1}",
                                    tint = Color(0xFFFF5E57),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onAutoBuildSlideshow,
                enabled = !isBuildingSlideshow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoiceCyan,
                    contentColor = Color(0xFF04141A)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("auto_build_slideshow_button")
            ) {
                if (isBuildingSlideshow) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color(0xFF04141A),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Building Real Photo Slideshow…")
                } else {
                    Icon(Icons.Filled.ViewQuilt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (slideshowImages.isEmpty()) "Auto-Build 4-Photo Slideshow (Free)" else "Rebuild Real Photo Slideshow")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSearchRealFreePhotos,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("search_safe_real_photos_button")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Browse Photos")
                }
                OutlinedButton(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_custom_photo_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("My Gallery")
                }
            }

            OutlinedButton(
                onClick = onApplyBrandKit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_brand_kit_button")
            ) {
                Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Apply My Brand Kit Defaults")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SafeRealPhotoBrowserSheet(
    initialQuery: String,
    photosState: UiState<List<SafeRealPhoto>>,
    isApplying: Boolean,
    onSearch: (String) -> Unit,
    onSelectPhoto: (SafeRealPhoto) -> Unit,
    onAddToSlideshow: (SafeRealPhoto) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val quickTopics = listOf("Chennai", "ISRO", "Cricket", "Gold", "Rain", "Technology", "Cinema", "Stock Market")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Copyright-Free Real Photos",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
            Text(
                text = "Verified Public Domain, CC0 & CC BY photos from Wikimedia Commons (auto-adds attribution to YouTube description).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search topic (e.g. Chennai, ISRO)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("safe_photo_search_input")
                )
                Button(
                    onClick = { onSearch(query) },
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("safe_photo_search_go_button")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Search photos")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickTopics.forEach { topic ->
                    FilterChip(
                        selected = query.equals(topic, ignoreCase = true),
                        onClick = {
                            query = topic
                            onSearch(topic)
                        },
                        label = { Text(topic) }
                    )
                }
            }

            when (photosState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = VoiceCyan)
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = photosState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
                is UiState.Success -> {
                    val photos = photosState.data
                    if (photos.isEmpty()) {
                        Text(
                            text = "No copyright-free matches found. Try broader words like India, Stadium, Rocket, or City.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val pairs = photos.chunked(2)
                            items(pairs.size) { rowIdx ->
                                val rowItems = pairs[rowIdx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { photo ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable(enabled = !isApplying) { onSelectPhoto(photo) }
                                                .testTag("safe_photo_result_card")
                                        ) {
                                            Column {
                                                Box(modifier = Modifier.fillMaxWidth()) {
                                                    AsyncImage(
                                                        model = photo.thumbUrl,
                                                        contentDescription = photo.title,
                                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(110.dp)
                                                    )
                                                    Surface(
                                                        color = if (photo.isAttributionRequired) Color(0xCCFFB020) else Color(0xCC1DB954),
                                                        shape = RoundedCornerShape(6.dp),
                                                        modifier = Modifier
                                                            .align(Alignment.TopStart)
                                                            .padding(6.dp)
                                                    ) {
                                                        Text(
                                                            text = photo.licenseName,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFF0B0E14),
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text(
                                                        text = photo.title,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = InkPrimary,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = if (photo.isAttributionRequired) "Auto-credit: ${photo.artist.ifBlank { "CC BY" }}" else "No credit needed",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VoiceCyan,
                                                        maxLines = 1
                                                    )
                                                    OutlinedButton(
                                                        onClick = { onAddToSlideshow(photo) },
                                                        enabled = !isApplying,
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(top = 4.dp)
                                                            .height(48.dp)
                                                            .testTag("add_photo_to_slideshow_button")
                                                    ) {
                                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Add Slide", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(Modifier.weight(1f))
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

@Composable
private fun ViewerQuestionEditorCard(
    enabled: Boolean,
    question: String,
    optionA: String,
    optionB: String,
    onToggleEnabled: (Boolean) -> Unit,
    onQuestionChange: (String) -> Unit,
    onOptionAChange: (String) -> Unit,
    onOptionBChange: (String) -> Unit,
    onApplyQuickQuestion: (String, String, String) -> Unit,
    onSaveQuestion: () -> Unit
) {
    val quickPrompts = listOf(
        Triple("இதைப் பற்றி உங்கள் கருத்து என்ன?", "சரி", "தவறு"),
        Triple("Do you agree with this update?", "YES", "NO"),
        Triple("Who will win this round?", "Team A", "Team B"),
        Triple("இந்த முடிவு நல்லதா?", "நல்லது", "இல்லை")
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(Icons.Filled.QuestionAnswer, contentDescription = "Viewer question", tint = CaptionAmber, modifier = Modifier.size(18.dp))
                    Text("Question to Viewers (Poll CTA)", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                }
                Switch(checked = enabled, onCheckedChange = onToggleEnabled)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickPrompts.forEachIndexed { idx, (q, a, b) ->
                    FilterChip(
                        selected = question == q,
                        onClick = { onApplyQuickQuestion(q, a, b) },
                        label = {
                            Text(
                                text = q.take(22) + if (q.length > 22) "…" else "",
                                fontFamily = scriptFontFamilyFor(q)
                            )
                        },
                        modifier = Modifier.testTag("quick_question_chip_$idx")
                    )
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = onQuestionChange,
                label = { Text("Ask viewers (Tamil or English)") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(question)),
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("viewer_question_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = optionA,
                    onValueChange = onOptionAChange,
                    label = { Text("Option A") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(optionA)),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = optionB,
                    onValueChange = onOptionBChange,
                    label = { Text("Option B") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(optionB)),
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = onSaveQuestion,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_viewer_question_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Question Overlay")
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = InkPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
