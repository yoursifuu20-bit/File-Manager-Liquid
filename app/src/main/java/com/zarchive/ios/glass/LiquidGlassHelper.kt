package com.zarchive.ios.glass

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zarchive.ios.R
import java.io.File

object LiquidGlassHelper {

    fun dp(context: Context, value: Number): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        )

    /**
     * Fixes Android 15 (targetSdk 35) edge-to-edge overlap so the status bar
     * (clock, battery, network) NEVER collides with toolbars, and gesture bar
     * never blocks bottom content.
     */
    fun applySystemBarInsets(
        activity: Activity,
        topTarget: View,
        bottomTarget: View? = null,
        extraBottomViews: List<View> = emptyList(),
        forceDarkStatusBarIcons: Boolean = false
    ) {
        val isNight = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = if (forceDarkStatusBarIcons) false else !isNight
        controller.isAppearanceLightNavigationBars = if (forceDarkStatusBarIcons) false else !isNight

        val baseTopPad = topTarget.paddingTop
        val baseBottomPad = bottomTarget?.paddingBottom ?: 0
        val baseMargins = extraBottomViews.associateWith {
            (it.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
        }

        ViewCompat.setOnApplyWindowInsetsListener(activity.window.decorView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            topTarget.setPadding(
                topTarget.paddingLeft,
                baseTopPad + bars.top,
                topTarget.paddingRight,
                topTarget.paddingBottom
            )
            bottomTarget?.setPadding(
                bottomTarget.paddingLeft,
                bottomTarget.paddingTop,
                bottomTarget.paddingRight,
                baseBottomPad + bars.bottom
            )
            extraBottomViews.forEach { v ->
                val lp = v.layoutParams as? ViewGroup.MarginLayoutParams ?: return@forEach
                lp.bottomMargin = (baseMargins[v] ?: 0) + bars.bottom
                v.layoutParams = lp
            }
            insets
        }
        ViewCompat.requestApplyInsets(activity.window.decorView)
    }

    /**
     * Applies user's custom gallery photo (or AMOLED pure black / default gradient canvas)
     * with customizable dim darkness and Android 12+ blur behind the Liquid Glass UI.
     */
    fun applyCustomBackground(
        context: Context,
        root: View,
        ivBg: ImageView,
        viewDim: View,
        config: LiquidGlassConfig
    ) {
        if (config.themeMode == "amoled" && config.customBgPath.isEmpty()) {
            root.setBackgroundColor(Color.BLACK)
        } else {
            root.setBackgroundResource(R.drawable.bg_glass_canvas)
        }

        val f = if (config.customBgPath.isNotEmpty()) File(config.customBgPath) else null
        if (f != null && f.exists()) {
            val bmp = runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, opts)
                val maxDim = 1600
                var sample = 1
                while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
                BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()

            if (bmp != null) {
                ivBg.setImageBitmap(bmp)
                ivBg.visibility = View.VISIBLE
                applyBackdropBlurIfSupported(ivBg, config.bgBlurRadius.toFloat())
                val dimAlpha = ((config.bgDimPercent.coerceIn(0, 85) / 100f) * 255).toInt()
                viewDim.setBackgroundColor(Color.argb(dimAlpha, 0, 0, 0))
                viewDim.visibility = if (dimAlpha > 0) View.VISIBLE else View.GONE
                return
            }
        }
        ivBg.setImageDrawable(null)
        ivBg.visibility = View.GONE
        viewDim.visibility = View.GONE
    }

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
            opacityPercent = if (config.enabled) (config.opacityPercent + 24).coerceAtMost(88) else 98,
            rimAlphaPercent = if (config.enabled) (config.rimAlphaPercent + 20).coerceAtMost(88) else 20,
            cornerRadiusPx = dp(context, 24),
            borderWidthPx = dp(context, 1.2f),
            accentColor = Color.TRANSPARENT
        )
    }
}
