package com.zarchive.ios.glass

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils

/**
 * Draws an iOS-style frosted Liquid Glass surface with:
 * - translucent tinted body
 * - directional specular top-left rim highlight
 * - optional selection glow border
 * - optional moving shimmer reflection
 */
class LiquidGlassDrawable(
    private val baseColor: Int,
    private val opacityPercent: Int,
    private val rimAlphaPercent: Int,
    private val cornerRadiusPx: Float,
    private val borderWidthPx: Float,
    private val isSelected: Boolean = false,
    private val accentColor: Int = Color.parseColor("#5FA80C"),
    private val flatBottomOnly: Boolean = false
) : Drawable() {

    private val rect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderWidthPx
    }
    private val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    var shimmerProgress: Float = -1f
        set(value) {
            field = value
            invalidateSelf()
        }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val half = borderWidthPx / 2f
        rect.set(bounds.left + half, bounds.top + half, bounds.right - half, bounds.bottom - half)
        val bodyAlpha = ((opacityPercent.coerceIn(10, 98) / 100f) * 255).toInt()
        fillPaint.color = ColorUtils.setAlphaComponent(baseColor, bodyAlpha)

        if (isSelected) {
            rimPaint.shader = null
            rimPaint.color = ColorUtils.setAlphaComponent(accentColor, 220)
            fillPaint.color = ColorUtils.blendARGB(
                fillPaint.color,
                ColorUtils.setAlphaComponent(accentColor, 72),
                0.35f
            )
        } else {
            val topAlpha = ((rimAlphaPercent.coerceIn(0, 100) / 100f) * 255).toInt()
            val botAlpha = (topAlpha * 0.22f).toInt()
            rimPaint.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.argb(topAlpha, 255, 255, 255),
                Color.argb(botAlpha, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun draw(canvas: Canvas) {
        if (flatBottomOnly) {
            canvas.drawRect(rect, fillPaint)
            rimPaint.shader = null
            rimPaint.color = Color.argb(((rimAlphaPercent / 100f) * 200).toInt(), 255, 255, 255)
            canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, rimPaint)
        } else {
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)
            if (shimmerProgress in 0f..1f) {
                val w = rect.width()
                val sx = rect.left - w * 0.4f + w * 1.8f * shimmerProgress
                shimmerPaint.shader = LinearGradient(
                    sx, rect.top, sx + w * 0.35f, rect.bottom,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb(48, 255, 255, 255),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, shimmerPaint)
            }
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, rimPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
