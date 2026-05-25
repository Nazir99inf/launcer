package com.riprog.launcher.features.home

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.riprog.launcher.R
import com.riprog.launcher.core.preferences.LauncherPreferences
import com.riprog.launcher.core.theme.ThemeUtils
import com.riprog.launcher.data.models.AppItem

class HomeAppContextMenu(
    context: Context,
    private val settingsManager: LauncherPreferences,
    private val callback: Callback
) : FrameLayout(context) {

    interface Callback {
        fun onAppInfo()
        fun onUninstall()
        fun dismiss()
    }

    private val container = LinearLayout(context)
    private val tail = View(context)

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = true
        isFocusable = true
        setOnClickListener { callback.dismiss() }

        container.orientation = LinearLayout.VERTICAL
        container.background = ThemeUtils.getThemedSurface(context, settingsManager, 16f)
        val isAcrylic = settingsManager.isAcrylic
        container.elevation = if (isAcrylic) dpToPx(8).toFloat() else dpToPx(4).toFloat()

        // Tail (Beak)
        val tailSize = dpToPx(12)
        val tailPath = android.graphics.Path()
        tailPath.moveTo(0f, tailSize.toFloat())
        tailPath.lineTo(tailSize.toFloat() / 2, 0f)
        tailPath.lineTo(tailSize.toFloat(), tailSize.toFloat())
        tailPath.close()

        val tailDrawable = android.graphics.drawable.ShapeDrawable(android.graphics.drawable.shapes.PathShape(tailPath, tailSize.toFloat(), tailSize.toFloat()))
        tailDrawable.paint.color = (container.background as? android.graphics.drawable.GradientDrawable)?.color?.defaultColor ?: Color.WHITE
        tail.background = tailDrawable
        
        // Notification Item (Mocked for now)
        val notifContainer = LinearLayout(context)
        notifContainer.orientation = LinearLayout.HORIZONTAL
        notifContainer.gravity = Gravity.CENTER_VERTICAL
        notifContainer.setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12))
        
        val checkMark = ImageView(context)
        checkMark.setImageResource(R.drawable.ic_info) // Placeholder
        checkMark.setColorFilter(Color.GREEN)
        notifContainer.addView(checkMark, dpToPx(20), dpToPx(20))

        val notifText = TextView(context)
        notifText.text = "New Message"
        notifText.textSize = 14f
        notifText.setPadding(dpToPx(12), 0, 0, 0)
        notifText.setTextColor(ThemeUtils.getAdaptiveColor(context, settingsManager, true))
        notifContainer.addView(notifText)
        
        container.addView(notifContainer)

        // App Info
        container.addView(createMenuItem(R.drawable.ic_info, "App Info") {
            callback.onAppInfo()
            callback.dismiss()
        })

        // Uninstall
        container.addView(createMenuItem(R.drawable.ic_remove, "Uninstall", Color.RED) {
            callback.onUninstall()
            callback.dismiss()
        })

        addView(container, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(tail, LayoutParams(tailSize, tailSize))
    }

    fun showAt(anchor: View, parent: ViewGroup) {
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val parentLoc = IntArray(2)
        parent.getLocationInWindow(parentLoc)

        val x = loc[0] - parentLoc[0]
        val y = loc[1] - parentLoc[1]

        val tailSize = dpToPx(12)
        val containerLp = container.layoutParams as LayoutParams
        containerLp.leftMargin = x + anchor.width / 2 - dpToPx(60)
        containerLp.topMargin = y + anchor.height + tailSize
        container.layoutParams = containerLp

        val tailLp = tail.layoutParams as LayoutParams
        tailLp.leftMargin = x + anchor.width / 2 - tailSize / 2
        tailLp.topMargin = y + anchor.height
        tail.layoutParams = tailLp

        parent.addView(this, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    private fun createMenuItem(iconRes: Int, text: String, textColor: Int? = null, onClick: (() -> Unit)? = null): View {
        val itemContainer = LinearLayout(context)
        itemContainer.orientation = LinearLayout.HORIZONTAL
        itemContainer.gravity = Gravity.CENTER_VERTICAL
        itemContainer.setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12))
        
        val icon = ImageView(context)
        icon.setImageResource(iconRes)
        val color = textColor ?: ThemeUtils.getAdaptiveColor(context, settingsManager, true)
        icon.setColorFilter(color)
        itemContainer.addView(icon, dpToPx(20), dpToPx(20))

        val tv = TextView(context)
        tv.text = text
        tv.textSize = 14f
        tv.setPadding(dpToPx(12), 0, 0, 0)
        tv.setTextColor(color)
        itemContainer.addView(tv)
        
        if (onClick != null) {
            itemContainer.isClickable = true
            itemContainer.setOnClickListener { onClick() }
        }
        return itemContainer
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics
        ).toInt()
    }
}
