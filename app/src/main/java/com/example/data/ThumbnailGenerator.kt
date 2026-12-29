package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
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

/**
 * Generates high-contrast 1280x720 YouTube Thumbnails (PNG) using Android Canvas.
 * Supports live Compose preview via drawThumbnailCanvas() and disk + MediaStore export.
 */
object ThumbnailGenerator {

    const val WIDTH = 1280
    const val HEIGHT = 720

    suspend fun generateThumbnailPng(
        context: Context,
        short: ShortProject,
        config: ThumbnailConfig,
        saveToGallery: Boolean = true
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val subjectBitmap = loadSubjectBitmap(context, short, config)
            val displayTf = runCatching { ResourcesCompat.getFont(context, R.font.barlow_condensed) }.getOrNull()
                ?: Typeface.DEFAULT_BOLD
            val bodyTf = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
                ?: Typeface.DEFAULT
            val tamilTf = runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_tamil) }.getOrNull()
                ?: bodyTf

            drawThumbnailCanvas(
                canvas = canvas,
                width = WIDTH.toFloat(),
                height = HEIGHT.toFloat(),
                short = short,
                config = config,
                subjectBitmap = subjectBitmap,
                displayTypeface = displayTf,
                bodyTypeface = bodyTf,
                tamilTypeface = tamilTf
            )
            subjectBitmap?.recycle()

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
        tamilTypeface: Typeface
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width, height,
                config.bgTopHex.toInt(),
                config.bgBottomHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        // Subject Photo on right 55% or full bleed with dark broadcast gradient mask
        if (subjectBitmap != null && !subjectBitmap.isRecycled) {
            val scale = max(width / subjectBitmap.width.toFloat(), height / subjectBitmap.height.toFloat())
            val dw = subjectBitmap.width * scale
            val dh = subjectBitmap.height * scale
            val left = (width - dw) / 2f + width * 0.14f
            val top = (height - dh) / 2f
            val dst = RectF(left, top, left + dw, top + dh)
            canvas.drawBitmap(subjectBitmap, Rect(0, 0, subjectBitmap.width, subjectBitmap.height), dst, null)
        }

        // High-contrast broadcast scrim for crisp headline legibility
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width * 0.85f, 0f,
                intArrayOf(
                    Color.argb(244, 10, 14, 22),
                    Color.argb(215, 10, 14, 22),
                    Color.argb(70, 10, 14, 22)
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, scrimPaint)

        val accentColor = config.accentHex.toInt()
        val padX = width * 0.055f
        val padY = height * 0.085f

        // Left vertical accent pillar
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(
            RectF(padX * 0.45f, padY, padX * 0.45f + width * 0.012f, height - padY),
            6f, 6f, accentPaint
        )

        // Badge pill
        val badgeStr = config.badgeText.ifBlank { short.editConfig.badgeText.ifBlank { "BREAKING" } }.uppercase()
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B0E14")
            textSize = height * 0.052f
            typeface = displayTypeface
        }
        val bw = badgeTextPaint.measureText(badgeStr) + width * 0.045f
        val bh = height * 0.095f
        canvas.drawRoundRect(RectF(padX, padY, padX + bw, padY + bh), 12f, 12f, accentPaint)
        canvas.drawText(badgeStr, padX + width * 0.022f, padY + bh * 0.68f, badgeTextPaint)

        // Headline Hook (Large Tamil / English Typography)
        val headline = config.headlineText.ifBlank {
            short.thumbnailHook.ifBlank { short.title }
        }.trim()
        val isTamil = headline.any { it in '\u0B80'..'\u0BFF' }
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isTamil) height * 0.105f else height * 0.125f
            typeface = if (isTamil) tamilTypeface else displayTypeface
            setShadowLayer(10f, 0f, 4f, Color.argb(200, 0, 0, 0))
        }
        val maxTextW = (width * 0.62f).toInt().coerceAtLeast(240)
        val headLayout = StaticLayout.Builder.obtain(headline, 0, headline.length, headPaint, maxTextW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.06f)
            .setMaxLines(4)
            .build()

        val headTop = padY + bh + height * 0.055f
        canvas.save()
        canvas.translate(padX, headTop)
        headLayout.draw(canvas)
        canvas.restore()

        // Bottom Sub-label Bar
        val sub = config.subLabel.ifBlank { short.sourceName.ifBlank { "NEWSREEL STUDIO" } }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E9F0")
            textSize = height * 0.048f
            typeface = if (sub.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
        }
        val subBarRect = RectF(padX, height - padY - height * 0.10f, padX + width * 0.56f, height - padY)
        val subBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 22, 30, 46) }
        canvas.drawRoundRect(subBarRect, 10f, 10f, subBgPaint)
        canvas.drawText(sub.take(38), subBarRect.left + 16f, subBarRect.centerY() + subPaint.textSize * 0.35f, subPaint)
    }

    private fun loadSubjectBitmap(context: Context, short: ShortProject, config: ThumbnailConfig): Bitmap? {
        val imagesDir = File(context.filesDir, "images")
        val candidates = listOfNotNull(
            config.subjectImageFileName.takeIf { it.isNotBlank() },
            short.editConfig.customImageFileName.takeIf { it.isNotBlank() },
            short.editConfig.slideshowImageList.firstOrNull()
        )
        for (name in candidates) {
            val f = File(imagesDir, File(name).name)
            val ok = runCatching {
                f.canonicalPath.startsWith(imagesDir.canonicalPath + File.separator)
            }.getOrDefault(false)
            if (ok && f.exists()) {
                val bmp = runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
                if (bmp != null) return bmp
            }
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
