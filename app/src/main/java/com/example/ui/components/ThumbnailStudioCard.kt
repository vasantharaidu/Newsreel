package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.ShortProject
import com.example.data.ThumbnailConfig
import com.example.data.ThumbnailGenerator
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor
import java.io.File

private data class ThumbnailPalettePreset(
    val label: String,
    val accentHex: Long,
    val bgTopHex: Long,
    val bgBottomHex: Long
)

private val THUMB_PALETTES = listOf(
    ThumbnailPalettePreset("Breaking Red", 0xFFE63946, 0xFF1F1118, 0xFF0B0E14),
    ThumbnailPalettePreset("Studio Amber", 0xFFFFB020, 0xFF191D29, 0xFF080B10),
    ThumbnailPalettePreset("Cyber Teal", 0xFF00C2D1, 0xFF0E1D28, 0xFF070C12)
)

@Composable
fun ThumbnailStudioCard(
    short: ShortProject,
    thumbnailConfig: ThumbnailConfig,
    lastGeneratedFile: File?,
    isGenerating: Boolean,
    onUpdateConfig: (ThumbnailConfig) -> Unit,
    onPickSubjectImage: () -> Unit,
    onGeneratePng: (ThumbnailConfig) -> Unit,
    onSharePng: (File) -> Unit
) {
    val context = LocalContext.current
    var headlineInput by remember(short.id, thumbnailConfig.headlineText) {
        mutableStateOf(thumbnailConfig.headlineText.ifBlank { short.thumbnailHook.ifBlank { short.title.take(42) } })
    }
    var subLabelInput by remember(short.id, thumbnailConfig.subLabel) {
        mutableStateOf(thumbnailConfig.subLabel.ifBlank { short.sourceName.ifBlank { "NEWSREEL STUDIO" } })
    }
    var badgeInput by remember(short.id, thumbnailConfig.badgeText) {
        mutableStateOf(thumbnailConfig.badgeText.ifBlank { short.editConfig.badgeText.ifBlank { "EXCLUSIVE" } })
    }

    val liveConfig = remember(
        thumbnailConfig, headlineInput, subLabelInput, badgeInput
    ) {
        thumbnailConfig.copy(
            headlineText = headlineInput,
            subLabel = subLabelInput,
            badgeText = badgeInput
        )
    }

    val displayTf = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.barlow_condensed) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }
    val bodyTf = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull() ?: Typeface.DEFAULT
    }
    val tamilTf = remember(context, bodyTf) {
        runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_tamil) }.getOrNull() ?: bodyTf
    }

    val previewSubjectBmp = remember(
        thumbnailConfig.subjectImageFileName,
        short.editConfig.customImageFileName,
        short.editConfig.slideshowImagesCsv
    ) {
        val imagesDir = File(context.filesDir, "images")
        val targetName = listOfNotNull(
            thumbnailConfig.subjectImageFileName.takeIf { it.isNotBlank() },
            short.editConfig.customImageFileName.takeIf { it.isNotBlank() },
            short.editConfig.slideshowImageList.firstOrNull()
        ).firstOrNull()
        val f = targetName?.let { File(imagesDir, File(it).name) }
        if (f != null && f.exists()) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            runCatching { BitmapFactory.decodeFile(f.absolutePath, opts) }.getOrNull()
        } else null
    }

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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Palette, contentDescription = "Thumbnail studio", tint = VoiceCyan)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YouTube Thumbnail Studio (1280×720)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Design bold Tamil/English thumbnails and save PNGs to Pictures/NewsReelStudio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live 16:9 Canvas Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A0D14))
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawIntoCanvas { canvas ->
                        ThumbnailGenerator.drawThumbnailCanvas(
                            canvas = canvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            short = short,
                            config = liveConfig,
                            subjectBitmap = previewSubjectBmp,
                            displayTypeface = displayTf,
                            bodyTypeface = bodyTf,
                            tamilTypeface = tamilTf
                        )
                    }
                }
            }

            // Theme Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                THUMB_PALETTES.forEachIndexed { idx, pal ->
                    FilterChip(
                        selected = liveConfig.templateIndex == idx,
                        onClick = {
                            onUpdateConfig(
                                liveConfig.copy(
                                    templateIndex = idx,
                                    accentHex = pal.accentHex,
                                    bgTopHex = pal.bgTopHex,
                                    bgBottomHex = pal.bgBottomHex
                                )
                            )
                        },
                        label = { Text(pal.label) }
                    )
                }
            }

            OutlinedTextField(
                value = headlineInput,
                onValueChange = {
                    headlineInput = it
                    onUpdateConfig(liveConfig.copy(headlineText = it))
                },
                label = { Text("Bold Thumbnail Headline (Tamil or English)") },
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(headlineInput)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thumbnail_headline_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = badgeInput,
                    onValueChange = {
                        badgeInput = it.take(18)
                        onUpdateConfig(liveConfig.copy(badgeText = badgeInput))
                    },
                    label = { Text("Badge") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = subLabelInput,
                    onValueChange = {
                        subLabelInput = it.take(32)
                        onUpdateConfig(liveConfig.copy(subLabel = subLabelInput))
                    },
                    label = { Text("Sub-Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickSubjectImage,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_thumbnail_photo_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Subject Photo")
                }

                Button(
                    onClick = {
                        onUpdateConfig(liveConfig)
                        onGeneratePng(liveConfig)
                    },
                    enabled = !isGenerating,
                    colors = ButtonDefaults.buttonColors(containerColor = VoiceCyan, contentColor = Color(0xFF04141A)),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("generate_thumbnail_png_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF04141A),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Saving…")
                    } else {
                        Text("Export 1280×720 PNG")
                    }
                }
            }

            if (lastGeneratedFile != null && lastGeneratedFile.exists()) {
                OutlinedButton(
                    onClick = { onSharePng(lastGeneratedFile) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_thumbnail_png_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp), tint = StudioGreen)
                    Spacer(Modifier.width(8.dp))
                    Text("Share Thumbnail (${lastGeneratedFile.name.take(26)})", color = StudioGreen)
                }
            }
        }
    }
}
