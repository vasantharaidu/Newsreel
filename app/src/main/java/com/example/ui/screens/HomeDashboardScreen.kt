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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppWorkspaceSettings
import com.example.data.RenderRecoveryCheckpoint
import com.example.data.ShortProject
import com.example.data.ShortStatus
import com.example.data.UiState
import com.example.data.YouTubeChannelInfo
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Clean Top Studio Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NewsReel Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$channelHandle • ${projects.size} local • $exportedCount exported",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Open Settings",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Render Crash Recovery Banner (only if interrupted render exists)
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
                                text = "Resume Unfinished Export (${renderCheckpoint.progressPercent}%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "${renderCheckpoint.shortTitle} stopped mid-render.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onResumeInterruptedRender(renderCheckpoint) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Resume Export")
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

        // Primary Action Hero Card: 1-2-3 Simple Creation Flow
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF1A1F2E),
                                Color(0xFF121722),
                                Color(0xFF231317)
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Make a News Video in 3 Steps",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary
                        )
                        Surface(
                            color = StudioGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                text = youTubeChannel?.title ?: "On-Device",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioGreen,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Clean 3-Step Visual Pill Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val step1Done = projects.isNotEmpty()
                        val step2Done = activeShort?.localVoiceoverReady == true
                        val step3Done = activeShort?.statusEnum == ShortStatus.EXPORTED

                        WorkflowStepChip(
                            stepNumber = "1",
                            label = "Pick News",
                            done = step1Done,
                            onClick = onOpenDiscover,
                            modifier = Modifier.weight(1f)
                        )
                        WorkflowStepChip(
                            stepNumber = "2",
                            label = "Edit & Voice",
                            done = step2Done,
                            onClick = onOpenStudio,
                            modifier = Modifier.weight(1f)
                        )
                        WorkflowStepChip(
                            stepNumber = "3",
                            label = "Export",
                            done = step3Done,
                            onClick = onOpenYouTubeStudio,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = onOpenDiscover,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroadcastRed,
                            contentColor = InkPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("home_create_video_button")
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Create New Video from News", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // Active Project Quick Resume Card
        if (activeShort != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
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
                            Text(
                                text = "Current Project",
                                style = MaterialTheme.typography.labelLarge,
                                color = CaptionAmber
                            )
                            Surface(
                                color = if (activeShort.localVoiceoverReady) StudioGreen.copy(alpha = 0.16f)
                                else CaptionAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text(
                                    text = if (activeShort.localVoiceoverReady) "Voice Ready • ${activeShort.estimatedMinutesLabel}"
                                    else "Needs Voiceover",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeShort.localVoiceoverReady) StudioGreen else CaptionAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = activeShort.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenStudio,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Video", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenVoice,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = "Open voice", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Voice", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenYouTubeStudio,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Open export", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Recent Local Drafts
        if (drafts.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioSectionHeader(
                        title = "Recent Drafts",
                        subtitle = "Stored on your device — tap to edit",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onOpenProjects,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("All (${projects.size})")
                    }
                }
            }
            items(drafts.take(4), key = { it.id }) { item ->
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
                            .padding(14.dp),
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
                                text = "${item.languageEnum.shortLabel} • ${item.statusEnum.label} • ${item.estimatedMinutesLabel}",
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
        } else if (projects.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No projects yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap 'Create New Video from News' above to pick a headline or paste any article link or PDF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepChip(
    stepNumber: String,
    label: String,
    done: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (done) StudioGreen.copy(alpha = 0.16f) else Color(0xFF23293A),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = StudioGreen,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(VoiceCyan.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = VoiceCyan
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (done) StudioGreen else InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
