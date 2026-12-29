package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CaptionSegment
import com.example.data.ShortProject
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@Composable
fun ProTimelineEditor(
    short: ShortProject,
    progress: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    zoomScale: Float,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onDuplicateLastBeat: () -> Unit,
    onDeleteBeat: (Int) -> Unit,
    onToggleVoiceMute: () -> Unit,
    onToggleMusicMute: () -> Unit,
    onSeek: (Float) -> Unit
) {
    val cfg = short.editConfig
    val totalMs = short.audioDurationMs.coerceAtLeast(6000L)
    val currentMs = (progress * totalMs).toLong()
    val clipWidth = (92f * zoomScale).dp

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Toolbar: Timecode + Undo/Redo + Split/Duplicate + Zoom
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatTimecode(currentMs)} / ${formatTimecode(totalMs)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = VoiceCyan
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("timeline_undo_button")) {
                        Icon(Icons.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) InkPrimary else InkSecondary.copy(alpha = 0.35f))
                    }
                    IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("timeline_redo_button")) {
                        Icon(Icons.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) InkPrimary else InkSecondary.copy(alpha = 0.35f))
                    }
                    IconButton(onClick = onSplitAtPlayhead, modifier = Modifier.testTag("timeline_split_button")) {
                        Icon(Icons.Filled.ContentCut, contentDescription = "Split clip at playhead", tint = CaptionAmber)
                    }
                    IconButton(onClick = onDuplicateLastBeat, modifier = Modifier.testTag("timeline_duplicate_button")) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate last beat", tint = InkPrimary)
                    }
                    IconButton(onClick = { onZoomChange(if (zoomScale >= 1.5f) 0.9f else zoomScale + 0.3f) }) {
                        Text("${String.format("%.1fx", zoomScale)}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }
            }

            // Track 1: Video / Scenes
            TimelineTrackRow(
                icon = Icons.Filled.VideoFile,
                label = "Video",
                accent = BroadcastRed
            ) {
                val segs = short.captions.ifEmpty { listOf(CaptionSegment(0L, totalMs, short.title)) }
                segs.forEachIndexed { idx, seg ->
                    val isCurrent = currentMs in seg.startMs..seg.endMs
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(clipWidth)
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isCurrent) BroadcastRed.copy(alpha = 0.32f) else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (isCurrent) BroadcastRed else StudioBorder, RoundedCornerShape(6.dp))
                            .clickable { onSeek((seg.startMs.toFloat() / totalMs).coerceIn(0f, 0.99f)) }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "S${idx + 1} • ${cfg.motionEnum.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Track 2: Transitions & Filters
            TimelineTrackRow(
                icon = Icons.Filled.ViewCarousel,
                label = "FX",
                accent = CaptionAmber
            ) {
                Surface(
                    color = CaptionAmber.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "${cfg.transitionEnum.label} • Filter: ${cfg.filterEnum.label} • ${cfg.templateEnum.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CaptionAmber,
                            maxLines = 1
                        )
                    }
                }
            }

            // Track 3: Overlays & Badges
            TimelineTrackRow(
                icon = Icons.Filled.ViewCarousel,
                label = "Badge",
                accent = Color(cfg.templateEnum.accentHex)
            ) {
                Surface(
                    color = Color(cfg.templateEnum.accentHex).copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Badge: ${cfg.badgeText.ifBlank { "NONE" }}  •  Ticker: ${if (cfg.showTickerBar) "ON" else "OFF"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Track 4: Captions (Tamil & English)
            TimelineTrackRow(
                icon = Icons.Filled.Subtitles,
                label = "Caps",
                accent = CaptionAmber
            ) {
                short.captions.forEachIndexed { idx, seg ->
                    val isCurrent = currentMs in seg.startMs..seg.endMs
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(clipWidth)
                            .height(32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isCurrent) CaptionAmber.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (isCurrent) CaptionAmber else StudioBorder, RoundedCornerShape(6.dp))
                            .clickable { onSeek((seg.startMs.toFloat() / totalMs).coerceIn(0f, 0.99f)) }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = seg.text,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (short.captions.size > 1) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete beat",
                                tint = InkSecondary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(16.dp)
                                    .clickable { onDeleteBeat(idx) }
                            )
                        }
                    }
                }
            }

            // Track 5: Voiceover Audio (with Mute toggle + Waveform)
            TimelineTrackRow(
                icon = Icons.Filled.GraphicEq,
                label = "Voice",
                accent = VoiceCyan,
                trailing = {
                    IconButton(onClick = onToggleVoiceMute) {
                        Icon(
                            imageVector = if (cfg.voiceMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = "Toggle voice mute",
                            tint = if (cfg.voiceMuted) BroadcastRed else VoiceCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(VoiceCyan.copy(alpha = if (cfg.voiceMuted) 0.05f else 0.16f))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (short.localVoiceoverReady) "VO Ready" else "No VO",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (short.localVoiceoverReady) StudioGreen else InkSecondary
                    )
                    VoiceWaveformVisualizer(
                        amplitude = if (cfg.voiceMuted) 0.05f else 0.65f,
                        isActive = false,
                        barColor = VoiceCyan,
                        barCount = 24,
                        modifier = Modifier
                            .width(160.dp)
                            .height(18.dp)
                    )
                }
            }

            // Track 6: Background Music & SFX (with Auto-Duck pill + Mute toggle)
            TimelineTrackRow(
                icon = Icons.Filled.MusicNote,
                label = "Music",
                accent = StudioGreen,
                trailing = {
                    IconButton(onClick = onToggleMusicMute) {
                        Icon(
                            imageVector = if (cfg.musicMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = "Toggle music mute",
                            tint = if (cfg.musicMuted) BroadcastRed else StudioGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            ) {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioGreen.copy(alpha = if (cfg.musicMuted) 0.05f else 0.16f))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${cfg.musicEnum.label} ${(cfg.musicVolume * 100).toInt()}%${if (cfg.autoDuckMusic) " • DUCK" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkPrimary,
                        maxLines = 1
                    )
                    VoiceWaveformVisualizer(
                        amplitude = if (cfg.musicMuted) 0.05f else 0.4f,
                        isActive = false,
                        barColor = StudioGreen,
                        barCount = 18,
                        modifier = Modifier
                            .width(110.dp)
                            .height(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineTrackRow(
    icon: ImageVector,
    label: String,
    accent: Color,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.width(42.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
        if (trailing != null) {
            trailing()
        }
    }
}

private fun formatTimecode(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000.0
    val mins = (totalSec / 60).toInt()
    val secs = totalSec % 60
    return String.format("%02d:%04.1f", mins, secs)
}
