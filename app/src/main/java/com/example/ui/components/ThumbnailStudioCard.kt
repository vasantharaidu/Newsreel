package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.R
import com.example.data.ShortProject
import com.example.data.ThumbnailConfig
import com.example.data.ThumbnailGenerator
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class ThumbnailPalettePreset(
    val label: String,
    val accentHex: Long,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val strokeHex: Long
)

private val THUMB_PALETTES = listOf(
    ThumbnailPalettePreset("Breaking Red Alert", 0xFFFF3B30, 0xFF240B12, 0xFF090B10, 0xFF000000),
    ThumbnailPalettePreset("Yellow / Black CTR", 0xFFFFD000, 0xFF1A180D, 0xFF08090C, 0xFF000000),
    ThumbnailPalettePreset("Movie Hype Glow", 0xFF7C3AED, 0xFF1A0F2E, 0xFF090B14, 0xFF000000),
    ThumbnailPalettePreset("Shocking Reveal", 0xFF00E5FF, 0xFF0C1E2B, 0xFF070A10, 0xFFB00020),
    ThumbnailPalettePreset("Minimal Newsroom", 0xFFFFFFFF, 0xFF131A26, 0xFF0B0F17, 0xFF000000),
    ThumbnailPalettePreset("Comedy Pop", 0xFFFF6D00, 0xFF24140B, 0xFF0B0F17, 0xFF000000)
)

private val STROKE_OPTIONS = listOf(
    "Black" to 0xFF000000L,
    "Red" to 0xFFB00020L,
    "Cyan" to 0xFF00838FL,
    "Navy" to 0xFF0B1F3AL
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThumbnailStudioCard(
    short: ShortProject,
    thumbnailConfig: ThumbnailConfig,
    lastGeneratedFile: File?,
    isGenerating: Boolean,
    onUpdateConfig: (ThumbnailConfig) -> Unit,
    onPickSubjectImage: () -> Unit,
    onGeneratePng: (ThumbnailConfig) -> Unit,
    onSharePng: (File) -> Unit,
    onPickForegroundImage: () -> Unit = {},
    onAiAutoGenerate: () -> Unit = {},
    isAiGenerating: Boolean = false,
    onSetAsProjectThumbnail: (ThumbnailConfig) -> Unit = { onUpdateConfig(it) }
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

    val localSubjectBmp = remember(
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
    var fallbackSubjectBmp by remember(short.id, short.sourceImageUrl, short.backgroundPreset) {
        mutableStateOf<Bitmap?>(null)
    }
    LaunchedEffect(localSubjectBmp, short.sourceImageUrl, short.backgroundPreset) {
        if (localSubjectBmp == null) {
            val remoteUrl = short.sourceImageUrl.trim()
            val loaded = if (remoteUrl.startsWith("http", ignoreCase = true)) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val req = ImageRequest.Builder(context)
                            .data(remoteUrl)
                            .allowHardware(false)
                            .build()
                        val res = context.imageLoader.execute(req)
                        (res as? SuccessResult)?.drawable?.toBitmap()
                    }.getOrNull()
                }
            } else null
            fallbackSubjectBmp = loaded ?: withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeResource(
                        context.resources,
                        presetDrawableRes(short.presetEnum),
                        BitmapFactory.Options().apply { inSampleSize = 2 }
                    )
                }.getOrNull()
            }
        }
    }
    val previewSubjectBmp = localSubjectBmp ?: fallbackSubjectBmp

    val previewFgBmp = remember(thumbnailConfig.foregroundImageFileName) {
        val imagesDir = File(context.filesDir, "images")
        val name = thumbnailConfig.foregroundImageFileName.takeIf { it.isNotBlank() }
        val f = name?.let { File(imagesDir, File(it).name) }
        if (f != null && f.exists()) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            runCatching { BitmapFactory.decodeFile(f.absolutePath, opts) }.getOrNull()
        } else null
    }

    val isPortrait = liveConfig.aspectMode == "9:16"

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
                Icon(Icons.Filled.Palette, contentDescription = "AI Thumbnail Creator", tint = VoiceCyan)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPortrait) "Shorts Cover (1080×1920)" else "YouTube Thumbnail (1280×720)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "6 viral presets, Tamil/English stroked headline & HD PNG export",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Aspect Toggle + Gemini AI Auto-Generate (wraps cleanly on narrow mobile screens)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = !isPortrait,
                    onClick = { onUpdateConfig(liveConfig.copy(aspectMode = "16:9")) },
                    label = { Text("16:9 (1280×720)") },
                    modifier = Modifier.testTag("thumb_aspect_16_9")
                )
                FilterChip(
                    selected = isPortrait,
                    onClick = { onUpdateConfig(liveConfig.copy(aspectMode = "9:16")) },
                    label = { Text("9:16 (1080×1920)") },
                    modifier = Modifier.testTag("thumb_aspect_9_16")
                )
                Button(
                    onClick = onAiAutoGenerate,
                    enabled = !isAiGenerating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioViolet,
                        contentColor = InkPrimary,
                        disabledContainerColor = StudioViolet.copy(alpha = 0.4f),
                        disabledContentColor = InkPrimary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("thumb_ai_autogenerate_button")
                ) {
                    if (isAiGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = InkPrimary, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(if (isAiGenerating) "AI…" else "AI Auto-Generate", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Live Interactive Canvas Preview (16:9 or 9:16)
            Box(
                modifier = Modifier
                    .then(
                        if (isPortrait) {
                            Modifier
                                .heightIn(max = 320.dp)
                                .aspectRatio(9f / 16f)
                                .align(Alignment.CenterHorizontally)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        }
                    )
                    .clip(RoundedCornerShape(8.dp))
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
                            foregroundBitmap = previewFgBmp,
                            displayTypeface = displayTf,
                            bodyTypeface = bodyTf,
                            tamilTypeface = tamilTf
                        )
                    }
                }
            }

            // 6 Viral Presets
            Text("6 Viral Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    bgBottomHex = pal.bgBottomHex,
                                    strokeColorHex = pal.strokeHex
                                )
                            )
                        },
                        label = { Text(pal.label) },
                        modifier = Modifier.testTag("thumb_preset_$idx")
                    )
                }
            }

            // Viral Elements Toggles
            Text("Viral Elements", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = liveConfig.showRedArrow,
                    onClick = { onUpdateConfig(liveConfig.copy(showRedArrow = !liveConfig.showRedArrow)) },
                    label = { Text("Red Arrow") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BroadcastRed.copy(alpha = 0.25f), selectedLabelColor = InkPrimary),
                    modifier = Modifier.testTag("thumb_toggle_arrow")
                )
                FilterChip(
                    selected = liveConfig.showHighlightCircle,
                    onClick = { onUpdateConfig(liveConfig.copy(showHighlightCircle = !liveConfig.showHighlightCircle)) },
                    label = { Text("Highlight Circle") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CaptionAmber.copy(alpha = 0.25f), selectedLabelColor = CaptionAmber),
                    modifier = Modifier.testTag("thumb_toggle_circle")
                )
                FilterChip(
                    selected = liveConfig.showFireBadge,
                    onClick = { onUpdateConfig(liveConfig.copy(showFireBadge = !liveConfig.showFireBadge)) },
                    label = { Text("Fire Badge") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BroadcastRed.copy(alpha = 0.25f), selectedLabelColor = InkPrimary),
                    modifier = Modifier.testTag("thumb_toggle_fire")
                )
                FilterChip(
                    selected = liveConfig.show4kBadge,
                    onClick = { onUpdateConfig(liveConfig.copy(show4kBadge = !liveConfig.show4kBadge)) },
                    label = { Text("4K HD Badge") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = VoiceCyan.copy(alpha = 0.25f), selectedLabelColor = VoiceCyan),
                    modifier = Modifier.testTag("thumb_toggle_4k")
                )
            }

            // Text Stroke Color Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Outline:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                STROKE_OPTIONS.forEach { (label, hex) ->
                    val selected = liveConfig.strokeColorHex == hex
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(hex))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) VoiceCyan else Color.White.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { onUpdateConfig(liveConfig.copy(strokeColorHex = hex)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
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

            // Photo Pickers Row (Full-Bleed Background + Foreground Person)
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
                    Text("BG Photo", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onPickForegroundImage,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_thumbnail_foreground_button")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Person Cutout", maxLines = 1)
                }
            }

            // Action Buttons: Set as Project Thumbnail + Download HD PNG
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onSetAsProjectThumbnail(liveConfig) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("set_project_thumbnail_button")
                ) {
                    Icon(Icons.Filled.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp), tint = StudioGreen)
                    Spacer(Modifier.width(6.dp))
                    Text("Set Project Cover", color = StudioGreen, maxLines = 1)
                }

                Button(
                    onClick = {
                        onUpdateConfig(liveConfig)
                        onGeneratePng(liveConfig)
                    },
                    enabled = !isGenerating,
                    colors = ButtonDefaults.buttonColors(containerColor = VoiceCyan, contentColor = Color(0xFF04141A)),
                    modifier = Modifier
                        .weight(1.1f)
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
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Download HD PNG", maxLines = 1)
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
