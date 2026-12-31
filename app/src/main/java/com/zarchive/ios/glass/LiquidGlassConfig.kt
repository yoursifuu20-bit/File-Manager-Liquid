package com.zarchive.ios.glass

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import androidx.preference.PreferenceManager

data class LiquidGlassConfig(
    val preset: String,
    val enabled: Boolean,
    val blurRadius: Int,
    val opacityPercent: Int,
    val rimAlphaPercent: Int,
    val cornerRadiusDp: Int,
    val barStyle: String,
    val barHeightDp: Int,
    val barAutoCollapse: Boolean,
    val barShimmer: Boolean,
    val scrollAnimStyle: String,
    val overscrollBounce: Boolean,
    val clickAnimStyle: String,
    val animSpeedFactor: Float,
    val dialogAnim: Boolean,
    val haptics: Boolean,
    val accentColor: Int,
    val themeMode: String,
    val customBgPath: String,
    val bgDimPercent: Int,
    val bgBlurRadius: Int
) {
    val speedMultiplier: Float
        get() = (1.0f / animSpeedFactor.coerceIn(0.5f, 2.0f))

    companion object {
        fun load(context: Context): LiquidGlassConfig {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val accent = when (prefs.getString("accentColor", "zgreen")) {
                "ios_blue" -> Color.parseColor("#0A84FF")
                "emerald" -> Color.parseColor("#10B981")
                "indigo" -> Color.parseColor("#6366F1")
                "orange" -> Color.parseColor("#FF9500")
                "teal" -> Color.parseColor("#14B8A6")
                else -> Color.parseColor("#5FA80C")
            }
            return LiquidGlassConfig(
                preset = prefs.getString("lgPreset", "ios_liquid") ?: "ios_liquid",
                enabled = prefs.getBoolean("lgEnabled", true),
                blurRadius = prefs.getInt("lgBlurRadius", 18),
                opacityPercent = prefs.getInt("lgOpacity", 42),
                rimAlphaPercent = prefs.getInt("lgRimAlpha", 40),
                cornerRadiusDp = prefs.getInt("lgCornerRadius", 14),
                barStyle = prefs.getString("lgBarStyle", "edge_glass") ?: "edge_glass",
                barHeightDp = prefs.getInt("lgBarHeight", 56),
                barAutoCollapse = prefs.getBoolean("lgBarAutoCollapse", true),
                barShimmer = prefs.getBoolean("lgBarShimmer", true),
                scrollAnimStyle = prefs.getString("lgScrollAnimStyle", "spring") ?: "spring",
                overscrollBounce = prefs.getBoolean("lgOverscroll", true),
                clickAnimStyle = prefs.getString("lgClickAnimStyle", "both") ?: "both",
                animSpeedFactor = prefs.getInt("lgAnimSpeed", 10) / 10f,
                dialogAnim = prefs.getBoolean("lgDialogAnim", true),
                haptics = prefs.getBoolean("lgHaptics", true),
                accentColor = accent,
                themeMode = prefs.getString("themeMode", "dark") ?: "dark",
                customBgPath = prefs.getString("lgCustomBgPath", "") ?: "",
                bgDimPercent = prefs.getInt("lgBgDim", 40),
                bgBlurRadius = prefs.getInt("lgBgBlur", 0)
            )
        }

        fun applyPreset(prefs: SharedPreferences, preset: String) {
            val e = prefs.edit()
            when (preset) {
                "ultra_glass" -> {
                    e.putBoolean("lgEnabled", true)
                        .putInt("lgBlurRadius", 30)
                        .putInt("lgOpacity", 22)
                        .putInt("lgRimAlpha", 70)
                        .putInt("lgCornerRadius", 18)
                        .putInt("lgBarHeight", 58)
                        .putBoolean("lgBarShimmer", true)
                        .putBoolean("lgBarAutoCollapse", true)
                        .putString("lgScrollAnimStyle", "spring")
                        .putString("lgClickAnimStyle", "both")
                        .putInt("lgAnimSpeed", 9)
                        .putBoolean("lgOverscroll", true)
                }
                "minimal" -> {
                    e.putBoolean("lgEnabled", true)
                        .putInt("lgBlurRadius", 10)
                        .putInt("lgOpacity", 65)
                        .putInt("lgRimAlpha", 24)
                        .putInt("lgCornerRadius", 10)
                        .putInt("lgBarHeight", 52)
                        .putBoolean("lgBarShimmer", false)
                        .putBoolean("lgBarAutoCollapse", false)
                        .putString("lgScrollAnimStyle", "fade")
                        .putString("lgClickAnimStyle", "press")
                        .putInt("lgAnimSpeed", 14)
                        .putBoolean("lgOverscroll", false)
                }
                "battery_saver" -> {
                    e.putBoolean("lgEnabled", false)
                        .putInt("lgBlurRadius", 0)
                        .putInt("lgOpacity", 90)
                        .putInt("lgRimAlpha", 12)
                        .putInt("lgCornerRadius", 8)
                        .putInt("lgBarHeight", 52)
                        .putBoolean("lgBarShimmer", false)
                        .putBoolean("lgBarAutoCollapse", false)
                        .putString("lgScrollAnimStyle", "off")
                        .putString("lgClickAnimStyle", "ripple")
                        .putInt("lgAnimSpeed", 20)
                        .putBoolean("lgOverscroll", false)
                }
                else -> {
                    e.putBoolean("lgEnabled", true)
                        .putInt("lgBlurRadius", 18)
                        .putInt("lgOpacity", 42)
                        .putInt("lgRimAlpha", 40)
                        .putInt("lgCornerRadius", 14)
                        .putInt("lgBarHeight", 56)
                        .putBoolean("lgBarShimmer", true)
                        .putBoolean("lgBarAutoCollapse", true)
                        .putString("lgScrollAnimStyle", "spring")
                        .putString("lgClickAnimStyle", "both")
                        .putInt("lgAnimSpeed", 10)
                        .putBoolean("lgOverscroll", true)
                }
            }
            e.putString("lgPreset", preset).apply()
        }
    }
}
