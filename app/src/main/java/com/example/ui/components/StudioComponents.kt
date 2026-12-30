package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.clickable
import androidx.core.content.res.ResourcesCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BackgroundPreset
import com.example.data.CaptionAnimation
import com.example.data.CaptionFontStyle
import com.example.data.CaptionPosition
import com.example.data.ImagePositionMode
import com.example.data.MotionGraphicsRenderer
import com.example.data.PhotoFitMode
import com.example.data.PresentationSlide
import com.example.data.PresentationSlideEngine
import com.example.data.ProjectWorkspaceData
import com.example.data.SceneMotion
import com.example.data.ShortProject
import com.example.data.StoryboardScene
import com.example.data.StoryboardVisualType
import com.example.data.VideoLayoutStyle
import com.example.data.YouTubeFormat
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun LiveSignalBadge(
    label: String,
    modifier: Modifier = Modifier,
    dotColor: Color = BroadcastRed
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    Surface(
        modifier = modifier,
        color = dotColor.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, dotColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = InkPrimary
            )
        }
    }
}

@Composable
fun StudioSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 2.dp)
            )
        }
    }
}

@Composable
fun StudioEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = CircleShape,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun VoiceWaveformVisualizer(
    amplitude: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = VoiceCyan,
    barCount: Int = 26
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase"
    )
    Canvas(modifier = modifier) {
        val gap = size.width / barCount
        val barW = gap * 0.56f
        for (i in 0 until barCount) {
            val base = if (isActive) {
                val dynamic = abs(sin(phase + i * 0.45f))
                (0.20f + 0.72f * (dynamic * (0.4f + amplitude * 0.85f))).coerceIn(0.14f, 1f)
            } else {
                0.15f + 0.25f * abs(sin(i * 0.65f))
            }
            val barH = size.height * base
            drawRoundRect(
                color = barColor.copy(alpha = if (isActive) 0.95f else 0.4f),
                topLeft = Offset(i * gap + (gap - barW) / 2f, (size.height - barH) / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
fun StudioAsyncBanner(
    drawableRes: Int,
    contentDescription: String,
    aspectRatio: Float,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
    )
}

fun presetDrawableRes(preset: BackgroundPreset): Int = when (preset) {
    BackgroundPreset.BREAKING -> R.drawable.img_news_bg_breaking
    BackgroundPreset.TECH -> R.drawable.img_news_bg_tech
    BackgroundPreset.STUDIO -> R.drawable.img_studio_hero
    BackgroundPreset.SPORTS -> R.drawable.img_news_bg_sports
    BackgroundPreset.CINEMA -> R.drawable.img_news_bg_cinema
    BackgroundPreset.BUSINESS -> R.drawable.img_news_bg_business
}

@Composable
fun VideoFramePreview(
    short: ShortProject,
    format: YouTubeFormat,
    channelHandle: String,
    isPlaying: Boolean,
    previewProgress: Float,
    modifier: Modifier = Modifier,
    workspace: ProjectWorkspaceData? = null,
    onPickPhoto: (() -> Unit)? = null
) {
    val cfg = short.editConfig
    val accent = Color(cfg.accentColorEnum.hex)
    val bgRes = presetDrawableRes(short.presetEnum)
    val context = androidx.compose.ui.platform.LocalContext.current
    val imagesDir = androidx.compose.runtime.remember(context) {
        java.io.File(context.filesDir, "images")
    }
    fun safeImageFile(name: String): java.io.File? {
        if (name.isBlank()) return null
        val file = java.io.File(imagesDir, java.io.File(name).name)
        val ok = runCatching {
            file.canonicalPath.startsWith(imagesDir.canonicalPath + java.io.File.separator)
        }.getOrDefault(false)
        return file.takeIf { ok && it.exists() }
    }

    val customBgFile = androidx.compose.runtime.remember(cfg.customImageFileName) {
        safeImageFile(cfg.customImageFileName)
    }
    val slideshowFiles = androidx.compose.runtime.remember(cfg.slideshowImagesCsv, cfg.slideshowEnabled) {
        if (!cfg.slideshowEnabled) emptyList()
        else cfg.slideshowImageList.mapNotNull { safeImageFile(it) }
    }
    val brandLogoFile = androidx.compose.runtime.remember(cfg.brandLogoFileName, cfg.brandWatermarkEnabled) {
        if (!cfg.brandWatermarkEnabled) null
        else safeImageFile(cfg.brandLogoFileName)
    }
    val ratio = when (format) {
        YouTubeFormat.SHORTS_9_16 -> 9f / 16f
        YouTubeFormat.LANDSCAPE_16_9 -> 16f / 9f
        YouTubeFormat.SQUARE_1_1 -> 1f
        YouTubeFormat.PORTRAIT_4_5 -> 4f / 5f
    }

    val totalMs = (short.captions.lastOrNull()?.endMs ?: short.audioDurationMs).coerceAtLeast(4000L)
    val simTimeMs = (previewProgress * totalMs).toLong()
    val activeSeg = short.captions.firstOrNull { simTimeMs in it.startMs..it.endMs }
        ?: short.captions.firstOrNull()
    val segDur = ((activeSeg?.endMs ?: 3000L) - (activeSeg?.startMs ?: 0L)).coerceAtLeast(400L).toFloat()
    val segProg = if (activeSeg != null) ((simTimeMs - activeSeg.startMs).toFloat() / segDur).coerceIn(0f, 1f) else 1f
    val animT = if (isPlaying) (segProg / 0.25f).coerceIn(0f, 1f) else 1f

    val motionZoom = when (cfg.photoFitEnum) {
        PhotoFitMode.KEN_BURNS -> 1.04f + 0.16f * previewProgress
        else -> when (cfg.motionEnum) {
            SceneMotion.KEN_BURNS_ZOOM -> 1f + 0.10f * previewProgress
            SceneMotion.PAN_DRIFT -> 1.10f
            SceneMotion.PULSE_BEATS -> 1.03f + 0.04f * abs(sin(simTimeMs / 400.0)).toFloat()
            SceneMotion.STATIC_CLEAN -> 1f
        }
    }
    val bgScale = (motionZoom * cfg.photoZoom.toFloat().coerceIn(1.0f, 2.0f)).coerceIn(1.0f, 2.4f)
    val motionPanX = when {
        cfg.photoFitEnum == PhotoFitMode.KEN_BURNS -> -24f + 48f * previewProgress
        cfg.motionEnum == SceneMotion.PAN_DRIFT -> -18f + 36f * previewProgress
        else -> 0f
    }
    val bgOffsetX = motionPanX + (cfg.photoPanX.toFloat().coerceIn(-1f, 1f) * 120f)
    val bgOffsetY = cfg.photoPanY.toFloat().coerceIn(-1f, 1f) * 120f
    val vignette = cfg.vignetteStrength.toFloat().coerceIn(0f, 0.9f)

    val displayCaption = if (activeSeg != null) {
        when (cfg.animationEnum) {
            CaptionAnimation.TYPEWRITER -> {
                if (isPlaying) {
                    activeSeg.text.take((activeSeg.text.length * (segProg / 0.65f).coerceIn(0.2f, 1f)).toInt().coerceAtLeast(1))
                } else activeSeg.text
            }
            else -> activeSeg.text
        }
    } else short.hook.ifBlank { short.title }

    val captionScaleAnim = when (cfg.animationEnum) {
        CaptionAnimation.POP_SCALE -> 0.88f + 0.12f * animT
        else -> 1f
    }
    val captionOffsetY = when (cfg.animationEnum) {
        CaptionAnimation.SLIDE_UP -> (1f - animT) * 24f
        else -> 0f
    }
    val captionAlpha = when (cfg.animationEnum) {
        CaptionAnimation.FADE_GLOW -> (0.35f + 0.65f * animT)
        else -> 1f
    }

    val previewPainter = if (LocalInspectionMode.current) painterResource(bgRes) else null

    val activeSceneIndex = androidx.compose.runtime.remember(simTimeMs, short.captions, slideshowFiles.size) {
        if (slideshowFiles.isEmpty()) 0
        else {
            val segIdx = short.captions.indexOfFirst { simTimeMs in it.startMs..it.endMs }
            val fallbackIdx = (previewProgress * slideshowFiles.size).toInt()
            val idx = if (segIdx >= 0) segIdx else fallbackIdx
            idx.coerceAtLeast(0) % slideshowFiles.size
        }
    }
    val storyboard = workspace?.storyboard.orEmpty()
    val activeScene: StoryboardScene? = androidx.compose.runtime.remember(storyboard, previewProgress) {
        if (storyboard.isEmpty()) null
        else {
            val idx = (previewProgress * storyboard.size).toInt().coerceIn(0, storyboard.lastIndex)
            storyboard[idx]
        }
    }
    val activeSlide: PresentationSlide? = androidx.compose.runtime.remember(activeScene, workspace?.slides) {
        val sid = activeScene?.slideId.orEmpty()
        if (sid.isBlank()) null else workspace?.slides.orEmpty().firstOrNull { it.id == sid }
    }
    val sceneProgress = androidx.compose.runtime.remember(previewProgress, storyboard.size) {
        val count = storyboard.size.coerceAtLeast(1)
        ((previewProgress * count) % 1f).coerceIn(0f, 1f)
    }
    val sceneImgFile = androidx.compose.runtime.remember(activeScene?.localImageFileName) {
        safeImageFile(activeScene?.localImageFileName.orEmpty())
    }
    val liveArticleUrl = short.sourceImageUrl.takeIf { it.startsWith("https://") }
    val activeBgModel: Any = sceneImgFile
        ?: slideshowFiles.getOrNull(activeSceneIndex)
        ?: customBgFile
        ?: liveArticleUrl
        ?: bgRes

    val displayTypeface = androidx.compose.runtime.remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.barlow_condensed) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }
    val bodyTypeface = androidx.compose.runtime.remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull() ?: Typeface.DEFAULT
    }
    val tamilTypeface = androidx.compose.runtime.remember(context, bodyTypeface) {
        runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_tamil) }.getOrNull() ?: bodyTypeface
    }

    val colorGradeFilter = androidx.compose.runtime.remember(
        cfg.brightnessAdjust,
        cfg.contrastAdjust,
        cfg.saturationAdjust
    ) {
        val b = (cfg.brightnessAdjust.toFloat().coerceIn(-0.4f, 0.4f)) * 255f
        val c = cfg.contrastAdjust.toFloat().coerceIn(0.6f, 1.5f)
        val s = cfg.saturationAdjust.toFloat().coerceIn(0.2f, 1.8f)
        val isNeutral = kotlin.math.abs(b) < 1f && kotlin.math.abs(c - 1f) < 0.02f && kotlin.math.abs(s - 1f) < 0.02f
        if (isNeutral) null
        else {
            val satMatrix = ColorMatrix().apply { setToSaturation(s) }
            val translate = (-0.5f * c + 0.5f) * 255f + b
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            contrastMatrix.timesAssign(satMatrix)
            ColorFilter.colorMatrix(contrastMatrix)
        }
    }
    val overlayAlpha = cfg.overlayOpacity.toFloat().coerceIn(0.15f, 1f)

    // Full-bleed edge-to-edge rectangular canvas (0.dp radius, zero circular photos)
    Box(
        modifier = modifier
            .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f)
            .clipToBounds()
            .background(StudioObsidian)
            .border(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        androidx.compose.animation.Crossfade(
            targetState = activeBgModel,
            animationSpec = tween(durationMillis = 550),
            label = "slideshow_crossfade"
        ) { model ->
            when (cfg.photoFitEnum) {
                PhotoFitMode.SMART_FIT -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Blurred full-bleed backdrop
                        AsyncImage(
                            model = model,
                            contentDescription = null,
                            placeholder = previewPainter,
                            error = painterResource(bgRes),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(22.dp)
                                .alpha(0.65f)
                        )
                        // Sharp centered rectangular photo
                        AsyncImage(
                            model = model,
                            contentDescription = "News video photo preview",
                            placeholder = previewPainter,
                            error = painterResource(bgRes),
                            contentScale = ContentScale.Fit,
                            colorFilter = colorGradeFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = bgScale
                                    scaleY = bgScale
                                    translationX = bgOffsetX
                                    translationY = bgOffsetY
                                }
                        )
                    }
                }
                PhotoFitMode.SPLIT_SCREEN -> {
                    if (format == YouTubeFormat.LANDSCAPE_16_9) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = model,
                                contentDescription = "Split screen news photo",
                                placeholder = previewPainter,
                                error = painterResource(bgRes),
                                contentScale = ContentScale.Crop,
                                colorFilter = colorGradeFilter,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clipToBounds()
                                    .graphicsLayer {
                                        scaleX = bgScale
                                        scaleY = bgScale
                                        translationX = bgOffsetX
                                        translationY = bgOffsetY
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(Color(0xFF0E1522))
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = model,
                                contentDescription = "Split screen news photo",
                                placeholder = previewPainter,
                                error = painterResource(bgRes),
                                contentScale = ContentScale.Crop,
                                colorFilter = colorGradeFilter,
                                modifier = Modifier
                                    .weight(1.05f)
                                    .fillMaxWidth()
                                    .clipToBounds()
                                    .graphicsLayer {
                                        scaleX = bgScale
                                        scaleY = bgScale
                                        translationX = bgOffsetX
                                        translationY = bgOffsetY
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E1522))
                            )
                        }
                    }
                }
                PhotoFitMode.FULL_FILL, PhotoFitMode.KEN_BURNS -> {
                    AsyncImage(
                        model = model,
                        contentDescription = "Full-bleed news video photo",
                        placeholder = previewPainter,
                        error = painterResource(bgRes),
                        contentScale = ContentScale.Crop,
                        colorFilter = colorGradeFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = bgScale
                                scaleY = bgScale
                                translationX = bgOffsetX
                                translationY = bgOffsetY
                            }
                    )
                }
            }
        }

        val filterOverlay = when (cfg.filterEnum) {
            com.example.data.ColorFilterPreset.CINEMA_WARM -> Color(0x28FF8A00)
            com.example.data.ColorFilterPreset.COOL_NEWS -> Color(0x2800B4D8)
            com.example.data.ColorFilterPreset.HIGH_CONTRAST -> Color(0x22000000)
            com.example.data.ColorFilterPreset.VIGNETTE -> Color(0x40000000)
            com.example.data.ColorFilterPreset.NONE -> Color.Transparent
        }

        val effectiveVignette = (overlayAlpha * 0.55f + vignette * 0.65f).coerceIn(0.15f, 0.95f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = (0.72f * effectiveVignette).coerceIn(0.15f, 0.92f)),
                            Color.Black.copy(alpha = (0.30f * effectiveVignette).coerceIn(0.05f, 0.65f)),
                            Color.Black.copy(alpha = (0.88f * effectiveVignette).coerceIn(0.25f, 0.95f))
                        )
                    )
                )
        )

        if (filterOverlay != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(filterOverlay)
            )
        }

        // Top template accent bar
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(4.dp)
                .background(Color(cfg.templateEnum.accentHex))
        )

        // Top Broadcast Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val badgeLabel = cfg.badgeText.ifBlank { short.category.take(12) }
            LiveSignalBadge(
                label = badgeLabel,
                dotColor = Color(cfg.templateEnum.accentHex)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (brandLogoFile != null) {
                    AsyncImage(
                        model = brandLogoFile,
                        contentDescription = "Channel logo watermark",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .border(1.dp, InkPrimary.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                    )
                }
                Text(
                    text = "$channelHandle • ${format.ratioLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Subtle slideshow scene counter pill when multi-scene slideshow is active
        if (slideshowFiles.size > 1) {
            Surface(
                color = StudioObsidian.copy(alpha = 0.68f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 42.dp, end = 12.dp)
            ) {
                Text(
                    text = "Scene ${activeSceneIndex + 1}/${slideshowFiles.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VoiceCyan,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // Source Credit Badge (when enabled and present)
        if (cfg.showSourceCredit && short.sourceName.isNotBlank()) {
            Surface(
                color = StudioObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 42.dp, start = 12.dp)
            ) {
                Text(
                    text = "Source: ${short.sourceName.take(24)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // AI Reconstruction disclosure pill when storyboard marks current scene as synthetic/reconstructed
        if (activeScene?.isAiReconstruction == true) {
            Surface(
                color = StudioObsidian.copy(alpha = 0.84f),
                shape = RoundedCornerShape(99.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CaptionAmber.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 68.dp, start = 12.dp)
            ) {
                Text(
                    text = "AI RECONSTRUCTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = CaptionAmber,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // Storyboard mode chip
        if (activeScene != null) {
            Surface(
                color = StudioObsidian.copy(alpha = 0.74f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 68.dp, end = 12.dp)
            ) {
                Text(
                    text = "${activeScene.visualType.label} • ${activeScene.imagePosition.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VoiceCyan,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // Intro / Outro Broadcast Bumper indicator during preview playback
        val showIntroBumper = cfg.introBumperEnabled && previewProgress < 0.08f
        val showOutroBumper = cfg.outroBumperEnabled && previewProgress > 0.90f
        if (showIntroBumper || showOutroBumper) {
            Surface(
                color = Color(cfg.templateEnum.accentHex).copy(alpha = 0.92f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (cfg.showTickerBar) 36.dp else 14.dp)
            ) {
                Text(
                    text = if (showIntroBumper) "INTRO • $channelHandle" else "OUTRO • SUBSCRIBE $channelHandle",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioObsidian,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        // Headline, Slide/Motion Graphic & Caption Layout
        val capPos = workspace?.captionPosition ?: CaptionPosition.BOTTOM
        val capFontChoice = workspace?.captionFontStyle ?: CaptionFontStyle.BROADCAST_BOLD
        val hasCenterSlideGraphic = activeSlide != null ||
            activeScene?.visualType == StoryboardVisualType.GLOBE_MAP_3D ||
            activeScene?.visualType == StoryboardVisualType.ANIMATION_2D

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 42.dp),
            verticalArrangement = when {
                capPos == CaptionPosition.TOP -> Arrangement.Top
                capPos == CaptionPosition.CENTER -> Arrangement.Center
                cfg.layoutEnum == VideoLayoutStyle.SPLIT_HEADLINE -> Arrangement.SpaceBetween
                cfg.layoutEnum == VideoLayoutStyle.FULL_CINEMATIC -> Arrangement.Center
                cfg.layoutEnum == VideoLayoutStyle.TICKER_BROADCAST -> Arrangement.SpaceEvenly
                else -> Arrangement.SpaceBetween
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val headlineStr = short.thumbnailHook.ifBlank { short.title }
            Text(
                text = headlineStr,
                fontFamily = if (headlineStr.any { it in '\u0B80'..'\u0BFF' }) {
                    scriptFontFamilyFor(headlineStr)
                } else {
                    BarlowCondensedFamily
                },
                fontWeight = FontWeight.Bold,
                fontSize = if (format == YouTubeFormat.LANDSCAPE_16_9) 16.sp else 19.sp,
                lineHeight = if (format == YouTubeFormat.LANDSCAPE_16_9) 19.sp else 22.sp,
                color = InkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (hasCenterSlideGraphic) {
                Spacer(Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (format == YouTubeFormat.LANDSCAPE_16_9) 118.dp else 140.dp)
                ) {
                    val rect = RectF(0f, 0f, size.width, size.height)
                    val accentInt = cfg.accentColorEnum.hex.toInt()
                    drawIntoCanvas { canvas ->
                        when {
                            activeScene?.visualType == StoryboardVisualType.GLOBE_MAP_3D && activeSlide == null -> {
                                MotionGraphicsRenderer.drawAnimatedMapRadar(
                                    canvas = canvas.nativeCanvas,
                                    bounds = rect,
                                    locationLabel = activeScene.visualPromptOrQuery.ifBlank { short.category },
                                    points = listOf(activeScene.narrationText.take(90)),
                                    progress = sceneProgress,
                                    accent = accentInt,
                                    bodyTypeface = bodyTypeface,
                                    tamilTypeface = tamilTypeface
                                )
                            }
                            activeScene?.visualType == StoryboardVisualType.ANIMATION_2D && activeSlide == null -> {
                                MotionGraphicsRenderer.drawMotion2DCallout(
                                    canvas = canvas.nativeCanvas,
                                    bounds = rect,
                                    title = activeScene.visualPromptOrQuery.ifBlank { short.category },
                                    body = activeScene.narrationText.take(110),
                                    progress = sceneProgress,
                                    accent = accentInt,
                                    displayTypeface = displayTypeface,
                                    tamilTypeface = tamilTypeface
                                )
                            }
                            activeSlide != null -> {
                                PresentationSlideEngine.drawSlide(
                                    canvas = canvas.nativeCanvas,
                                    bounds = rect,
                                    slide = activeSlide,
                                    progress = sceneProgress,
                                    displayTypeface = displayTypeface,
                                    bodyTypeface = bodyTypeface,
                                    tamilTypeface = tamilTypeface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            val speakerLabel = activeSeg?.speaker?.trim().orEmpty()
            val speakerHex = activeSeg?.speakerColorHex ?: 0L
            val speakerColor = if (speakerLabel.isNotBlank() && speakerHex != 0L) {
                Color(speakerHex)
            } else accent

            if (speakerLabel.isNotBlank()) {
                Surface(
                    color = speakerColor.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, speakerColor.copy(alpha = 0.85f)),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(speakerColor)
                        )
                        Text(
                            text = speakerLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = speakerColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val captionCardModifier = if (cfg.layoutEnum == VideoLayoutStyle.FULL_CINEMATIC) {
                Modifier
                    .fillMaxWidth()
                    .scale(captionScaleAnim)
                    .offset { IntOffset(0, captionOffsetY.roundToInt()) }
                    .alpha(captionAlpha)
            } else {
                Modifier
                    .fillMaxWidth()
                    .scale(captionScaleAnim)
                    .offset { IntOffset(0, captionOffsetY.roundToInt()) }
                    .alpha(captionAlpha)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioSurface.copy(alpha = (0.84f * overlayAlpha).coerceIn(0.25f, 0.95f)))
                    .border(1.5.dp, speakerColor.copy(alpha = 0.82f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            }

            val resolvedCapFamily = when {
                displayCaption.any { it in '\u0B80'..'\u0BFF' } -> scriptFontFamilyFor(displayCaption)
                capFontChoice == CaptionFontStyle.BROADCAST_BOLD -> BarlowCondensedFamily
                capFontChoice == CaptionFontStyle.CLEAN_SANS -> PlusJakartaSansFamily
                else -> scriptFontFamilyFor(displayCaption)
            }

            Box(modifier = captionCardModifier, contentAlignment = Alignment.Center) {
                if (cfg.karaokeCaptions && isPlaying) {
                    val words = displayCaption.split(" ").filter { it.isNotBlank() }
                    val activeWordIdx = (segProg * words.size).toInt().coerceIn(0, (words.size - 1).coerceAtLeast(0))
                    val annotated = androidx.compose.ui.text.buildAnnotatedString {
                        words.forEachIndexed { idx, w ->
                            pushStyle(
                                androidx.compose.ui.text.SpanStyle(
                                    color = if (idx == activeWordIdx) accent else InkPrimary,
                                    fontWeight = if (idx == activeWordIdx) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                            append(w)
                            if (idx < words.lastIndex) append(" ")
                            pop()
                        }
                    }
                    Text(
                        text = annotated,
                        fontFamily = resolvedCapFamily,
                        fontSize = (13.5f * cfg.captionScale.toFloat()).sp,
                        lineHeight = (19f * cfg.captionScale.toFloat()).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = displayCaption,
                        fontFamily = resolvedCapFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (13.5f * cfg.captionScale.toFloat()).sp,
                        lineHeight = (19f * cfg.captionScale.toFloat()).sp,
                        color = accent,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (cfg.showViewerQuestion && cfg.viewerQuestion.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = StudioObsidian.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(cfg.templateEnum.accentHex).copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = cfg.viewerQuestion,
                            fontFamily = scriptFontFamilyFor(cfg.viewerQuestion),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(cfg.viewerOptionA, cfg.viewerOptionB)
                                .filter { it.isNotBlank() }
                                .forEachIndexed { idx, opt ->
                                    Surface(
                                        color = if (idx == 0) accent.copy(alpha = 0.25f) else VoiceCyan.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = opt.take(18),
                                            fontFamily = scriptFontFamilyFor(opt),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = InkPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                        }
                    }
                }
            }

            if (cfg.showWaveform) {
                Spacer(Modifier.height(6.dp))
                VoiceWaveformVisualizer(
                    amplitude = if (isPlaying) 0.7f else 0.25f,
                    isActive = isPlaying,
                    barColor = VoiceCyan,
                    barCount = 20,
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(16.dp)
                )
            }
        }

        // Bottom Breaking Ticker & Progress Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            if (cfg.showTickerBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(cfg.templateEnum.accentHex))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = short.sourceHeadline,
                        fontFamily = scriptFontFamilyFor(short.sourceHeadline),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (cfg.templateEnum == com.example.data.NewsTemplate.DAILY_DIGEST_CLEAN) StudioObsidian else InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (cfg.showProgressBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(previewProgress.coerceIn(0.03f, 1f))
                            .height(4.dp)
                            .background(accent)
                    )
                }
            }
        }

        // YouTube Shorts 9:16 Safe Zone Guides Overlay
        if (cfg.showSafeZones) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 1.dp,
                        color = VoiceCyan.copy(alpha = 0.7f)
                    )
            ) {
                // Right rail UI overlap guide (Like/Comment/Share buttons)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 52.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    listOf("👍", "💬", "↗").forEach { glyph ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                                .border(1.dp, VoiceCyan.copy(alpha = 0.6f), RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = glyph, fontSize = 9.sp)
                        }
                    }
                }
                // Bottom safe zone title/subscribe warning strip
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.75f)
                        .padding(start = 8.dp, bottom = 26.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x66FF3B30))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "YT Shorts UI Safe Zone",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkPrimary
                    )
                }
            }
        }

        // Prominent Add Full Photo button on monitor
        if (onPickPhoto != null) {
            Surface(
                color = StudioObsidian.copy(alpha = 0.84f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VoiceCyan.copy(alpha = 0.8f)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = if (cfg.showTickerBar) 32.dp else 10.dp)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onPickPhoto)
                    .testTag("preview_add_full_photo_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = "Add Full Photo",
                        tint = VoiceCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Add Full Photo",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoiceCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else if (!short.localVoiceoverReady && !cfg.showSafeZones) {
            Surface(
                color = StudioObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = if (cfg.showTickerBar) 30.dp else 10.dp)
            ) {
                Text(
                    text = "NO VOICE YET",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}
