package com.riprog.launcher.core.theme.modules

import android.content.Context
import androidx.core.content.ContextCompat
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import com.riprog.launcher.R
import com.riprog.launcher.core.theme.AcrylicReflectionDrawable
import com.riprog.launcher.core.theme.ThemeUtils

import com.riprog.launcher.core.preferences.LauncherPreferences

object AcrylicTheme : ThemeModule {
    override fun getThemedSurface(context: Context, cornerRadiusDp: Float, settingsManager: LauncherPreferences?): Drawable {
        val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        val gd = GradientDrawable()
        
        var backgroundColor = ContextCompat.getColor(context, R.color.background_acrylic)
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

        gd.setStroke(dpToPx(context, 1.5f), ContextCompat.getColor(context, R.color.acrylic_stroke))
        val reflectionDrawable = AcrylicReflectionDrawable(gd, isNight)
        reflectionDrawable.setCornerRadius(cornerRadiusPx)
        return reflectionDrawable
    }

    override fun getAdaptiveColor(context: Context, isOnAcrylic: Boolean, settingsManager: LauncherPreferences?): Int {
        if (isOnAcrylic) {
            var backgroundColor = ContextCompat.getColor(context, R.color.background_acrylic)
            if (settingsManager != null && settingsManager.themeColor != -1) {
                backgroundColor = settingsManager.themeColor
            }
            return ThemeUtils.getAdaptiveColor(context, backgroundColor)
        } else {
            val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            return if (isNight) Color.WHITE else Color.BLACK
        }
    }

    private fun dpToPx(context: Context, dp: Float): Int {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, context.resources.displayMetrics).toInt()
    }
}
