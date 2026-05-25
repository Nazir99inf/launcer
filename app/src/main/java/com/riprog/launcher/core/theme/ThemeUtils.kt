package com.riprog.launcher.core.theme

import com.riprog.launcher.core.preferences.LauncherPreferences
import com.riprog.launcher.core.theme.modules.AcrylicTheme
import com.riprog.launcher.core.theme.modules.StandardTheme
import com.riprog.launcher.core.theme.modules.ThemeModule
import com.riprog.launcher.R

import android.app.Activity
import android.content.Context
import androidx.core.content.ContextCompat
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowCompat

object ThemeUtils {

    private fun getModule(settingsManager: LauncherPreferences): ThemeModule {
        return if (settingsManager.isAcrylic) AcrylicTheme else StandardTheme
    }

    fun getThemedSurface(context: Context, settingsManager: LauncherPreferences): Drawable {
        return getThemedSurface(context, settingsManager, 28f)
    }

    fun getThemedSurface(context: Context, settingsManager: LauncherPreferences, cornerRadiusDp: Float): Drawable {
        return getModule(settingsManager).getThemedSurface(context, cornerRadiusDp)
    }

    fun getAdaptiveColor(context: Context, backgroundColor: Int): Int {
        val luminance = (0.2126 * Color.red(backgroundColor) +
                0.7152 * Color.green(backgroundColor) +
                0.0722 * Color.blue(backgroundColor)) / 255.0
        return if (luminance > 0.5) ContextCompat.getColor(context, R.color.foreground) else Color.WHITE
    }

    fun getAdaptiveColor(context: Context, settingsManager: LauncherPreferences, isOnAcrylic: Boolean): Int {
        return getModule(settingsManager).getAdaptiveColor(context, isOnAcrylic)
    }

    fun applyBlurIfSupported(view: View, enabled: Boolean, settingsManager: LauncherPreferences? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (enabled) {
                val blurLevel = settingsManager?.blurLevel?.toFloat() ?: 30f
                if (blurLevel > 0) {
                    view.setRenderEffect(RenderEffect.createBlurEffect(blurLevel, blurLevel, Shader.TileMode.CLAMP))
                } else {
                    view.setRenderEffect(null)
                }
            } else {
                view.setRenderEffect(null)
            }
        }
    }

    fun applyWindowBlur(window: Window, enabled: Boolean, settingsManager: LauncherPreferences? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val lp = window.attributes
            if (enabled) {
                val blurLevel = settingsManager?.blurLevel ?: 60
                if (blurLevel > 0) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    lp.blurBehindRadius = blurLevel
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    lp.blurBehindRadius = 0
                }
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                lp.blurBehindRadius = 0
            }
            window.attributes = lp
        }
    }

    fun updateStatusBarContrast(activity: Activity) {
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val isNight = (activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        controller.isAppearanceLightStatusBars = !isNight
    }
}
