package com.example.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.min

/**
 * Pure Android Canvas renderer for PowerPoint-style news slides, comparisons,
 * bar/pie charts, timelines, location maps, step-by-step cards, and key takeaways.
 * Shared identically between VideoFramePreview (live Compose UI) and YouTubeVideoRenderer (MP4 encode).
 */
object PresentationSlideEngine {

    fun drawSlide(
        canvas: Canvas,
        bounds: RectF,
        slide: PresentationSlide,
        progress: Float,
        displayTypeface: Typeface,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val w = bounds.width().coerceAtLeast(100f)
        val h = bounds.height().coerceAtLeast(100f)
        val accent = slide.accentHex.toInt()
        val pad = w * 0.055f

        // Card Container with subtle broadcast gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                bounds.left, bounds.top, bounds.left, bounds.bottom,
                Color.argb(232, 16, 22, 34),
                Color.argb(242, 10, 14, 22),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(bounds, 22f, 22f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = accent
            alpha = 210
        }
        canvas.drawRoundRect(bounds, 22f, 22f, borderPaint)

        // Slide Type Pill + Accent Stripe
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(
            RectF(bounds.left + pad, bounds.top + pad * 0.7f, bounds.left + pad + w * 0.24f, bounds.top + pad * 0.7f + 6f),
            3f, 3f, stripePaint
        )
        val typePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = min(w, h) * 0.036f
            typeface = displayTypeface
        }
        canvas.drawText(
            slide.slideType.label.uppercase(),
            bounds.left + pad,
            bounds.top + pad * 0.7f + 28f,
            typePaint
        )

        // Title
        val titleStr = slide.title.ifBlank { "KEY UPDATE" }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = min(w, h) * 0.058f
            typeface = if (titleStr.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else displayTypeface
        }
        val titleLayout = StaticLayout.Builder.obtain(
            titleStr, 0, titleStr.length, titlePaint, (w - pad * 2f).toInt().coerceAtLeast(80)
        ).setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(2).build()

        val titleTop = bounds.top + pad * 0.7f + 38f
        canvas.save()
        canvas.translate(bounds.left + pad, titleTop)
        titleLayout.draw(canvas)
        canvas.restore()

        val bodyTop = titleTop + titleLayout.height + pad * 0.45f
        val bodyRect = RectF(
            bounds.left + pad,
            bodyTop,
            bounds.right - pad,
            bounds.bottom - pad * 0.75f
        )

        val reveal = progress.coerceIn(0.15f, 1f)
        when (slide.slideType) {
            SlideType.BAR_CHART -> drawBarChart(canvas, bodyRect, slide, reveal, accent, bodyTypeface, tamilTypeface)
            SlideType.PIE_CHART -> drawPieChart(canvas, bodyRect, slide, reveal, accent, bodyTypeface, tamilTypeface)
            SlideType.TIMELINE -> drawTimeline(canvas, bodyRect, slide, reveal, accent, bodyTypeface, tamilTypeface)
            SlideType.COMPARISON, SlideType.BEFORE_AFTER -> drawComparison(canvas, bodyRect, slide, accent, bodyTypeface, tamilTypeface)
            SlideType.MAP_PIN -> drawMapPinSlide(canvas, bodyRect, slide, progress, accent, bodyTypeface, tamilTypeface)
            SlideType.STEP_BY_STEP -> drawPointsList(canvas, bodyRect, slide.points, numbered = true, accent, bodyTypeface, tamilTypeface)
            SlideType.NEWS, SlideType.KEY_POINTS -> drawPointsList(canvas, bodyRect, slide.points, numbered = false, accent, bodyTypeface, tamilTypeface)
        }
    }

    private fun drawBarChart(
        canvas: Canvas,
        rect: RectF,
        slide: PresentationSlide,
        reveal: Float,
        accent: Int,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val labels = slide.dataLabels.ifEmpty { listOf("A", "B", "C") }
        val values = slide.dataValues.ifEmpty { listOf(45f, 75f, 92f) }
        val count = minOf(labels.size, values.size).coerceAtLeast(1)
        val maxVal = values.maxOrNull()?.coerceAtLeast(1f) ?: 100f
        val slotW = rect.width() / count
        val barW = slotW * 0.48f
        val chartBottom = rect.bottom - rect.height() * 0.18f
        val chartMaxH = (chartBottom - rect.top).coerceAtLeast(30f)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = rect.height() * 0.085f
            textAlign = Paint.Align.CENTER
            typeface = bodyTypeface
        }

        for (i in 0 until count) {
            val v = values[i].coerceAtLeast(0f)
            val bh = chartMaxH * (v / maxVal) * reveal
            val cx = rect.left + slotW * i + slotW / 2f
            val barRect = RectF(cx - barW / 2f, chartBottom - bh, cx + barW / 2f, chartBottom)
            barPaint.color = if (i == count - 1) accent else Color.parseColor("#00C2D1")
            canvas.drawRoundRect(barRect, 10f, 10f, barPaint)

            canvas.drawText(v.toInt().toString(), cx, (barRect.top - 8f).coerceAtLeast(rect.top + 14f), textPaint)
            val lbl = labels[i].take(12)
            textPaint.typeface = if (lbl.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
            canvas.drawText(lbl, cx, rect.bottom - 4f, textPaint)
        }
    }

    private fun drawPieChart(
        canvas: Canvas,
        rect: RectF,
        slide: PresentationSlide,
        reveal: Float,
        accent: Int,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val labels = slide.dataLabels.ifEmpty { listOf("Core", "Secondary", "Other") }
        val values = slide.dataValues.ifEmpty { listOf(55f, 30f, 15f) }
        val sum = values.sum().coerceAtLeast(1f)
        val diameter = min(rect.width() * 0.44f, rect.height() * 0.84f)
        val pieRect = RectF(
            rect.left + 8f,
            rect.centerY() - diameter / 2f,
            rect.left + 8f + diameter,
            rect.centerY() + diameter / 2f
        )
        val colors = listOf(accent, Color.parseColor("#00C2D1"), Color.parseColor("#1DB954"), Color.parseColor("#FF5C58"))
        val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        var startDeg = -90f
        val count = minOf(labels.size, values.size)
        for (i in 0 until count) {
            val sweep = (values[i] / sum) * 360f * reveal
            slicePaint.color = colors[i % colors.size]
            canvas.drawArc(pieRect, startDeg, sweep, true, slicePaint)
            startDeg += sweep
        }

        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = rect.height() * 0.082f
        }
        val lx = pieRect.right + 18f
        for (i in 0 until count) {
            val ly = rect.top + 28f + i * (rect.height() * 0.22f)
            slicePaint.color = colors[i % colors.size]
            canvas.drawCircle(lx, ly - 6f, 8f, slicePaint)
            val pct = ((values[i] / sum) * 100f).toInt()
            val text = "${labels[i].take(14)} ($pct%)"
            legendPaint.typeface = if (text.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
            canvas.drawText(text, lx + 16f, ly, legendPaint)
        }
    }

    private fun drawTimeline(
        canvas: Canvas,
        rect: RectF,
        slide: PresentationSlide,
        reveal: Float,
        accent: Int,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val items = slide.points.ifEmpty { listOf("Initial Event", "Key Turning Point", "Current Impact") }.take(4)
        val lineX = rect.left + 22f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00C2D1")
            strokeWidth = 5f
        }
        canvas.drawLine(lineX, rect.top + 12f, lineX, rect.top + rect.height() * 0.85f * reveal, linePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val stepH = rect.height() / items.size.coerceAtLeast(1)
        items.forEachIndexed { idx, txt ->
            val cy = rect.top + stepH * idx + stepH * 0.35f
            canvas.drawCircle(lineX, cy, 10f, dotPaint)
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = rect.height() * 0.085f
                typeface = if (txt.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
            }
            val layout = StaticLayout.Builder.obtain(
                txt, 0, txt.length, tp, (rect.width() - 48f).toInt().coerceAtLeast(60)
            ).setMaxLines(2).build()
            canvas.save()
            canvas.translate(lineX + 22f, cy - layout.height / 2f)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawComparison(
        canvas: Canvas,
        rect: RectF,
        slide: PresentationSlide,
        accent: Int,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val midX = rect.centerX()
        val gap = 10f
        val leftRect = RectF(rect.left, rect.top, midX - gap, rect.bottom)
        val rightRect = RectF(midX + gap, rect.top, rect.right, rect.bottom)

        val leftCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 42, 52, 70) }
        val rightCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 0, 140, 160) }
        canvas.drawRoundRect(leftRect, 14f, 14f, leftCardPaint)
        canvas.drawRoundRect(rightRect, 14f, 14f, rightCardPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = rect.height() * 0.095f
            typeface = bodyTypeface
        }
        canvas.drawText(slide.leftLabel.take(16), leftRect.left + 12f, leftRect.top + 28f, headerPaint)
        headerPaint.color = Color.parseColor("#00C2D1")
        canvas.drawText(slide.rightLabel.take(16), rightRect.left + 12f, rightRect.top + 28f, headerPaint)

        val leftTxt = slide.points.getOrNull(0) ?: "Previous position"
        val rightTxt = slide.points.getOrNull(1) ?: "Current development"
        drawWrappedInBox(canvas, leftTxt, leftRect.left + 12f, leftRect.top + 42f, leftRect.width() - 24f, rect.height() * 0.08f, bodyTypeface, tamilTypeface)
        drawWrappedInBox(canvas, rightTxt, rightRect.left + 12f, rightRect.top + 42f, rightRect.width() - 24f, rect.height() * 0.08f, bodyTypeface, tamilTypeface)
    }

    private fun drawMapPinSlide(
        canvas: Canvas,
        rect: RectF,
        slide: PresentationSlide,
        progress: Float,
        accent: Int,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        MotionGraphicsRenderer.drawAnimatedMapRadar(
            canvas = canvas,
            bounds = rect,
            locationLabel = slide.locationLabel.ifBlank { slide.title.take(24) },
            points = slide.points,
            progress = progress,
            accent = accent,
            bodyTypeface = bodyTypeface,
            tamilTypeface = tamilTypeface
        )
    }

    private fun drawPointsList(
        canvas: Canvas,
        rect: RectF,
        points: List<String>,
        numbered: Boolean,
        accent: Int,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val list = points.ifEmpty { listOf("Verified fact highlight") }.take(4)
        var cursorY = rect.top + 4f
        val textSizePx = rect.height() * 0.082f
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B0E14")
            textSize = textSizePx * 0.72f
            textAlign = Paint.Align.CENTER
            typeface = bodyTypeface
        }

        list.forEachIndexed { idx, line ->
            if (cursorY > rect.bottom - 20f) return@forEachIndexed
            val cx = rect.left + 14f
            val cy = cursorY + textSizePx * 0.65f
            canvas.drawCircle(cx, cy, 12f, dotPaint)
            if (numbered) {
                canvas.drawText("${idx + 1}", cx, cy + numPaint.textSize * 0.35f, numPaint)
            }
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = textSizePx
                typeface = if (line.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
            }
            val layout = StaticLayout.Builder.obtain(
                line, 0, line.length, tp, (rect.width() - 40f).toInt().coerceAtLeast(60)
            ).setMaxLines(2).build()
            canvas.save()
            canvas.translate(rect.left + 34f, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 12f
        }
    }

    private fun drawWrappedInBox(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        w: Float,
        sizePx: Float,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = sizePx
            typeface = if (text.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
        }
        val layout = StaticLayout.Builder.obtain(
            text, 0, text.length, tp, w.toInt().coerceAtLeast(40)
        ).setMaxLines(4).build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
