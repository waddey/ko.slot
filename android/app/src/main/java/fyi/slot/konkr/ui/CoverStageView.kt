package fyi.slot.konkr.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.content.ContextCompat
import fyi.slot.konkr.ui.ConsoleTheme.dpF
import kotlin.math.min

/**
 * Uniform rounded showcase stage that renders 100% of every game cover
 * (tall, square, or wide) with zero cropping over a lightweight 2-tone
 * diagonal ambient gradient extracted directly from the cover's own colors.
 */
internal class CoverStageView(context: Context) : View(context) {
    private val stagePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stageBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val stageRect = RectF()
    private val stagePath = Path()
    private val dstRect = RectF()
    private val shadowRect = RectF()
    private val artPath = Path()

    private var artwork: Bitmap? = null
    private var isApp: Boolean = false
    private var primaryColor: Int = 0
    private var secondaryColor: Int = 0
    private var fallbackRes: Int = 0
    private var fallbackAccent: Int = 0
    private var fallbackDrawable: Drawable? = null

    private var gradientDirty: Boolean = true
    private var lastW: Int = 0
    private var lastH: Int = 0
    private var lastTheme: ThemeMode? = null

    fun setArtwork(bitmap: Bitmap, primary: Int, secondary: Int, isAppIcon: Boolean) {
        artwork = bitmap
        isApp = isAppIcon
        primaryColor = primary
        secondaryColor = secondary
        fallbackDrawable = null
        gradientDirty = true
        invalidate()
    }

    fun setFallback(iconRes: Int, accentColor: Int) {
        artwork = null
        isApp = false
        fallbackAccent = accentColor
        if (fallbackRes != iconRes || fallbackDrawable == null) {
            fallbackRes = iconRes
            fallbackDrawable = ContextCompat.getDrawable(context, iconRes)?.mutate()
        }
        fallbackDrawable?.setTint(accentColor)
        gradientDirty = true
        invalidate()
    }

    fun refreshTheme() {
        gradientDirty = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 1f || h <= 1f) return

        val stageRadius = dpF(context, 10f)
        val borderStroke = dpF(context, 1f).coerceAtLeast(1f)
        val halfStroke = borderStroke * 0.5f
        val theme = ConsoleTheme.currentTheme

        if (gradientDirty || width != lastW || height != lastH || theme != lastTheme) {
            lastW = width
            lastH = height
            lastTheme = theme
            gradientDirty = false

            stageRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
            stagePath.reset()
            stagePath.addRoundRect(stageRect, stageRadius, stageRadius, Path.Direction.CW)

            val base = ConsoleTheme.surfaceElevated
            val isLight = theme == ThemeMode.LIGHT
            val isAmoled = theme == ThemeMode.AMOLED
            val bmpReady = artwork != null && artwork?.isRecycled == false
            val (c1, c2) = if (bmpReady) {
                val mix = when {
                    isLight -> 0.18f
                    isAmoled -> 0.28f
                    else -> 0.34f
                }
                blendColor(base, primaryColor, mix) to blendColor(base, secondaryColor, mix * 0.85f)
            } else {
                val mix = when {
                    isLight -> 0.12f
                    isAmoled -> 0.14f
                    else -> 0.18f
                }
                blendColor(base, fallbackAccent, mix) to base
            }
            stagePaint.shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
            stageBorderPaint.strokeWidth = borderStroke
            stageBorderPaint.color = ConsoleTheme.border
            rimPaint.strokeWidth = borderStroke
            rimPaint.color = if (isLight) 0x1A0F172A else 0x2AFFFFFF
            shadowPaint.color = if (isLight) 0x240F172A else 0x55000000
        }

        // 1. Draw rounded ambient pedestal stage
        canvas.save()
        canvas.clipPath(stagePath)
        canvas.drawRect(0f, 0f, w, h, stagePaint)

        val bmp = artwork
        if (bmp != null && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
            val pad = dpF(context, if (isApp) 14f else 7f)
            val availW = (w - pad * 2f).coerceAtLeast(1f)
            val availH = (h - pad * 2f).coerceAtLeast(1f)
            val scale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
            val drawW = bmp.width * scale
            val drawH = bmp.height * scale
            val left = (w - drawW) * 0.5f
            val top = (h - drawH) * 0.5f
            dstRect.set(left, top, left + drawW, top + drawH)

            if (!isApp) {
                val artRadius = dpF(context, 6f)
                val shadowOffsetY = dpF(context, 2f)
                shadowRect.set(left, top + shadowOffsetY, left + drawW, top + drawH + shadowOffsetY)
                canvas.drawRoundRect(shadowRect, artRadius, artRadius, shadowPaint)

                artPath.reset()
                artPath.addRoundRect(dstRect, artRadius, artRadius, Path.Direction.CW)
                canvas.save()
                canvas.clipPath(artPath)
                canvas.drawBitmap(bmp, null, dstRect, artPaint)
                canvas.restore()

                canvas.drawRoundRect(dstRect, artRadius, artRadius, rimPaint)
            } else {
                canvas.drawBitmap(bmp, null, dstRect, artPaint)
            }
        } else {
            val d = fallbackDrawable
            if (d != null) {
                val iconSize = min(h * 0.42f, dpF(context, 44f)).toInt().coerceAtLeast(1)
                val l = ((w - iconSize) * 0.5f).toInt()
                val t = ((h - iconSize) * 0.5f).toInt()
                d.setBounds(l, t, l + iconSize, t + iconSize)
                d.draw(canvas)
            }
        }
        canvas.restore()

        // 2. Crisp uniform hairline border around the stage
        canvas.drawRoundRect(stageRect, stageRadius, stageRadius, stageBorderPaint)
    }

    private fun blendColor(base: Int, tint: Int, amount: Float): Int {
        val inv = 1f - amount
        val r = (Color.red(base) * inv + Color.red(tint) * amount).toInt().coerceIn(0, 255)
        val g = (Color.green(base) * inv + Color.green(tint) * amount).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) * inv + Color.blue(tint) * amount).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
