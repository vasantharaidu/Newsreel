package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.AbExperiment
import com.example.data.AppWorkspaceSettings
import com.example.data.AutoPilotScheduleConfig
import com.example.data.AutomationExportHelper
import com.example.data.ContentCalendarEntry
import com.example.data.CopyrightReport
import com.example.data.ExportRecord
import com.example.data.ProjectWorkspaceData
import com.example.data.RenderedBundle
import com.example.data.RetentionScorecard
import com.example.data.ShortProject
import com.example.data.ThumbnailConfig
import com.example.data.UiState
import com.example.data.YOUTUBE_READONLY_SCOPE
import com.example.data.YOUTUBE_UPLOAD_SCOPE
import com.example.data.YouTubeChannelAnalytics
import com.example.data.YouTubeChannelInfo
import com.example.data.YouTubeFormat
import com.example.data.YouTubeTrendEngine
import com.example.data.YouTubeUploadResult
import com.example.data.YouTubeUploadService
import com.example.data.YouTubeVideoRenderer
import com.example.data.findActivity
import com.example.ui.components.ChannelAnalyticsAndYppCard
import com.example.ui.components.ContentCalendarAndAbCard
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.ThumbnailStudioCard
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@Composable
fun ExportHubScreen(
    exportsState: UiState<List<ExportRecord>>,
    activeShort: ShortProject?,
    channelHandle: String,
    isExporting: Boolean,
    exportProgress: Map<YouTubeFormat, Float>,
    recentBundles: List<RenderedBundle>,
    copyrightReport: CopyrightReport?,
    isCheckingCopyright: Boolean,
    onExportFormats: (ShortProject, List<YouTubeFormat>) -> Unit,
    onRunCopyrightCheck: (ShortProject) -> Unit,
    onApplyCopyrightRewrite: (ShortProject, CopyrightReport) -> Unit,
    onSwitchToRoyaltyFreeMusic: (ShortProject) -> Unit,
    onApplyTrendOptimization: (ShortProject, RetentionScorecard) -> Unit,
    onEditScriptManually: (String) -> Unit,
    youTubeUploadService: YouTubeUploadService,
    youTubeChannel: YouTubeChannelInfo?,
    isUploadingToYouTube: Boolean,
    youTubeUploadProgress: Float,
    lastYouTubeUpload: YouTubeUploadResult?,
    youTubeError: String? = null,
    onYouTubeAuthorized: (String, Boolean) -> Unit,
    onYouTubeAuthError: (String, Throwable?) -> Unit = { _, _ -> },
    onDisconnectYouTube: () -> Unit,
    onUploadToYouTube: (ShortProject, String, String?, Boolean, Boolean) -> Unit,
    workspaceSettings: AppWorkspaceSettings = AppWorkspaceSettings(),
    activeWorkspace: ProjectWorkspaceData = ProjectWorkspaceData(shortId = ""),
    isGeneratingThumbnail: Boolean = false,
    lastThumbnailFile: java.io.File? = null,
    onUpdateThumbnailConfig: (String, ThumbnailConfig) -> Unit = { _, _ -> },
    onImportThumbnailSubject: (String, Uri) -> Unit = { _, _ -> },
    onImportThumbnailForeground: (String, Uri) -> Unit = { _, _ -> },
    isAiGeneratingThumbnail: Boolean = false,
    onAiAutoGenerateThumbnail: (ShortProject) -> Unit = {},
    onGenerateThumbnailPng: (ShortProject, ThumbnailConfig) -> Unit = { _, _ -> },
    youTubeAnalytics: YouTubeChannelAnalytics? = null,
    isLoadingAnalytics: Boolean = false,
    onAnalyticsAuthorized: (String) -> Unit = {},
    onRefreshAnalytics: () -> Unit = {},
    calendarEntries: List<ContentCalendarEntry> = emptyList(),
    abExperiments: List<AbExperiment> = emptyList(),
    onAddCalendarEntry: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onToggleCalendarStatus: (String) -> Unit = {},
    onDeleteCalendarEntry: (String) -> Unit = {},
    onAddAbExperiment: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onSetAbWinner: (String, String) -> Unit = { _, _ -> },
    autoPilotConfig: AutoPilotScheduleConfig = AutoPilotScheduleConfig(),
    onUpdateAutoPilotConfig: (AutoPilotScheduleConfig) -> Unit = {},
    forcedSubTab: Int? = null,
    onOpenSettings: () -> Unit = {},
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var previewingMp4 by remember { mutableStateOf<Pair<String, java.io.File>?>(null) }
    var hubSubTab by rememberSaveable { mutableIntStateOf(forcedSubTab ?: 0) }
    LaunchedEffect(forcedSubTab) {
        if (forcedSubTab != null) hubSubTab = forcedSubTab
    }
    var showChannelTools by remember { mutableStateOf(false) }
    val thumbPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && activeShort != null) {
            onImportThumbnailSubject(activeShort.id, uri)
        }
    }
    val foregroundPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && activeShort != null) {
            onImportThumbnailForeground(activeShort.id, uri)
        }
    }

    fun shareFile(file: java.io.File, mime: String, chooserTitle: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            onNotify("Share failed: ${e.localizedMessage}")
        }
    }

    fun copyMetadata(short: ShortProject) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("YouTube Metadata", YouTubeVideoRenderer.buildMetadataText(short)))
        onNotify("Copied YouTube title, description & hashtags")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sectionTitle = when (forcedSubTab) {
                    1 -> "AI Thumbnail Studio"
                    2 -> "SEO, Copyright & Auto-Pilot"
                    else -> "Export & Publish"
                }
                val sectionSub = when (forcedSubTab) {
                    1 -> "$channelHandle • 1280×720 & 1080×1920 Viral CTR Covers"
                    2 -> "$channelHandle • SEO Score, Copyright Guard & Auto-Pilot Upload"
                    else -> "$channelHandle • Save MP4s, thumbnails & upload to YouTube"
                }
                StudioSectionHeader(
                    title = sectionTitle,
                    subtitle = sectionSub,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("studio_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = "Open Studio Settings", tint = InkPrimary)
                }
            }
        }

        if (activeShort == null) {
            item {
                StudioEmptyState(
                    icon = Icons.Filled.VideoLibrary,
                    title = "No project selected",
                    subtitle = "Pick a story on News or open one from Projects before continuing."
                )
            }
            return@LazyColumn
        }

        if (forcedSubTab == null) {
            item {
                val hubTabs = listOf("Export", "Thumbnail", "Upload")
                TabRow(
                    selectedTabIndex = hubSubTab.coerceIn(0, 2),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    hubTabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = hubSubTab == idx,
                            onClick = { hubSubTab = idx },
                            text = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("export_hub_tab_${label.lowercase()}")
                        )
                    }
                }
            }
        }

        if (hubSubTab == 0) {
            item {
                val activeReport = copyrightReport?.takeIf { it.shortId == activeShort.id }
                CopyrightShieldCard(
                    short = activeShort,
                    report = activeReport,
                    isChecking = isCheckingCopyright,
                    onRunCheck = { onRunCopyrightCheck(activeShort) },
                    onApplySafeRewrite = { rep -> onApplyCopyrightRewrite(activeShort, rep) },
                    onSwitchToRoyaltyFree = { onSwitchToRoyaltyFreeMusic(activeShort) },
                    onModifyManually = { onEditScriptManually(activeShort.id) }
                )
            }

            // 1-TAP EXPORT ALL 4 YOUTUBE FORMATS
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ready: ${activeShort.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${workspaceSettings.defaultExportQuality.label} • ${workspaceSettings.defaultExportFps.label} • " +
                                        if (activeShort.localVoiceoverReady) "Voiceover ready to mux" else "Visual + captions + music bed",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (activeShort.localVoiceoverReady) StudioGreen else CaptionAmber
                                )
                                if (activeShort.sourceName.isNotBlank()) {
                                    Text(
                                        text = "Source: ${activeShort.sourceName}${if (activeShort.sourcePublishedLabel.isNotBlank()) " • ${activeShort.sourcePublishedLabel}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VoiceCyan,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(onClick = { copyMetadata(activeShort) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy YouTube metadata", tint = VoiceCyan)
                            }
                        }

                        Button(
                            onClick = { onExportFormats(activeShort, YouTubeFormat.entries) },
                            enabled = !isExporting,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("export_all_formats_button")
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = InkPrimary, strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Rendering YouTube formats…")
                            } else {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Prepare All 4 YouTube Formats + SRT/VTT")
                            }
                        }

                        YouTubeFormat.entries.forEach { fmt ->
                            val pct = exportProgress[fmt]
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${fmt.displayName} (${fmt.ratioLabel})", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                            Text(
                                                text = "${fmt.targetWidth}×${fmt.targetHeight} • ${fmt.description}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(
                                            onClick = { onExportFormats(activeShort, listOf(fmt)) },
                                            enabled = !isExporting,
                                            modifier = Modifier.testTag("export_single_${fmt.ratioLabel}")
                                        ) {
                                            Text(if (pct == 1f) "Done" else "Render")
                                        }
                                    }
                                    if (pct != null && pct > 0f && pct < 1f) {
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { pct },
                                            color = VoiceCyan,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // RECENTLY RENDERED BUNDLES WITH IN-APP VIDEO PREVIEW + SHARE
            if (recentBundles.isNotEmpty()) {
                item {
                    StudioSectionHeader(
                        title = "Rendered Videos",
                        subtitle = "MP4 saved to Movies/NewsReelStudio & Downloads/NewsReelStudio"
                    )
                }
                items(recentBundles, key = { it.mp4File.name }) { bundle ->
                    val sizeMb = bundle.mp4File.length() / (1024.0 * 1024.0)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (bundle.mp4File.exists()) {
                                    previewingMp4 = "${bundle.format.displayName} (${bundle.format.ratioLabel})" to bundle.mp4File
                                } else {
                                    onNotify("Video file not found on disk. Please render again.")
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bundle.format.displayName} (${bundle.format.ratioLabel})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = StudioGreen
                                    )
                                    Text(
                                        text = "${String.format("%.1f", sizeMb)} MB MP4 • ${bundle.durationMs / 1000}s • ${bundle.width}×${bundle.height}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = bundle.mp4File.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            previewingMp4 = "${bundle.format.displayName} (${bundle.format.ratioLabel})" to bundle.mp4File
                                        },
                                        modifier = Modifier.testTag("preview_mp4_${bundle.format.ratioLabel}")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Watch MP4 video", tint = StudioGreen)
                                    }
                                    IconButton(onClick = { shareFile(bundle.mp4File, "video/mp4", "Share YouTube Video") }) {
                                        Icon(Icons.Filled.Share, contentDescription = "Share MP4 video", tint = VoiceCyan)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        previewingMp4 = "${bundle.format.displayName} (${bundle.format.ratioLabel})" to bundle.mp4File
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioGreen,
                                        contentColor = Color(0xFF06150E)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Watch Video")
                                }
                                OutlinedButton(
                                    onClick = { shareFile(bundle.srtFile, "text/plain", "Share SRT Captions") },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = CaptionAmber)
                                    Spacer(Modifier.width(6.dp))
                                    Text("SRT", color = CaptionAmber)
                                }
                            }
                        }
                    }
                }
            }

            item {
                CloudAutomationExportCard(
                    short = activeShort,
                    onExportProjectJson = {
                        try {
                            val file = AutomationExportHelper.writeProjectJsonFile(context, activeShort, channelHandle)
                            shareFile(file, "application/json", "Share project.json")
                        } catch (e: Exception) {
                            onNotify("Export failed: ${e.localizedMessage}")
                        }
                    },
                    onCopyYaml = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(
                            ClipData.newPlainText(
                                "GitHub Actions Workflow",
                                AutomationExportHelper.buildGitHubActionsYaml(activeShort)
                            )
                        )
                        onNotify("Copied GitHub Actions YAML workflow")
                    }
                )
            }
        }

        if (hubSubTab == 1) {
            item {
                ThumbnailStudioCard(
                    short = activeShort,
                    thumbnailConfig = activeWorkspace.thumbnailConfig,
                    lastGeneratedFile = lastThumbnailFile,
                    isGenerating = isGeneratingThumbnail,
                    onUpdateConfig = { cfg -> onUpdateThumbnailConfig(activeShort.id, cfg) },
                    onPickSubjectImage = {
                        thumbPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onGeneratePng = { cfg -> onGenerateThumbnailPng(activeShort, cfg) },
                    onSharePng = { pngFile -> shareFile(pngFile, "image/png", "Share YouTube Thumbnail PNG") },
                    onPickForegroundImage = {
                        foregroundPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onAiAutoGenerate = { onAiAutoGenerateThumbnail(activeShort) },
                    isAiGenerating = isAiGeneratingThumbnail,
                    onSetAsProjectThumbnail = { cfg ->
                        onUpdateThumbnailConfig(activeShort.id, cfg)
                        onNotify("Saved as active Project Cover!")
                    }
                )
            }
        }

        if (hubSubTab == 2) {
            item {
                val scorecard = remember(
                    activeShort.id,
                    activeShort.youtubeTitle,
                    activeShort.hook,
                    activeShort.hashtags,
                    activeShort.captions,
                    activeShort.audioDurationMs,
                    activeShort.editConfig
                ) {
                    YouTubeTrendEngine.evaluateShortRetention(activeShort)
                }
                TrendRetentionScorecardCard(
                    scorecard = scorecard,
                    onOptimize = { onApplyTrendOptimization(activeShort, scorecard) }
                )
            }

            item {
                val activeReport = copyrightReport?.takeIf { it.shortId == activeShort.id }
                CopyrightShieldCard(
                    short = activeShort,
                    report = activeReport,
                    isChecking = isCheckingCopyright,
                    onRunCheck = { onRunCopyrightCheck(activeShort) },
                    onApplySafeRewrite = { rep -> onApplyCopyrightRewrite(activeShort, rep) },
                    onSwitchToRoyaltyFree = { onSwitchToRoyaltyFreeMusic(activeShort) },
                    onModifyManually = { onEditScriptManually(activeShort.id) }
                )
            }

            item {
                AutoPilotSchedulerCard(
                    config = autoPilotConfig,
                    onUpdateConfig = onUpdateAutoPilotConfig
                )
            }

            item {
                val activeReport = copyrightReport?.takeIf { it.shortId == activeShort.id }
                val latestMatchingMp4 = recentBundles
                    .firstOrNull {
                        val expected = if (activeShort.isWidescreenVideo) YouTubeFormat.LANDSCAPE_16_9 else YouTubeFormat.SHORTS_9_16
                        it.format == expected && it.mp4File.exists()
                    }?.mp4File ?: recentBundles.firstOrNull { it.mp4File.exists() }?.mp4File

                DirectYouTubeUploadCard(
                    short = activeShort,
                    uploadService = youTubeUploadService,
                    connectedChannel = youTubeChannel,
                    isUploading = isUploadingToYouTube,
                    isRenderingVideo = isExporting,
                    uploadProgress = youTubeUploadProgress,
                    lastUpload = lastYouTubeUpload,
                    errorMessage = youTubeError,
                    readyMp4File = latestMatchingMp4,
                    hasGeneratedThumbnail = lastThumbnailFile?.exists() == true,
                    copyrightRiskSummary = activeReport?.let { "${it.safetyScore}/100 (${it.riskLevel} risk)" } ?: "Safe for Monetization (Ready)",
                    onAuthorized = onYouTubeAuthorized,
                    onAuthError = onYouTubeAuthError,
                    onDisconnect = onDisconnectYouTube,
                    onUpload = { privacy, scheduleUtc, uploadCaptions, uploadThumb ->
                        onUploadToYouTube(activeShort, privacy, scheduleUtc, uploadCaptions, uploadThumb)
                    },
                    onRenderVideoFirst = {
                        val fmt = if (activeShort.isWidescreenVideo) YouTubeFormat.LANDSCAPE_16_9 else YouTubeFormat.SHORTS_9_16
                        onExportFormats(activeShort, listOf(fmt))
                    },
                    onShareToYouTubeApp = { mp4 ->
                        copyMetadata(activeShort)
                        try {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", mp4)
                            val ytIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TITLE, activeShort.youtubeTitle.ifBlank { activeShort.title })
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                setPackage("com.google.android.youtube")
                            }
                            runCatching {
                                context.startActivity(ytIntent)
                            }.onFailure {
                                shareFile(mp4, "video/mp4", "Upload to YouTube")
                            }
                        } catch (e: Exception) {
                            onNotify("Share failed: ${e.localizedMessage}")
                        }
                    },
                    onPreviewVideo = { mp4 ->
                        previewingMp4 = (activeShort.title.ifBlank { "Video Preview" }) to mp4
                    },
                    onNotify = onNotify
                )
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showChannelTools = !showChannelTools },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Channel Analytics, Planner & A/B Tests", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("View channel stats, schedule posts & compare titles", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                imageVector = if (showChannelTools) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showChannelTools) "Hide growth tools" else "Show growth tools",
                                tint = CaptionAmber
                            )
                        }
                        AnimatedVisibility(visible = showChannelTools) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ChannelAnalyticsAndYppCard(
                                    uploadService = youTubeUploadService,
                                    analytics = youTubeAnalytics,
                                    isLoading = isLoadingAnalytics,
                                    onAnalyticsAuthorized = onAnalyticsAuthorized,
                                    onRefreshAnalytics = onRefreshAnalytics,
                                    onAuthError = { msg -> onNotify(msg) },
                                    onNotify = onNotify
                                )
                                ContentCalendarAndAbCard(
                                    activeShort = activeShort,
                                    calendarEntries = calendarEntries,
                                    abExperiments = abExperiments,
                                    onAddCalendarEntry = onAddCalendarEntry,
                                    onToggleCalendarStatus = onToggleCalendarStatus,
                                    onDeleteCalendarEntry = onDeleteCalendarEntry,
                                    onAddAbExperiment = onAddAbExperiment,
                                    onSetAbWinner = onSetAbWinner
                                )
                            }
                        }
                    }
                }
            }

            if (exportsState is UiState.Success && exportsState.data.isNotEmpty()) {
                item {
                    Text(
                        text = "Local device export history: ${exportsState.data.size} format file(s) saved",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    previewingMp4?.let { (label, file) ->
        RenderedVideoPreviewDialog(
            title = label,
            mp4File = file,
            onShare = { shareFile(file, "video/mp4", "Upload to YouTube") },
            onDismiss = { previewingMp4 = null },
            onNotify = onNotify
        )
    }
}

@Composable
private fun RenderedVideoPreviewDialog(
    title: String,
    mp4File: java.io.File,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val sizeMb = mp4File.length() / (1024.0 * 1024.0)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "${mp4File.name} • ${String.format("%.1f", sizeMb)} MB MP4",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioGreen,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_video_preview_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close video preview", tint = InkPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 460.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx).also {
                                    it.setAnchorView(this)
                                }
                                setMediaController(controller)
                                setVideoPath(mp4File.absolutePath)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                                setOnErrorListener { _, what, extra ->
                                    onNotify("Video preview error ($what/$extra). Try sharing the MP4 to Gallery.")
                                    true
                                }
                            }
                        },
                        onRelease = { view ->
                            runCatching { view.stopPlayback() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onShare,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioGreen,
                            contentColor = Color(0xFF06150E)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_share_mp4_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share / Upload MP4")
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}


@Composable
private fun DirectYouTubeUploadCard(
    short: ShortProject,
    uploadService: YouTubeUploadService,
    connectedChannel: YouTubeChannelInfo?,
    isUploading: Boolean,
    isRenderingVideo: Boolean,
    uploadProgress: Float,
    lastUpload: YouTubeUploadResult?,
    errorMessage: String?,
    readyMp4File: java.io.File?,
    hasGeneratedThumbnail: Boolean,
    copyrightRiskSummary: String,
    onAuthorized: (String, Boolean) -> Unit,
    onAuthError: (String, Throwable?) -> Unit,
    onDisconnect: () -> Unit,
    onUpload: (String, String?, Boolean, Boolean) -> Unit,
    onRenderVideoFirst: () -> Unit,
    onShareToYouTubeApp: (java.io.File) -> Unit,
    onPreviewVideo: (java.io.File) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var privacyStatus by remember { mutableStateOf("private") }
    var scheduleEnabled by remember { mutableStateOf(false) }
    val defaultScheduleUtc = remember {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            add(java.util.Calendar.HOUR_OF_DAY, 24)
        }
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:00:00'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        sdf.format(cal.time)
    }
    var publishAtUtcInput by remember { mutableStateOf(defaultScheduleUtc) }
    var includeCaptions by remember { mutableStateOf(true) }
    var includeThumbnail by remember(hasGeneratedThumbnail) { mutableStateOf(hasGeneratedThumbnail) }
    var showConfirmPublishDialog by remember { mutableStateOf(false) }

    fun handleAuthResult(
        token: String?,
        grantedScopes: List<String>
    ) {
        if (token.isNullOrBlank()) {
            onAuthError("YouTube authorization returned no access token.", null)
            return
        }
        val hasUpload = grantedScopes.isEmpty() ||
            grantedScopes.any { it.equals(YOUTUBE_UPLOAD_SCOPE, ignoreCase = true) }
        if (!hasUpload) {
            onAuthError(
                "YouTube upload permission was not granted. Tap Connect again and allow video uploads.",
                null
            )
            return
        }
        val hasReadonly = grantedScopes.any { it.equals(YOUTUBE_READONLY_SCOPE, ignoreCase = true) }
        onAuthorized(token, hasReadonly)
    }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val authRes = uploadService.authorizationClient(context)
                    .getAuthorizationResultFromIntent(result.data)
                handleAuthResult(authRes.accessToken, authRes.grantedScopes.orEmpty())
            } catch (e: Exception) {
                val msg = friendlyOAuthError(e)
                onAuthError(msg, e)
            }
        } else {
            onNotify("YouTube authorization cancelled.")
        }
    }

    fun startYouTubeAuth() {
        val activity = context.findActivity()
        if (activity == null) {
            onAuthError("Unable to open YouTube sign-in right now.", null)
            return
        }
        val req = uploadService.buildAuthorizationRequest()
        uploadService.authorizationClient(activity)
            .authorize(req)
            .addOnSuccessListener { authResult ->
                val pending = authResult.pendingIntent
                if (authResult.hasResolution() && pending != null) {
                    authLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                } else {
                    handleAuthResult(authResult.accessToken, authResult.grantedScopes.orEmpty())
                }
            }
            .addOnFailureListener { err ->
                val msg = friendlyOAuthError(err)
                onAuthError(msg, err)
            }
    }

    fun openUrl(url: String) {
        if (!url.startsWith("https://")) return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            onNotify("Could not open link: $url")
        }
    }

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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = "Direct YouTube upload",
                        tint = if (connectedChannel != null) StudioGreen else BroadcastRed
                    )
                    Column {
                        Text(
                            text = "Direct YouTube Upload",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = if (connectedChannel != null) {
                                "Connected: ${connectedChannel.title}"
                            } else {
                                "Publish straight to YouTube Shorts via OAuth"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (connectedChannel != null) StudioGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (connectedChannel != null) {
                    TextButton(
                        onClick = onDisconnect,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (connectedChannel == null) {
                Text(
                    text = "Sign in with Google OAuth to upload directly from NewsReel Studio. Tokens stay in memory only and never touch the database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = ::startYouTubeAuth,
                    colors = ButtonDefaults.buttonColors(containerColor = BroadcastRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("connect_youtube_button")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Connect YouTube Channel")
                }
            } else {
                Text(
                    text = "Privacy (Private recommended to verify captions first)",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("private" to "Private", "unlisted" to "Unlisted", "public" to "Public").forEach { (key, label) ->
                        FilterChip(
                            selected = !scheduleEnabled && privacyStatus == key,
                            onClick = {
                                scheduleEnabled = false
                                privacyStatus = key
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("yt_privacy_$key")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Schedule Future Publish (UTC)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = scheduleEnabled,
                        onCheckedChange = { scheduleEnabled = it },
                        modifier = Modifier.testTag("yt_schedule_switch")
                    )
                }

                if (scheduleEnabled) {
                    OutlinedTextField(
                        value = publishAtUtcInput,
                        onValueChange = { publishAtUtcInput = it.trim() },
                        label = { Text("Publish At (ISO-8601 UTC)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-upload SRT Subtitles",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeCaptions,
                        onCheckedChange = { includeCaptions = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hasGeneratedThumbnail) "Attach Exported Thumbnail PNG" else "Thumbnail PNG (export on Thumbnail tab first)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeThumbnail && hasGeneratedThumbnail,
                        enabled = hasGeneratedThumbnail,
                        onCheckedChange = { includeThumbnail = it }
                    )
                }

                if (isUploading) {
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0f, 1f) },
                        color = StudioGreen,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (uploadProgress < 0.5f) {
                            "Rendering Video… ${(uploadProgress * 200).toInt().coerceAtMost(99)}%"
                        } else {
                            "Uploading to YouTube… ${((uploadProgress - 0.5f) * 200).toInt().coerceAtMost(100)}%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = VoiceCyan
                    )
                }

                Button(
                    onClick = { showConfirmPublishDialog = true },
                    enabled = !isUploading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioGreen,
                        contentColor = Color(0xFF06150E)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("upload_to_youtube_button")
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF06150E),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Publishing Video…")
                    } else {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (scheduleEnabled) "Schedule Upload to YouTube" else "Upload '${short.title.take(18)}' to YouTube")
                    }
                }

                if (showConfirmPublishDialog) {
                    val effectivePrivacy = if (scheduleEnabled) "Scheduled ($publishAtUtcInput)" else privacyStatus.uppercase()
                    AlertDialog(
                        onDismissRequest = { showConfirmPublishDialog = false },
                        title = { Text("Confirm YouTube Publish") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Title: ${short.youtubeTitle.ifBlank { short.title }}", style = MaterialTheme.typography.bodyMedium)
                                Text("Visibility: $effectivePrivacy", style = MaterialTheme.typography.bodySmall)
                                Text("Upload SRT Captions: ${if (includeCaptions) "Yes" else "No"}", style = MaterialTheme.typography.bodySmall)
                                Text("Attach Custom Thumbnail: ${if (includeThumbnail && hasGeneratedThumbnail) "Yes" else "No"}", style = MaterialTheme.typography.bodySmall)
                                Text("Copyright Status: $copyrightRiskSummary", style = MaterialTheme.typography.bodySmall, color = CaptionAmber)
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showConfirmPublishDialog = false
                                    onUpload(
                                        if (scheduleEnabled) "private" else privacyStatus,
                                        if (scheduleEnabled) publishAtUtcInput else null,
                                        includeCaptions,
                                        includeThumbnail && hasGeneratedThumbnail
                                    )
                                },
                                modifier = Modifier.testTag("confirm_youtube_publish_button")
                            ) {
                                Text("Confirm & Upload")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showConfirmPublishDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                if (lastUpload != null) {
                    Surface(
                        color = StudioGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Uploaded (${lastUpload.privacyStatus})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StudioGreen
                                )
                                Text(
                                    text = lastUpload.videoUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkPrimary,
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                onClick = { openUrl(lastUpload.videoUrl) },
                                modifier = Modifier.testTag("open_uploaded_youtube_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open uploaded Short on YouTube",
                                    tint = VoiceCyan
                                )
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = BroadcastRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary
                        )
                        if (errorMessage.contains("access denied", ignoreCase = true) ||
                            errorMessage.contains("not enabled", ignoreCase = true) ||
                            errorMessage.contains("Test User", ignoreCase = true) ||
                            errorMessage.contains("permission", ignoreCase = true) ||
                            errorMessage.contains("OAuth", ignoreCase = true)
                        ) {
                            Text(
                                text = "Quick fix: Tap 'Enable YouTube API' below (project 522563862826) and click Enable, or use 'YouTube App' to post your rendered MP4 now.",
                                style = MaterialTheme.typography.labelSmall,
                                color = CaptionAmber
                            )
                            TextButton(
                                onClick = {
                                    openUrl("https://console.developers.google.com/apis/api/youtube.googleapis.com/overview?project=522563862826")
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = VoiceCyan)
                                Spacer(Modifier.width(6.dp))
                                Text("Enable YouTube API", color = VoiceCyan)
                            }
                        }
                    }
                }
            }

            if (readyMp4File != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onPreviewVideo(readyMp4File) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_before_upload_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp), tint = StudioGreen)
                        Spacer(Modifier.width(6.dp))
                        Text("Preview MP4")
                    }
                    OutlinedButton(
                        onClick = { onShareToYouTubeApp(readyMp4File) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_to_youtube_app_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("YouTube App")
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onRenderVideoFirst,
                    enabled = !isRenderingVideo && !isUploading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("render_preview_before_upload_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp), tint = VoiceCyan)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRenderingVideo) "Rendering MP4…" else "Render MP4 to Preview Before Upload")
                }
            }
        }
    }
}

private fun friendlyOAuthError(err: Throwable): String {
    val raw = err.localizedMessage.orEmpty()
    return when {
        raw.contains("10:") || raw.contains("DEVELOPER_ERROR", ignoreCase = true) ->
            "YouTube OAuth denied (SHA-1/package mismatch or YouTube Data API not configured in GCP project gen-lang-client-0094084672). Use 'Share to YouTube App' after rendering."
        raw.contains("access_denied", ignoreCase = true) || raw.contains("12501") ->
            "YouTube access denied. Make sure your Google account is listed as an OAuth Test User and allow the upload permission."
        else -> "YouTube connection error: ${raw.ifBlank { err.javaClass.simpleName }}"
    }
}

@Composable
private fun CopyrightShieldCard(
    short: ShortProject,
    report: CopyrightReport?,
    isChecking: Boolean,
    onRunCheck: () -> Unit,
    onApplySafeRewrite: (CopyrightReport) -> Unit,
    onSwitchToRoyaltyFree: () -> Unit,
    onModifyManually: () -> Unit
) {
    val riskColor = when (report?.riskLevel) {
        "LOW" -> StudioGreen
        "MEDIUM" -> CaptionAmber
        "HIGH" -> BroadcastRed
        else -> VoiceCyan
    }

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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (report?.riskLevel) {
                            "LOW" -> Icons.Filled.CheckCircle
                            "MEDIUM", "HIGH" -> Icons.Filled.Warning
                            else -> Icons.Filled.Shield
                        },
                        contentDescription = "Copyright shield",
                        tint = riskColor
                    )
                    Text(
                        text = "Pre-Publish Copyright Shield",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                }
                if (report != null) {
                    val isMonetizationSafe = report.riskLevel == "LOW" || !report.hasCustomMusicWarning
                    Surface(
                        color = riskColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (isMonetizationSafe && report.riskLevel == "LOW") {
                                "Safe for Monetization (${report.safetyScore}/100)"
                            } else {
                                "${report.safetyScore}/100 • ${report.riskLevel}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = riskColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        color = StudioGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (short.editConfig.customMusicFileName.isBlank()) "Safe for Monetization" else "Scan Custom Track",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (short.editConfig.customMusicFileName.isBlank()) StudioGreen else CaptionAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (report == null) {
                Text(
                    text = "Scan your Tamil/English script, news attribution, and music track before publishing to avoid reused-content or Content ID strikes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(report.summary, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                Text(
                    text = report.musicLicenseNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (report.hasCustomMusicWarning) CaptionAmber else StudioGreen
                )
                if (report.auditedAssets.isNotEmpty()) {
                    Text(
                        text = "Audited Assets: ${report.auditedAssets.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = report.disclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = CaptionAmber
                )

                if (report.issues.isNotEmpty()) {
                    report.issues.forEach { issue ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "${issue.category.uppercase()} • ${issue.severity}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (issue.severity == "HIGH") BroadcastRed else CaptionAmber
                                )
                                Text(issue.reason, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                Text(
                                    text = "Fix: ${issue.fixSuggestion}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VoiceCyan
                                )
                            }
                        }
                    }
                }

                if (report.hasCustomMusicWarning) {
                    OutlinedButton(
                        onClick = onSwitchToRoyaltyFree,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.MusicOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Switch to Royalty-Free Studio Track")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onApplySafeRewrite(report) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("apply_copyright_safe_rewrite_button")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Auto-Fix Script")
                    }
                    OutlinedButton(
                        onClick = onModifyManually,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("modify_copyright_manually_button")
                    ) {
                        Text("Edit")
                    }
                }
            }

            Button(
                onClick = onRunCheck,
                enabled = !isChecking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("check_copyright_button")
            ) {
                if (isChecking) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning for copyright risk…")
                } else {
                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (report == null) "Check Copyright Before Publish" else "Re-Check Copyright")
                }
            }
        }
    }
}

@Composable
private fun CloudAutomationExportCard(
    short: ShortProject,
    onExportProjectJson: () -> Unit,
    onCopyYaml: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val yamlPreview = remember(short.id, short.language) {
        AutomationExportHelper.buildGitHubActionsYaml(short)
    }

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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = "Cloud automation", tint = VoiceCyan)
                    Column {
                        Text(
                            text = "Cloud Automation Export",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "Export project.json & GitHub Actions FFmpeg pipeline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("toggle_yaml_preview_button")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Hide YAML workflow" else "Show YAML workflow",
                        tint = InkPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportProjectJson,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_project_json_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("project.json")
                }
                OutlinedButton(
                    onClick = onCopyYaml,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_github_actions_yaml_button")
                ) {
                    Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy YAML")
                }
            }

            if (expanded) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = yamlPreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = VoiceCyan,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendRetentionScorecardCard(
    scorecard: RetentionScorecard,
    onOptimize: () -> Unit
) {
    val gradeColor = when {
        scorecard.totalScore >= 85 -> StudioGreen
        scorecard.totalScore >= 65 -> CaptionAmber
        else -> BroadcastRed
    }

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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = "YouTube trend score", tint = gradeColor)
                    Column {
                        Text(
                            text = "YouTube Trend & Retention Check",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "${scorecard.grade} • Best post: ${scorecard.bestPostingSlot}",
                            style = MaterialTheme.typography.labelSmall,
                            color = gradeColor
                        )
                    }
                }
                Surface(
                    color = gradeColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "${scorecard.totalScore}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = gradeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (scorecard.totalScore / 100f).coerceIn(0f, 1f) },
                color = gradeColor,
                modifier = Modifier.fillMaxWidth()
            )

            scorecard.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (item.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (item.passed) StudioGreen else CaptionAmber,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.label, style = MaterialTheme.typography.labelMedium, color = InkPrimary)
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (scorecard.totalScore < 100) {
                Button(
                    onClick = onOptimize,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("optimize_youtube_trends_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-Optimize SEO & YouTube Tags")
                }
            }
        }
    }
}

@Composable
private fun AutoPilotSchedulerCard(
    config: AutoPilotScheduleConfig,
    onUpdateConfig: (AutoPilotScheduleConfig) -> Unit
) {
    val frequencies = listOf("Daily", "3x Weekly", "Weekdays")
    val timeSlots = listOf("07:30 AM IST", "01:00 PM IST", "06:30 PM IST", "09:00 PM IST")
    val categories = listOf("Trending", "Politics", "Movies", "Funny Events")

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Pilot YouTube Scheduler", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    Text(
                        text = if (config.enabled) "Active: ${config.frequency} at ${config.timeLabel} (${config.categoryLabel})"
                        else "Schedule daily Shorts drafts & prime-time YouTube uploads",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (config.enabled) StudioGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { onUpdateConfig(config.copy(enabled = it)) },
                    modifier = Modifier.testTag("autopilot_enable_switch")
                )
            }

            Text("Posting Cadence", style = MaterialTheme.typography.labelMedium, color = CaptionAmber)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                frequencies.forEach { freq ->
                    FilterChip(
                        selected = config.frequency == freq,
                        onClick = { onUpdateConfig(config.copy(frequency = freq)) },
                        label = { Text(freq, maxLines = 1) },
                        modifier = Modifier.testTag("autopilot_freq_${freq.lowercase().replace(" ", "_")}")
                    )
                }
            }

            Text("Prime Upload Slot", style = MaterialTheme.typography.labelMedium, color = CaptionAmber)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                timeSlots.take(2).forEach { slot ->
                    FilterChip(
                        selected = config.timeLabel == slot,
                        onClick = { onUpdateConfig(config.copy(timeLabel = slot)) },
                        label = { Text(slot, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                timeSlots.drop(2).forEach { slot ->
                    FilterChip(
                        selected = config.timeLabel == slot,
                        onClick = { onUpdateConfig(config.copy(timeLabel = slot)) },
                        label = { Text(slot, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text("Focus Beat", style = MaterialTheme.typography.labelMedium, color = CaptionAmber)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.take(2).forEach { cat ->
                    FilterChip(
                        selected = config.categoryLabel == cat,
                        onClick = { onUpdateConfig(config.copy(categoryLabel = cat)) },
                        label = { Text(cat, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.drop(2).forEach { cat ->
                    FilterChip(
                        selected = config.categoryLabel == cat,
                        onClick = { onUpdateConfig(config.copy(categoryLabel = cat)) },
                        label = { Text(cat, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

