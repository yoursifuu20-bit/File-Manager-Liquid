package com.zarchive.ios.glass

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.zarchive.ios.R

object LiquidGlassHelper {

    fun dp(context: Context, value: Number): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        )

    fun applyCardGlass(
        view: View,
        config: LiquidGlassConfig,
        selected: Boolean = false
    ) {
        val ctx = view.context
        val base = ContextCompat.getColor(ctx, R.color.glass_base_rgb)
        if (!config.enabled) {
            view.background = LiquidGlassDrawable(
                baseColor = base,
                opacityPercent = 94,
                rimAlphaPercent = if (selected) 90 else 10,
                cornerRadiusPx = dp(ctx, config.cornerRadiusDp.coerceAtMost(8)),
                borderWidthPx = dp(ctx, 1f),
                isSelected = selected,
                accentColor = config.accentColor
            )
            return
        }
        view.background = LiquidGlassDrawable(
            baseColor = base,
            opacityPercent = config.opacityPercent,
            rimAlphaPercent = config.rimAlphaPercent,
            cornerRadiusPx = dp(ctx, config.cornerRadiusDp),
            borderWidthPx = dp(ctx, if (selected) 1.5f else 1f),
            isSelected = selected,
            accentColor = config.accentColor
        )
    }

    fun applyLiquidBar(
        bar: View,
        config: LiquidGlassConfig
    ): ValueAnimator? {
        val ctx = bar.context
        val isFloating = config.barStyle == "floating_pill"
        val lp = bar.layoutParams as? ViewGroup.MarginLayoutParams
        if (lp != null) {
            lp.height = dp(ctx, config.barHeightDp).toInt()
            if (isFloating) {
                val m = dp(ctx, 10).toInt()
                lp.setMargins(m, m, m, dp(ctx, 4).toInt())
            } else {
                lp.setMargins(0, 0, 0, 0)
            }
            bar.layoutParams = lp
        }

        val drawable = LiquidGlassDrawable(
            baseColor = ContextCompat.getColor(ctx, R.color.glass_base_rgb),
            opacityPercent = if (config.enabled) config.opacityPercent else 96,
            rimAlphaPercent = if (config.enabled) config.rimAlphaPercent else 16,
            cornerRadiusPx = if (isFloating) dp(ctx, 26) else 0f,
            borderWidthPx = dp(ctx, 1f),
            flatBottomOnly = !isFloating
        )
        bar.background = drawable
        bar.elevation = dp(ctx, if (isFloating) 8 else 4)

        return if (config.enabled && config.barShimmer) {
            ValueAnimator.ofFloat(-0.2f, 1.2f).apply {
                duration = (3800L * config.speedMultiplier).toLong().coerceAtLeast(1600L)
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
                interpolator = LinearInterpolator()
                addUpdateListener {
                    drawable.shimmerProgress = it.animatedValue as Float
                }
                start()
            }
        } else null
    }

    fun applyBackdropBlurIfSupported(target: View, radiusPx: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (radiusPx > 0f) {
                target.setRenderEffect(
                    RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                )
            } else {
                target.setRenderEffect(null)
            }
        }
    }

    fun createDialogGlass(context: Context, config: LiquidGlassConfig): LiquidGlassDrawable {
        return LiquidGlassDrawable(
            baseColor = ContextCompat.getColor(context, R.color.glass_base_rgb),
            opacityPercent = if (config.enabled) (config.opacityPercent + 22).coerceAtMost(88) else 98,
            rimAlphaPercent = if (config.enabled) (config.rimAlphaPercent + 15).coerceAtMost(85) else 18,
            cornerRadiusPx = dp(context, 24),
            borderWidthPx = dp(context, 1.1f),
            accentColor = Color.TRANSPARENT
        )
    }
}
