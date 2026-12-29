package com.example.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders 2D motion cards and 3D-perspective rotating globe/map graphics directly onto Canvas
 * without external 3D game-engine dependencies.
 */
object MotionGraphicsRenderer {

    fun drawAnimatedMapRadar(
        canvas: Canvas,
        bounds: RectF,
        locationLabel: String,
        points: List<String>,
        progress: Float,
        accent: Int,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val radius = min(bounds.width(), bounds.height()) * 0.34f
        val cx = bounds.left + bounds.width() * 0.28f
        val cy = bounds.centerY()

        // 3D Sphere Base
        val globeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 12, 34, 58) }
        canvas.drawCircle(cx, cy, radius, globeBg)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            color = Color.parseColor("#00C2D1")
            alpha = 155
        }
        canvas.drawCircle(cx, cy, radius, gridPaint)

        // 3D Rotating Perspective Meridians
        val phase = progress * 6.283f
        for (i in 0 until 4) {
            val angle = phase + i * 0.785f
            val rx = abs(cos(angle)) * radius
            canvas.drawOval(RectF(cx - rx, cy - radius, cx + rx, cy + radius), gridPaint)
        }
        // Latitude Rings
        for (lat in listOf(-0.45f, 0f, 0.45f)) {
            val y = cy + radius * lat
            val halfChord = kotlin.math.sqrt((radius * radius - (radius * lat) * (radius * lat)).coerceAtLeast(0f))
            canvas.drawLine(cx - halfChord, y, cx + halfChord, y, gridPaint)
        }

        // Pulsing Radar Ping Pin
        val pulse = 0.5f + 0.5f * abs(sin(progress * 10f))
        val pinX = cx + radius * 0.22f
        val pinY = cy - radius * 0.14f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = accent
            alpha = ((1f - pulse) * 220).toInt().coerceIn(40, 220)
        }
        canvas.drawCircle(pinX, pinY, 10f + pulse * 18f, ringPaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(pinX, pinY, 8f, dotPaint)

        // Location & Bullet Callout beside the 3D Globe
        val textX = cx + radius + 22f
        val textW = (bounds.right - textX - 8f).coerceAtLeast(80f)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = bounds.height() * 0.10f
            typeface = if (locationLabel.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
        }
        canvas.drawText(locationLabel.uppercase().take(22), textX, bounds.top + 32f, labelPaint)

        val bullet = points.firstOrNull().orEmpty().take(120)
        if (bullet.isNotBlank()) {
            val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = bounds.height() * 0.082f
                typeface = if (bullet.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else bodyTypeface
            }
            val layout = StaticLayout.Builder.obtain(
                bullet, 0, bullet.length, bp, textW.toInt()
            ).setMaxLines(4).build()
            canvas.save()
            canvas.translate(textX, bounds.top + 48f)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    fun drawMotion2DCallout(
        canvas: Canvas,
        bounds: RectF,
        title: String,
        body: String,
        progress: Float,
        accent: Int,
        displayTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val slideOffset = (1f - (progress * 3f).coerceIn(0f, 1f)) * 40f
        val card = RectF(bounds.left, bounds.top + slideOffset, bounds.right, bounds.bottom + slideOffset)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 18, 25, 38) }
        canvas.drawRoundRect(card, 20f, 20f, bg)
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(RectF(card.left, card.top, card.left + 12f, card.bottom), 8f, 8f, bar)

        val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = min(card.width(), card.height()) * 0.095f
            typeface = if (title.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else displayTypeface
        }
        val titleLayout = StaticLayout.Builder.obtain(
            title, 0, title.length, titleTp, (card.width() - 48f).toInt().coerceAtLeast(60)
        ).setMaxLines(2).build()
        canvas.save()
        canvas.translate(card.left + 28f, card.top + 18f)
        titleLayout.draw(canvas)
        canvas.restore()

        if (body.isNotBlank()) {
            val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = min(card.width(), card.height()) * 0.075f
                typeface = if (body.any { it in '\u0B80'..'\u0BFF' }) tamilTypeface else displayTypeface
            }
            val bLayout = StaticLayout.Builder.obtain(
                body, 0, body.length, bodyTp, (card.width() - 48f).toInt().coerceAtLeast(60)
            ).setMaxLines(4).build()
            canvas.save()
            canvas.translate(card.left + 28f, card.top + 28f + titleLayout.height)
            bLayout.draw(canvas)
            canvas.restore()
        }
    }

    fun drawAiReconstructionBadge(
        canvas: Canvas,
        width: Int,
        topY: Float,
        bodyTypeface: Typeface
    ) {
        val label = "AI RECONSTRUCTION"
        val pBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 20, 24, 34) }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFB020")
            textSize = (width * 0.024f).coerceAtLeast(18f)
            typeface = bodyTypeface
        }
        val tw = textPaint.measureText(label) + 22f
        val rect = RectF(width * 0.06f, topY, width * 0.06f + tw, topY + textPaint.textSize * 1.7f)
        canvas.drawRoundRect(rect, 10f, 10f, pBg)
        canvas.drawText(label, rect.left + 11f, rect.centerY() + textPaint.textSize * 0.34f, textPaint)
    }
}
