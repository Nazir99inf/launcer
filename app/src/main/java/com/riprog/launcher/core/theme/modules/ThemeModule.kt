package com.riprog.launcher.core.theme.modules

import android.content.Context
import android.graphics.drawable.Drawable
import com.riprog.launcher.core.preferences.LauncherPreferences

interface ThemeModule {
    fun getThemedSurface(context: Context, cornerRadiusDp: Float, settingsManager: LauncherPreferences? = null): Drawable
    fun getAdaptiveColor(context: Context, isOnAcrylic: Boolean, settingsManager: LauncherPreferences? = null): Int
}
