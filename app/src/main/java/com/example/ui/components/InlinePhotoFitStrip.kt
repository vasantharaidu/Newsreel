package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PhotoFitMode
import com.example.data.VideoEditConfig
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.VoiceCyan
import kotlin.math.roundToInt

/**
 * Compact Inline Photo Fit & Frame Strip positioned directly below VideoFramePreview.
 * Controls Full Fill, Smart Fit, Split-Screen, Ken Burns + Zoom (100%-200%), Pan X/Y, Brightness, Vignette.
 */
@Composable
fun InlinePhotoFitStrip(
    editConfig: VideoEditConfig,
    onUpdateConfig: (VideoEditConfig, Boolean) -> Unit, // (nextConfig, immediateSync)
    onPickFullPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSliders by rememberSaveable { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_photo_fit_strip")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSliders = !showSliders }
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = "Photo fit controls", tint = VoiceCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Photo Fit • ${(editConfig.photoZoom * 100).roundToInt()}% Zoom",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (showSliders) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showSliders) "Hide frame sliders" else "Show frame sliders",
                        tint = CaptionAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }

                OutlinedButton(
                    onClick = onPickFullPhoto,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("strip_add_full_photo_button")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = VoiceCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Add Full Photo", color = VoiceCyan, style = MaterialTheme.typography.labelMedium)
                }
            }

            // Mode Chips + Safe Zone toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PhotoFitMode.entries.forEach { mode ->
                    val selected = editConfig.photoFitEnum == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onUpdateConfig(editConfig.copy(photoFitMode = mode.name), true)
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoiceCyan,
                            selectedLabelColor = Color(0xFF04141A)
                        ),
                        modifier = Modifier.testTag("photo_fit_${mode.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = editConfig.showSafeZones,
                    onClick = { onUpdateConfig(editConfig.copy(showSafeZones = !editConfig.showSafeZones), true) },
                    leadingIcon = { Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Safe Zone", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioViolet.copy(alpha = 0.28f),
                        selectedLabelColor = InkPrimary
                    ),
                    modifier = Modifier.testTag("toggle_safe_zone_chip")
                )
            }

            AnimatedVisibility(visible = showSliders) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Frame Zoom & Lighting",
                            style = MaterialTheme.typography.labelMedium,
                            color = CaptionAmber
                        )
                        TextButton(
                            onClick = {
                                onUpdateConfig(
                                    editConfig.copy(
                                        photoZoom = 1.0,
                                        photoPanX = 0.0,
                                        photoPanY = 0.0,
                                        brightnessAdjust = 0.0,
                                        vignetteStrength = 0.35
                                    ),
                                    true
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Reset", color = VoiceCyan)
                        }
                    }

                    CompactSliderRow(
                        label = "Zoom",
                        valueText = "${(editConfig.photoZoom * 100).roundToInt()}%",
                        value = editConfig.photoZoom.toFloat().coerceIn(1.0f, 2.0f),
                        range = 1.0f..2.0f,
                        onValueChange = { onUpdateConfig(editConfig.copy(photoZoom = it.toDouble()), false) }
                    )
                    CompactSliderRow(
                        label = "Pan X",
                        valueText = "${(editConfig.photoPanX * 100).roundToInt()}%",
                        value = editConfig.photoPanX.toFloat().coerceIn(-1.0f, 1.0f),
                        range = -1.0f..1.0f,
                        onValueChange = { onUpdateConfig(editConfig.copy(photoPanX = it.toDouble()), false) }
                    )
                    CompactSliderRow(
                        label = "Pan Y",
                        valueText = "${(editConfig.photoPanY * 100).roundToInt()}%",
                        value = editConfig.photoPanY.toFloat().coerceIn(-1.0f, 1.0f),
                        range = -1.0f..1.0f,
                        onValueChange = { onUpdateConfig(editConfig.copy(photoPanY = it.toDouble()), false) }
                    )
                    CompactSliderRow(
                        label = "Bright",
                        valueText = "${(editConfig.brightnessAdjust * 100).roundToInt()}%",
                        value = editConfig.brightnessAdjust.toFloat().coerceIn(-0.4f, 0.4f),
                        range = -0.4f..0.4f,
                        onValueChange = { onUpdateConfig(editConfig.copy(brightnessAdjust = it.toDouble()), false) }
                    )
                    CompactSliderRow(
                        label = "Darken",
                        valueText = "${(editConfig.vignetteStrength * 100).roundToInt()}%",
                        value = editConfig.vignetteStrength.toFloat().coerceIn(0.0f, 0.9f),
                        range = 0.0f..0.9f,
                        onValueChange = { onUpdateConfig(editConfig.copy(vignetteStrength = it.toDouble()), false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            modifier = Modifier.width(46.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = VoiceCyan,
                activeTrackColor = VoiceCyan
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = InkPrimary,
            modifier = Modifier.width(38.dp)
        )
    }
}
