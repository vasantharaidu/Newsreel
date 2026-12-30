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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoiseAware
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.StudioViolet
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
    onSeek: (Float) -> Unit,
    onAutoCut: () -> Unit = {},
    onToggleDenoise: () -> Unit = {}
) {
    val cfg = short.editConfig
    val totalMs = short.audioDurationMs.coerceAtLeast(6000L)
    val clampedProgress = progress.coerceIn(0f, 1f)
    val currentMs = (clampedProgress * totalMs).toLong()
    val clipWidth = (92f * zoomScale).dp
    val activeBeatIndex = short.captions.indexOfFirst { currentMs in it.startMs..it.endMs }
        .takeIf { it >= 0 } ?: 0
    val isDenoiseOn = cfg.highPassEnabled && cfg.noiseGateLevel > 0.05

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pro_timeline_editor")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Toolbar: Timecode + Undo/Redo + Zoom
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${formatTimecode(currentMs)} / ${formatTimecode(totalMs)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = VoiceCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "4-Track Touch Timeline • ${cfg.photoFitEnum.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("timeline_undo_button")) {
                        Icon(Icons.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) InkPrimary else InkSecondary.copy(alpha = 0.35f))
                    }
                    IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("timeline_redo_button")) {
                        Icon(Icons.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) InkPrimary else InkSecondary.copy(alpha = 0.35f))
                    }
                    IconButton(
                        onClick = { onZoomChange(if (zoomScale >= 1.5f) 0.9f else zoomScale + 0.3f) },
                        modifier = Modifier.testTag("timeline_zoom_button")
                    ) {
                        Text(String.format("%.1fx", zoomScale), style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }
            }

            // Draggable Playhead Scrubber
            Slider(
                value = clampedProgress,
                onValueChange = onSeek,
                colors = SliderDefaults.colors(
                    thumbColor = VoiceCyan,
                    activeTrackColor = VoiceCyan,
                    inactiveTrackColor = StudioBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("timeline_playhead_slider")
            )

            // Quick Action Chips: Split, Delete, Auto-Cut, Denoise
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = false,
                    onClick = onSplitAtPlayhead,
                    leadingIcon = { Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp), tint = CaptionAmber) },
                    label = { Text("Split") },
                    modifier = Modifier.testTag("timeline_split_button")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        if (short.captions.size > 1) {
                            onDeleteBeat(activeBeatIndex)
                        } else {
                            onDuplicateLastBeat()
                        }
                    },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = BroadcastRed) },
                    label = { Text(if (short.captions.size > 1) "Delete" else "Add Beat") },
                    modifier = Modifier.testTag("timeline_delete_button")
                )
                FilterChip(
                    selected = false,
                    onClick = onAutoCut,
                    leadingIcon = { Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioViolet) },
                    label = { Text("Auto-Cut") },
                    modifier = Modifier.testTag("timeline_autocut_button")
                )
                FilterChip(
                    selected = isDenoiseOn,
                    onClick = onToggleDenoise,
                    leadingIcon = { Icon(Icons.Filled.NoiseAware, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isDenoiseOn) "Denoise ON" else "Denoise") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VoiceCyan.copy(alpha = 0.22f),
                        selectedLabelColor = VoiceCyan,
                        selectedLeadingIconColor = VoiceCyan
                    ),
                    modifier = Modifier.testTag("timeline_denoise_button")
                )
            }

            // Track 1: Video / Photo
            TimelineTrackRow(
                icon = Icons.Filled.VideoFile,
                label = "Video/\nPhoto",
                accent = BroadcastRed
            ) {
                val segs = short.captions.ifEmpty { listOf(CaptionSegment(0L, totalMs, short.title)) }
                segs.forEachIndexed { idx, seg ->
                    val isCurrent = currentMs in seg.startMs..seg.endMs
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(clipWidth)
                            .height(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isCurrent) BroadcastRed.copy(alpha = 0.30f) else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (isCurrent) BroadcastRed else StudioBorder, RoundedCornerShape(6.dp))
                            .clickable { onSeek((seg.startMs.toFloat() / totalMs).coerceIn(0f, 0.99f)) }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "P${idx + 1} • ${cfg.photoFitEnum.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Track 2: AI Voice (with Voice Changer, Denoise badge & Mute toggle)
            TimelineTrackRow(
                icon = Icons.Filled.GraphicEq,
                label = "AI\nVoice",
                accent = VoiceCyan,
                trailing = {
                    IconButton(onClick = onToggleVoiceMute, modifier = Modifier.testTag("timeline_voice_mute_button")) {
                        Icon(
                            imageVector = if (cfg.voiceMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = "Toggle AI voice mute",
                            tint = if (cfg.voiceMuted) BroadcastRed else VoiceCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            ) {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(VoiceCyan.copy(alpha = if (cfg.voiceMuted) 0.05f else 0.16f))
                        .border(1.dp, VoiceCyan.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = buildString {
                            append(if (short.localVoiceoverReady) "Sarvam/AI Ready" else "No Voice")
                            if (cfg.voiceChangerEnum.name != "NONE") append(" • ${cfg.voiceChangerEnum.label}")
                            if (isDenoiseOn) append(" • Denoised")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (short.localVoiceoverReady) StudioGreen else InkSecondary,
                        maxLines = 1
                    )
                    VoiceWaveformVisualizer(
                        amplitude = if (cfg.voiceMuted) 0.05f else 0.65f,
                        isActive = false,
                        barColor = VoiceCyan,
                        barCount = 22,
                        modifier = Modifier
                            .width(120.dp)
                            .height(18.dp)
                    )
                }
            }

            // Track 3: BGM Music (with Auto-Duck -14dB indicator + Mute toggle)
            TimelineTrackRow(
                icon = Icons.Filled.MusicNote,
                label = "BGM\nMusic",
                accent = StudioGreen,
                trailing = {
                    IconButton(onClick = onToggleMusicMute, modifier = Modifier.testTag("timeline_music_mute_button")) {
                        Icon(
                            imageVector = if (cfg.musicMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = "Toggle BGM music mute",
                            tint = if (cfg.musicMuted) BroadcastRed else StudioGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            ) {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioGreen.copy(alpha = if (cfg.musicMuted) 0.05f else 0.16f))
                        .border(1.dp, StudioGreen.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${cfg.musicEnum.label} ${(cfg.musicVolume * 100).toInt()}%${if (cfg.autoDuckMusic) " • DUCK 20%" else ""}",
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
                            .width(100.dp)
                            .height(16.dp)
                    )
                }
            }

            // Track 4: Captions / Ticker
            TimelineTrackRow(
                icon = Icons.Filled.Subtitles,
                label = "Captions\n/Ticker",
                accent = CaptionAmber
            ) {
                short.captions.forEachIndexed { idx, seg ->
                    val isCurrent = currentMs in seg.startMs..seg.endMs
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(clipWidth)
                            .height(34.dp)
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
                                contentDescription = "Delete caption beat",
                                tint = InkSecondary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(16.dp)
                                    .clickable { onDeleteBeat(idx) }
                            )
                        }
                    }
                }
                if (cfg.showTickerBar) {
                    Surface(
                        color = StudioViolet.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                            Text("TICKER ON", style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                        }
                    }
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
            modifier = Modifier.width(50.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 2)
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
