package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppWorkspaceSettings
import com.example.data.RenderRecoveryCheckpoint
import com.example.data.ShortProject
import com.example.data.ShortStatus
import com.example.data.UiState
import com.example.data.YouTubeChannelInfo
import com.example.ui.components.LiveSignalBadge
import com.example.ui.components.StudioAsyncBanner
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@Composable
fun HomeDashboardScreen(
    channelHandle: String,
    shortsState: UiState<List<ShortProject>>,
    activeShort: ShortProject?,
    settings: AppWorkspaceSettings,
    youTubeChannel: YouTubeChannelInfo?,
    renderCheckpoint: RenderRecoveryCheckpoint?,
    onOpenDiscover: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenYouTubeStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectProject: (String) -> Unit,
    onResumeInterruptedRender: (RenderRecoveryCheckpoint) -> Unit,
    onDismissCheckpoint: () -> Unit
) {
    val projects = (shortsState as? UiState.Success)?.data.orEmpty()
    val drafts = projects.filter { it.statusEnum != ShortStatus.EXPORTED }
    val exportedCount = projects.count { it.statusEnum == ShortStatus.EXPORTED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
            ) {
                StudioAsyncBanner(
                    drawableRes = R.drawable.img_studio_hero,
                    contentDescription = "NewsReel Studio broadcast desk",
                    aspectRatio = 16f / 7.8f
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xEB0B0E14), Color(0x990B0E14), Color(0x330B0E14))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiveSignalBadge(
                            label = if (settings.guidedBeginnerMode) "Guided Studio" else "Pro Studio",
                            dotColor = StudioGreen
                        )
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Open Settings", tint = InkPrimary)
                        }
                    }
                    Column {
                        Text(
                            text = "NEWSREEL STUDIO",
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "$channelHandle • ${projects.size} projects • $exportedCount exported • ${youTubeChannel?.title ?: "YouTube not linked"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Render Crash Recovery Banner
        if (renderCheckpoint != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, tint = CaptionAmber)
                            Text(
                                text = "Interrupted Export Found (${renderCheckpoint.progressPercent}%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "${renderCheckpoint.shortTitle} (${renderCheckpoint.formatName}) stopped before finishing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onResumeInterruptedRender(renderCheckpoint) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Resume Render")
                            }
                            OutlinedButton(
                                onClick = onDismissCheckpoint,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        // Guided 7-Step Beginner Checklist (when Guided Mode is enabled)
        if (settings.guidedBeginnerMode) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Beginner Guided Workflow",
                            style = MaterialTheme.typography.titleMedium,
                            color = CaptionAmber
                        )
                        val step1Done = projects.isNotEmpty()
                        val step2Done = activeShort?.localVoiceoverReady == true
                        val step3Done = activeShort?.statusEnum == ShortStatus.EXPORTED
                        GuidedStepRow("1. Discover news & verify multi-source facts", step1Done, onOpenDiscover)
                        GuidedStepRow("2. Edit 8-part script, storyboard & slides", step1Done, onOpenStudio)
                        GuidedStepRow("3. Generate Tamil / English human voiceover", step2Done, onOpenVoice)
                        GuidedStepRow("4. Copyright check, thumbnail & YouTube publish", step3Done, onOpenYouTubeStudio)
                    }
                }
            }
        }

        // 7-Workspace Quick Navigation Grid
        item {
            StudioSectionHeader(
                title = "Studio Workspaces",
                subtitle = "Jump directly to research, editing, voice, or publishing"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkspaceTile(
                        title = "Discover News",
                        subtitle = "11 categories, URL & PDF",
                        icon = Icons.Filled.Newspaper,
                        accent = BroadcastRed,
                        onClick = onOpenDiscover,
                        modifier = Modifier.weight(1f).testTag("home_tile_discover")
                    )
                    WorkspaceTile(
                        title = "Create & Edit",
                        subtitle = "8-part script & storyboard",
                        icon = Icons.Filled.AutoAwesome,
                        accent = CaptionAmber,
                        onClick = onOpenStudio,
                        modifier = Modifier.weight(1f).testTag("home_tile_studio")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkspaceTile(
                        title = "AI Voiceover",
                        subtitle = "Tamil & EN sentence regen",
                        icon = Icons.Filled.GraphicEq,
                        accent = VoiceCyan,
                        onClick = onOpenVoice,
                        modifier = Modifier.weight(1f).testTag("home_tile_voice")
                    )
                    WorkspaceTile(
                        title = "My Projects",
                        subtitle = "${projects.size} saved • versions",
                        icon = Icons.Filled.FolderOpen,
                        accent = StudioGreen,
                        onClick = onOpenProjects,
                        modifier = Modifier.weight(1f).testTag("home_tile_projects")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkspaceTile(
                        title = "YouTube Studio",
                        subtitle = "Upload, schedule & stats",
                        icon = Icons.Filled.VideoLibrary,
                        accent = BroadcastRed,
                        onClick = onOpenYouTubeStudio,
                        modifier = Modifier.weight(1f).testTag("home_tile_youtube")
                    )
                    WorkspaceTile(
                        title = "Settings",
                        subtitle = if (settings.darkThemeEnabled) "Dark theme • 1080p/4K" else "Light theme • 1080p/4K",
                        icon = Icons.Filled.Settings,
                        accent = CaptionAmber,
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f).testTag("home_tile_settings")
                    )
                }
            }
        }

        // Continue Active / Recent Drafts
        if (activeShort != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Continue Active Project", style = MaterialTheme.typography.labelLarge, color = CaptionAmber)
                            Text(activeShort.estimatedMinutesLabel, style = MaterialTheme.typography.labelSmall, color = VoiceCyan)
                        }
                        Text(
                            text = activeShort.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenStudio,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Editor")
                            }
                            OutlinedButton(
                                onClick = onOpenYouTubeStudio,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Publish")
                            }
                        }
                    }
                }
            }
        }

        if (drafts.isNotEmpty()) {
            item {
                StudioSectionHeader(
                    title = "In-Progress Drafts",
                    subtitle = "Tap any draft to reopen directly in the Studio Editor"
                )
            }
            items(drafts.take(5), key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectProject(item.id)
                            onOpenStudio()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.languageEnum.shortLabel} • ${item.statusEnum.label} • ${item.wordCount} words",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = item.videoFormatMode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidedStepRow(
    label: String,
    done: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (done) StudioGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (done) "Ready" else "Open →",
            style = MaterialTheme.typography.labelSmall,
            color = if (done) StudioGreen else VoiceCyan,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun WorkspaceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
