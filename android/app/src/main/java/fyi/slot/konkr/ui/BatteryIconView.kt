package fyi.slot.konkr.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import fyi.slot.konkr.ui.ConsoleTheme.dpF

/**
 * Crisp dynamic horizontal battery icon whose inner charge bar fills proportionally
 * from 0% to 100% (no more permanently empty outline) with a centered charging bolt.
 */
internal class BatteryIconView(context: Context) : View(context) {
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val nubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val boltOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    private val bodyRect = RectF()
    private val nubRect = RectF()
    private val fillRect = RectF()
    private val boltPath = Path()

    private var percent: Int = -1
    private var charging: Boolean = false

    fun update(pct: Int, isCharging: Boolean) {
        val clamped = if (pct < 0) -1 else pct.coerceIn(0, 100)
        if (clamped == percent && isCharging == charging) return
        percent = clamped
        charging = isCharging
        invalidate()
    }

    fun refreshTheme() = invalidate()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 2f || h <= 2f) return

        val stroke = dpF(context, 1.5f).coerceAtLeast(1.5f)
        val half = stroke * 0.5f
        val nubW = dpF(context, 2f).coerceAtLeast(2f)
        val nubGap = dpF(context, 1f).coerceAtLeast(1f)
        val bodyRight = w - nubW - nubGap - half
        val bodyRadius = dpF(context, 2.5f)

        val frameColor = when {
            charging -> ConsoleTheme.success
            percent in 0..15 -> ConsoleTheme.danger
            else -> ConsoleTheme.inkSecondary
        }
        val fillColor = when {
            charging -> ConsoleTheme.success
            percent in 0..15 -> ConsoleTheme.danger
            percent in 16..30 -> ConsoleTheme.warning
            else -> ConsoleTheme.ink
        }

        // Outer battery shell
        bodyRect.set(half, half, bodyRight, h - half)
        strokePaint.strokeWidth = stroke
        strokePaint.color = frameColor
        canvas.drawRoundRect(bodyRect, bodyRadius, bodyRadius, strokePaint)

        // Positive terminal nub
        val nubH = h * 0.42f
        val nubTop = (h - nubH) * 0.5f
        nubRect.set(w - nubW, nubTop, w, nubTop + nubH)
        nubPaint.color = frameColor
        canvas.drawRoundRect(nubRect, dpF(context, 1f), dpF(context, 1f), nubPaint)

        // Proportional inner charge bar
        if (percent > 0) {
            val inset = stroke + dpF(context, 1.2f)
            val maxFillW = (bodyRight - inset - inset).coerceAtLeast(1f)
            val minSliver = dpF(context, 1.8f).coerceAtMost(maxFillW)
            val fillW = (maxFillW * (percent / 100f)).coerceIn(minSliver, maxFillW)
            fillRect.set(inset, inset, inset + fillW, h - inset)
            fillPaint.color = fillColor
            val innerR = dpF(context, 1.2f)
            canvas.drawRoundRect(fillRect, innerR, innerR, fillPaint)
        }

        // Centered charging lightning bolt overlay
        if (charging) {
            val cx = (half + bodyRight) * 0.5f
            val cy = h * 0.5f
            val bw = (bodyRight - half) * 0.28f
            val bh = h * 0.44f
            boltPath.reset()
            boltPath.moveTo(cx + bw * 0.25f, cy - bh)
            boltPath.lineTo(cx - bw * 0.85f, cy + bh * 0.12f)
            boltPath.lineTo(cx + bw * 0.05f, cy + bh * 0.12f)
            boltPath.lineTo(cx - bw * 0.25f, cy + bh)
            boltPath.lineTo(cx + bw * 0.85f, cy - bh * 0.12f)
            boltPath.lineTo(cx - bw * 0.05f, cy - bh * 0.12f)
            boltPath.close()

            boltOutline.strokeWidth = dpF(context, 1.4f)
            boltOutline.color = ConsoleTheme.bg
            canvas.drawPath(boltPath, boltOutline)
            boltPaint.color = ConsoleTheme.ink
            canvas.drawPath(boltPath, boltPaint)
        }
    }
}
