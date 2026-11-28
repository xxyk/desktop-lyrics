package com.xyzxyz.desktoplyrics

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.MaterialColors

object AppThemeManager {
    const val PREF_THEME_MODE = "theme_mode_v1"
    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    fun currentMode(context: Context): String {
        val prefs = context.getSharedPreferences(LyricsOverlayService.PREFS_NAME, Context.MODE_PRIVATE)
        return normalize(prefs.getString(PREF_THEME_MODE, THEME_SYSTEM))
    }

    fun setMode(context: Context, mode: String) {
        val normalized = normalize(mode)
        context.getSharedPreferences(LyricsOverlayService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_THEME_MODE, normalized)
            .apply()
        applyMode(normalized)
    }

    fun apply(context: Context) {
        applyMode(currentMode(context))
    }

    fun applyMode(mode: String) {
        val nightMode = when (normalize(mode)) {
            THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }

    fun normalize(value: String?): String = when (value) {
        THEME_LIGHT -> THEME_LIGHT
        THEME_DARK -> THEME_DARK
        else -> THEME_SYSTEM
    }
}

class ThemePalette(private val context: Context) {
    val surface: Int = color(com.google.android.material.R.attr.colorSurface, Color.parseColor("#FFFBF8"))
    val surfaceContainerLow: Int = color(com.google.android.material.R.attr.colorSurfaceContainerLow, Color.parseColor("#FFF3EC"))
    val surfaceContainer: Int = color(com.google.android.material.R.attr.colorSurfaceContainer, Color.parseColor("#FBECE3"))
    val surfaceContainerHigh: Int = color(com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.parseColor("#F5E2D7"))
    val onSurface: Int = color(com.google.android.material.R.attr.colorOnSurface, Color.parseColor("#201A17"))
    val onSurfaceVariant: Int = color(com.google.android.material.R.attr.colorOnSurfaceVariant, Color.parseColor("#52443D"))
    val primary: Int = color(androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#E65100"))
    val onPrimary: Int = color(com.google.android.material.R.attr.colorOnPrimary, Color.WHITE)
    val primaryContainer: Int = color(com.google.android.material.R.attr.colorPrimaryContainer, Color.parseColor("#FFE0B2"))
    val onPrimaryContainer: Int = color(com.google.android.material.R.attr.colorOnPrimaryContainer, Color.parseColor("#3E1500"))
    val outlineVariant: Int = color(com.google.android.material.R.attr.colorOutlineVariant, Color.parseColor("#D7C2B8"))
    val error: Int = color(androidx.appcompat.R.attr.colorError, Color.parseColor("#BA1A1A"))

    private fun color(attr: Int, fallback: Int): Int =
        MaterialColors.getColor(context, attr, fallback)

    fun roundedBox(
        fillColor: Int,
        radiusDp: Float = 16f,
        strokeColor: Int? = null,
        strokeDp: Float = 1f
    ): GradientDrawable {
        val density = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(fillColor)
            if (strokeColor != null) {
                setStroke((strokeDp * density + 0.5f).toInt().coerceAtLeast(1), strokeColor)
            }
        }
    }
}
