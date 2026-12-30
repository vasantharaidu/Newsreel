package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Generates high-CTR 1280x720 (16:9) and 1080x1920 (9:16) YouTube Thumbnails (PNG)
 * using Android Canvas. Supports live Compose preview via drawThumbnailCanvas()
 * and disk + MediaStore export.
 */
object ThumbnailGenerator {

    const val WIDTH_16_9 = 1280
    const val HEIGHT_16_9 = 720
    const val WIDTH_9_16 = 1080
    const val HEIGHT_9_16 = 1920

    suspend fun generateThumbnailPng(
        context: Context,
        short: ShortProject,
        config: ThumbnailConfig,
        saveToGallery: Boolean = true
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val isPortrait = config.aspectMode == "9:16"
            val outW = if (isPortrait) WIDTH_9_16 else WIDTH_16_9
            val outH = if (isPortrait) HEIGHT_9_16 else HEIGHT_16_9
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val subjectBitmap = loadSubjectBitmap(context, short, config)
            val foregroundBitmap = loadNamedImageBitmap(context, config.foregroundImageFileName)
            val displayTf = runCatching { ResourcesCompat.getFont(context, R.font.barlow_condensed) }.getOrNull()
                ?: Typeface.DEFAULT_BOLD
            val bodyTf = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
                ?: Typeface.DEFAULT
            val tamilTf = runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_tamil) }.getOrNull()
                ?: bodyTf

            drawThumbnailCanvas(
                canvas = canvas,
                width = outW.toFloat(),
                height = outH.toFloat(),
                short = short,
                config = config,
                subjectBitmap = subjectBitmap,
                foregroundBitmap = foregroundBitmap,
                displayTypeface = displayTf,
                bodyTypeface = bodyTf,
                tamilTypeface = tamilTf
            )
            subjectBitmap?.recycle()
            foregroundBitmap?.recycle()

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeId = short.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "short" }
            val outFile = File(exportDir, "thumb_${safeId}_${System.currentTimeMillis()}.png")
            outFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (saveToGallery) {
                savePngToMediaStore(context, outFile)
            }
            bitmap.recycle()
            outFile
        }
    }

    fun drawThumbnailCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        short: ShortProject,
        config: ThumbnailConfig,
        subjectBitmap: Bitmap?,
        displayTypeface: Typeface,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface,
        foregroundBitmap: Bitmap? = null
    ) {
        val isPortrait = height > width
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width, height,
                config.bgTopHex.toInt(),
                config.bgBottomHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        // Full-bleed edge-to-edge background subject photo
        if (subjectBitmap != null && !subjectBitmap.isRecycled) {
            val scale = max(width / subjectBitmap.width.toFloat(), height / subjectBitmap.height.toFloat())
            val dw = subjectBitmap.width * scale
            val dh = subjectBitmap.height * scale
            val left = (width - dw) / 2f
            val top = (height - dh) / 2f
            val dst = RectF(left, top, left + dw, top + dh)
            canvas.drawBitmap(subjectBitmap, Rect(0, 0, subjectBitmap.width, subjectBitmap.height), dst, null)
        }

        // Optional foreground person / cutout photo (sharp rectangular overlay on right or bottom)
        if (foregroundBitmap != null && !foregroundBitmap.isRecycled) {
            val targetW = if (isPortrait) width * 0.62f else width * 0.44f
            val targetH = if (isPortrait) height * 0.46f else height * 0.90f
            val scale = max(targetW / foregroundBitmap.width.toFloat(), targetH / foregroundBitmap.height.toFloat())
            val dw = foregroundBitmap.width * scale
            val dh = foregroundBitmap.height * scale
            val fx = if (isPortrait) (width - targetW) * 0.5f else width - targetW
            val fy = height - targetH
            canvas.save()
            canvas.clipRect(fx, fy, fx + targetW, height)
            val dst = RectF(fx + (targetW - dw) / 2f, fy + (targetH - dh) / 2f, fx + (targetW - dw) / 2f + dw, fy + (targetH - dh) / 2f + dh)
            canvas.drawBitmap(foregroundBitmap, Rect(0, 0, foregroundBitmap.width, foregroundBitmap.height), dst, null)
            canvas.restore()
        }

        // High-contrast broadcast scrim for headline legibility
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (isPortrait) {
                LinearGradient(
                    0f, 0f, 0f, height,
                    intArrayOf(
                        Color.argb(230, 10, 14, 22),
                        Color.argb(145, 10, 14, 22),
                        Color.argb(238, 10, 14, 22)
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, 0f, width * 0.88f, 0f,
                    intArrayOf(
                        Color.argb(242, 10, 14, 22),
                        Color.argb(205, 10, 14, 22),
                        Color.argb(58, 10, 14, 22)
                    ),
                    floatArrayOf(0f, 0.54f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
        canvas.drawRect(0f, 0f, width, height, scrimPaint)

        val accentColor = config.accentHex.toInt()
        val padX = width * 0.055f
        val padY = if (isPortrait) height * 0.055f else height * 0.085f
        val unitH = min(width, height)

        // Optional Highlight Circle around subject focus spot
        if (config.showHighlightCircle) {
            val cx = if (isPortrait) width * 0.68f else width * 0.74f
            val cy = if (isPortrait) height * 0.64f else height * 0.48f
            val r = unitH * 0.21f
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = unitH * 0.022f
                color = Color.argb(120, 255, 220, 0)
            }
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = unitH * 0.014f
                color = Color.parseColor("#FF2A3C")
            }
            canvas.drawCircle(cx, cy, r + unitH * 0.012f, glowPaint)
            canvas.drawCircle(cx, cy, r, ringPaint)
        }

        // Optional Red Pointer Arrow
        if (config.showRedArrow) {
            val startX = if (isPortrait) width * 0.34f else width * 0.52f
            val startY = if (isPortrait) height * 0.48f else height * 0.26f
            val tipX = if (isPortrait) width * 0.62f else width * 0.69f
            val tipY = if (isPortrait) height * 0.58f else height * 0.42f

            val arrowOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = unitH * 0.032f
                color = Color.WHITE
            }
            val arrowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = unitH * 0.020f
                color = Color.parseColor("#FF1E2D")
            }
            val shaft = Path().apply {
                moveTo(startX, startY)
                quadTo((startX + tipX) * 0.52f, startY - unitH * 0.06f, tipX, tipY)
            }
            canvas.drawPath(shaft, arrowOutline)
            canvas.drawPath(shaft, arrowFill)

            val head = Path().apply {
                moveTo(tipX, tipY)
                lineTo(tipX - unitH * 0.065f, tipY - unitH * 0.018f)
                moveTo(tipX, tipY)
                lineTo(tipX - unitH * 0.028f, tipY - unitH * 0.068f)
            }
            canvas.drawPath(head, arrowOutline)
            canvas.drawPath(head, arrowFill)
        }

        // Left vertical accent pillar
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(
            RectF(padX * 0.45f, padY, padX * 0.45f + width * 0.012f, height - padY),
            6f, 6f, accentPaint
        )

        // Top Badges Row: Main Badge + optional Fire Badge + optional 4K HD Badge
        val badgeStr = config.badgeText.ifBlank { short.editConfig.badgeText.ifBlank { "BREAKING" } }.uppercase()
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B0E14")
            textSize = unitH * 0.048f
            typeface = displayTypeface
        }
        val bw = badgeTextPaint.measureText(badgeStr) + width * 0.045f
        val bh = unitH * 0.088f
        canvas.drawRoundRect(RectF(padX, padY, padX + bw, padY + bh), 12f, 12f, accentPaint)
        canvas.drawText(badgeStr, padX + width * 0.022f, padY + bh * 0.68f, badgeTextPaint)

        if (config.showFireBadge) {
            val fireText = "🔥 VIRAL"
            val fireBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF3B30") }
            val fireTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = unitH * 0.040f
                typeface = displayTypeface
            }
            val fw = fireTextPaint.measureText(fireText) + width * 0.036f
            val fx = padX + bw + width * 0.02f
            canvas.drawRoundRect(RectF(fx, padY, fx + fw, padY + bh), 12f, 12f, fireBg)
            canvas.drawText(fireText, fx + width * 0.018f, padY + bh * 0.67f, fireTextPaint)
        }

        if (config.show4kBadge) {
            val fourKText = "4K HD"
            val fourKPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00E5FF")
                textSize = unitH * 0.038f
                typeface = displayTypeface
            }
            val fourKBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 11, 15, 23) }
            val fourKStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.parseColor("#00E5FF")
            }
            val kw = fourKPaint.measureText(fourKText) + width * 0.034f
            val kh = unitH * 0.078f
            val kx = width - padX - kw
            canvas.drawRoundRect(RectF(kx, padY, kx + kw, padY + kh), 10f, 10f, fourKBg)
            canvas.drawRoundRect(RectF(kx, padY, kx + kw, padY + kh), 10f, 10f, fourKStroke)
            canvas.drawText(fourKText, kx + width * 0.017f, padY + kh * 0.68f, fourKPaint)
        }

        // Bold Tamil / English Headline with stroke outline + shadow
        val headline = config.headlineText.ifBlank {
            short.thumbnailHook.ifBlank { short.title }
        }.trim()
        val isTamil = headline.any { it in '\u0B80'..'\u0BFF' }
        val fontSize = if (isPortrait) {
            if (isTamil) width * 0.078f else width * 0.095f
        } else {
            if (isTamil) height * 0.105f else height * 0.125f
        }
        val activeTypeface = if (isTamil) tamilTypeface else displayTypeface
        val maxTextW = (if (isPortrait) width * 0.88f else width * 0.60f).toInt().coerceAtLeast(240)

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.strokeColorHex.toInt()
            style = Paint.Style.STROKE
            strokeWidth = (fontSize * 0.11f).coerceIn(4f, 14f)
            strokeJoin = Paint.Join.ROUND
            textSize = fontSize
            typeface = activeTypeface
        }
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = fontSize
            typeface = activeTypeface
            setShadowLayer(12f, 0f, 5f, Color.argb(220, 0, 0, 0))
        }

        val strokeLayout = StaticLayout.Builder.obtain(headline, 0, headline.length, strokePaint, maxTextW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.06f)
            .setMaxLines(4)
            .build()
        val headLayout = StaticLayout.Builder.obtain(headline, 0, headline.length, headPaint, maxTextW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.06f)
            .setMaxLines(4)
            .build()

        val headTop = padY + bh + unitH * 0.055f
        canvas.save()
        canvas.translate(padX, headTop)
        strokeLayout.draw(canvas)
        headLayout.draw(canvas)
        canvas.restore()

        // Bottom Sub-label Bar
        val sub = config.subLabel.ifBlank { short.sourceName.ifBlank { "NEWSREEL STUDIO" } }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E9F0")
            textSize = unitH * 0.044f
            typeface = if (sub.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
        }
        val barW = if (isPortrait) width * 0.88f else width * 0.56f
        val barH = unitH * 0.095f
        val subBarRect = RectF(padX, height - padY - barH, padX + barW, height - padY)
        val subBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(198, 19, 26, 38) }
        canvas.drawRoundRect(subBarRect, 10f, 10f, subBgPaint)
        canvas.drawText(sub.take(38), subBarRect.left + 16f, subBarRect.centerY() + subPaint.textSize * 0.35f, subPaint)
    }

    private fun loadNamedImageBitmap(context: Context, fileName: String): Bitmap? {
        if (fileName.isBlank()) return null
        val imagesDir = File(context.filesDir, "images")
        val f = File(imagesDir, File(fileName).name)
        val ok = runCatching {
            f.canonicalPath.startsWith(imagesDir.canonicalPath + File.separator)
        }.getOrDefault(false)
        return if (ok && f.exists()) {
            runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
        } else null
    }

    private fun loadSubjectBitmap(context: Context, short: ShortProject, config: ThumbnailConfig): Bitmap? {
        val candidates = listOfNotNull(
            config.subjectImageFileName.takeIf { it.isNotBlank() },
            short.editConfig.customImageFileName.takeIf { it.isNotBlank() },
            short.editConfig.slideshowImageList.firstOrNull()
        )
        for (name in candidates) {
            loadNamedImageBitmap(context, name)?.let { return it }
        }
        val resId = when (short.presetEnum) {
            BackgroundPreset.BREAKING -> R.drawable.img_news_bg_breaking
            BackgroundPreset.TECH -> R.drawable.img_news_bg_tech
            BackgroundPreset.STUDIO -> R.drawable.img_studio_hero
            BackgroundPreset.SPORTS -> R.drawable.img_news_bg_sports
            BackgroundPreset.CINEMA -> R.drawable.img_news_bg_cinema
            BackgroundPreset.BUSINESS -> R.drawable.img_news_bg_business
        }
        return runCatching { BitmapFactory.decodeResource(context.resources, resId) }.getOrNull()
    }

    private fun savePngToMediaStore(context: Context, pngFile: File) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, pngFile.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NewsReelStudio")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                pngFile.inputStream().use { inp -> inp.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    }
}
