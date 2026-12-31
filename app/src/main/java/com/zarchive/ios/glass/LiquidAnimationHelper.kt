package com.zarchive.ios.glass

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

object LiquidAnimationHelper {

    fun animateItemReveal(view: View, position: Int, config: LiquidGlassConfig) {
        view.animate().cancel()
        val mult = config.speedMultiplier
        val delay = if (config.scrollAnimStyle == "spring") (position.coerceAtMost(8) * 24L) else 0L

        when (config.scrollAnimStyle) {
            "off" -> {
                view.alpha = 1f
                view.translationY = 0f
                view.scaleX = 1f
                view.scaleY = 1f
            }
            "fade" -> {
                view.alpha = 0f
                view.translationY = 0f
                view.scaleX = 1f
                view.scaleY = 1f
                view.animate().alpha(1f).setDuration((200 * mult).toLong()).setStartDelay(delay)
                    .setInterpolator(DecelerateInterpolator()).start()
            }
            "slide" -> {
                view.alpha = 0f
                view.translationY = 38f
                view.scaleX = 1f
                view.scaleY = 1f
                view.animate().alpha(1f).translationY(0f).setDuration((240 * mult).toLong())
                    .setStartDelay(delay).setInterpolator(DecelerateInterpolator()).start()
            }
            "scale" -> {
                view.alpha = 0f
                view.scaleX = 0.92f
                view.scaleY = 0.92f
                view.translationY = 0f
                view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration((240 * mult).toLong())
                    .setStartDelay(delay).setInterpolator(DecelerateInterpolator()).start()
            }
            else -> { // spring cascade
                view.alpha = 0f
                view.translationY = 46f
                view.scaleX = 0.95f
                view.scaleY = 0.95f
                view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setDuration((300 * mult).toLong()).setStartDelay(delay)
                    .setInterpolator(OvershootInterpolator(0.9f)).start()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachClickAnimation(view: View, config: LiquidGlassConfig) {
        val style = config.clickAnimStyle
        val mult = config.speedMultiplier
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (config.haptics) {
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    when (style) {
                        "both", "press" -> {
                            v.animate().scaleX(0.96f).scaleY(0.96f).setDuration((90 * mult).toLong()).start()
                        }
                        "glow" -> {
                            v.animate().scaleX(0.975f).scaleY(0.975f).alpha(0.84f)
                                .setDuration((90 * mult).toLong()).start()
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration((220 * mult).toLong())
                        .setInterpolator(OvershootInterpolator(1.3f)).start()
                }
            }
            false
        }
    }

    fun animateFabBurst(menu: View, show: Boolean, config: LiquidGlassConfig) {
        val mult = config.speedMultiplier
        if (show) {
            menu.visibility = View.VISIBLE
            menu.alpha = 0f
            menu.translationY = 24f
            menu.scaleX = 0.9f
            menu.scaleY = 0.9f
            menu.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration((240 * mult).toLong())
                .setInterpolator(OvershootInterpolator(1.1f)).start()
        } else {
            menu.animate().alpha(0f).translationY(18f).scaleX(0.92f).scaleY(0.92f)
                .setDuration((160 * mult).toLong())
                .withEndAction { menu.visibility = View.GONE }.start()
        }
    }
}
