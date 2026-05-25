package com.riprog.launcher.features.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.core.content.ContextCompat
import android.graphics.Typeface
import android.text.TextUtils
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.riprog.launcher.R
import com.riprog.launcher.data.models.AppItem
import com.riprog.launcher.data.models.HomeItem
import com.riprog.launcher.data.repository.AppRepository
import com.riprog.launcher.common.utils.DisplayUtils
import com.riprog.launcher.core.preferences.LauncherPreferences
import java.util.Calendar

class HomeItemViewFactory(
    private val context: Context,
    private val settingsManager: LauncherPreferences,
    private val model: AppRepository,
    private val appWidgetManager: AppWidgetManager,
    private val appWidgetHost: AppWidgetHost
) {

    fun createAppView(item: HomeItem, allApps: List<AppItem>): View {
        val root = android.widget.FrameLayout(context)
        val container = LinearLayout(context)
        container.orientation = LinearLayout.VERTICAL
        container.gravity = Gravity.CENTER
        
        val cw = DisplayUtils.dpToPx(context, 360) / settingsManager.columns // rough estimation
        val padding = (cw * settingsManager.iconMargin).toInt()
        root.setPadding(padding, padding, padding, padding)

        val iconContainer = android.widget.FrameLayout(context)
        
        val iconView = ImageView(context)
        iconView.scaleType = ImageView.ScaleType.FIT_CENTER
        val baseSize = context.resources.getDimensionPixelSize(R.dimen.grid_icon_size)
        val scale = settingsManager.iconScale
        val size = (baseSize * scale).toInt()

        val iconParams = android.widget.FrameLayout.LayoutParams(size, size)
        iconParams.gravity = Gravity.CENTER
        iconView.layoutParams = iconParams
        
        if (settingsManager.iconBorderOn) {
            val bg = android.graphics.drawable.GradientDrawable()
            bg.setColor(android.graphics.Color.TRANSPARENT)
            bg.setStroke(DisplayUtils.dpToPx(context, settingsManager.iconBorderWidth.toInt()), ThemeUtils.getAdaptiveColor(context, settingsManager, false))
            
            // Map 0-100 to 0-(size/2)
            val radPx = (settingsManager.iconBorderRadius / 100f) * (size / 2f)
            bg.cornerRadius = radPx
            iconView.background = bg
            iconView.clipToOutline = true
        }

        val labelView = TextView(context)
        labelView.setTextColor(ContextCompat.getColor(context, R.color.foreground))
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10 * scale)
        labelView.gravity = Gravity.CENTER
        labelView.maxLines = 1
        labelView.ellipsize = TextUtils.TruncateAt.END

        val packageName = item.packageName
        if (packageName != null) {
            val app = allApps.find { it.packageName == packageName }
            if (app != null) {
                model.loadIcon(app) { bitmap -> iconView.setImageBitmap(bitmap) }
                labelView.text = app.label
            } else {
                iconView.setImageResource(android.R.drawable.sym_def_app_icon)
                labelView.text = "..."
            }
        }

        iconContainer.addView(iconView)
        
        // Notification dot (Mock)
        if (Math.random() < 0.2) { // Randomly show for some apps
            val dot = View(context)
            val dotSize = DisplayUtils.dpToPx(context, 10)
            val dotLp = android.widget.FrameLayout.LayoutParams(dotSize, dotSize)
            dotLp.gravity = Gravity.TOP or Gravity.START
            dot.layoutParams = dotLp
            
            val dotBg = android.graphics.drawable.GradientDrawable()
            dotBg.shape = android.graphics.drawable.GradientDrawable.OVAL
            dotBg.setColor(android.graphics.Color.RED)
            dot.background = dotBg
            iconContainer.addView(dot)
        }

        container.addView(iconContainer)
        container.addView(labelView)
        if (settingsManager.isHideLabels) {
            labelView.visibility = View.GONE
        }
        
        root.addView(container, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
        return root
    }

    fun createClockView(): View {
        val clockRoot = LinearLayout(context)
        clockRoot.orientation = LinearLayout.VERTICAL
        clockRoot.gravity = Gravity.CENTER

        val tvTime = TextView(context)
        tvTime.textSize = 64f
        tvTime.setTextColor(ContextCompat.getColor(context, R.color.foreground))
        tvTime.typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)

        val tvDate = TextView(context)
        tvDate.textSize = 18f
        tvDate.setTextColor(ContextCompat.getColor(context, R.color.foreground_dim))
        tvDate.gravity = Gravity.CENTER

        clockRoot.addView(tvTime)
        clockRoot.addView(tvDate)

        val updateTask: Runnable = object : Runnable {
            override fun run() {
                val cal = Calendar.getInstance()
                tvTime.text = DateFormat.getTimeFormat(context).format(cal.time)
                tvDate.text = DateFormat.getMediumDateFormat(context).format(cal.time)
                tvTime.postDelayed(this, 10000)
            }
        }
        tvTime.post(updateTask)
        return clockRoot
    }

    fun createWidgetView(item: HomeItem): View? {
        val info = appWidgetManager.getAppWidgetInfo(item.widgetId) ?: return null
        return try {
            val hostView = appWidgetHost.createView(context, item.widgetId, info)
            hostView.setAppWidget(item.widgetId, info)
            hostView
        } catch (e: Exception) {
            null
        }
    }
}
