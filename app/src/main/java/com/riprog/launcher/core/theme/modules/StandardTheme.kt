package com.riprog.launcher.core.theme.modules

import android.content.Context
import androidx.core.content.ContextCompat
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import com.riprog.launcher.R

import com.riprog.launcher.core.preferences.LauncherPreferences

object StandardTheme : ThemeModule {
    override fun getThemedSurface(context: Context, cornerRadiusDp: Float, settingsManager: LauncherPreferences?): Drawable {
        val gd = GradientDrawable()
        
        var backgroundColor = ContextCompat.getColor(context, R.color.surface)
        if (settingsManager != null && settingsManager.themeColor != -1) {
            backgroundColor = settingsManager.themeColor
        }
        
        if (settingsManager != null) {
            val alpha = (settingsManager.transparency * 255).toInt().coerceIn(0, 255)
            backgroundColor = Color.argb(alpha, Color.red(backgroundColor), Color.green(backgroundColor), Color.blue(backgroundColor))
        }

        val cornerRadiusPx = dpToPx(context, cornerRadiusDp).toFloat()
        gd.setColor(backgroundColor)
        gd.cornerRadius = cornerRadiusPx

        if (cornerRadiusDp > 0) {
            gd.setStroke(dpToPx(context, 1.2f), ContextCompat.getColor(context, R.color.surface_stroke))
        } else {
            gd.setStroke(0, 0)
        }
        return gd
    }

    override fun getAdaptiveColor(context: Context, isOnAcrylic: Boolean, settingsManager: LauncherPreferences?): Int {
        var backgroundColor = ContextCompat.getColor(context, R.color.surface)
        if (settingsManager != null && settingsManager.themeColor != -1) {
            backgroundColor = settingsManager.themeColor
        }
        val luminance = (0.2126 * Color.red(backgroundColor) +
                0.7152 * Color.green(backgroundColor) +
                0.0722 * Color.blue(backgroundColor)) / 255.0
        return if (luminance > 0.5) Color.BLACK else Color.WHITE
    }

    private fun dpToPx(context: Context, dp: Float): Int {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, context.resources.displayMetrics).toInt()
    }
}
