package com.riprog.launcher.features.settings

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.riprog.launcher.R
import com.riprog.launcher.core.preferences.LauncherPreferences
import com.riprog.launcher.common.utils.DisplayUtils
import com.riprog.launcher.core.theme.ThemeUtils

class SettingsModalView(context: Context, val settingsManager: LauncherPreferences, val onSettingsChanged: () -> Unit) : FrameLayout(context) {

    init {
        setBackgroundColor(Color.argb(128, 0, 0, 0))
        isClickable = true
        isFocusable = true

        val sheet = LinearLayout(context)
        sheet.orientation = LinearLayout.VERTICAL
        sheet.background = ThemeUtils.getThemedSurface(context, settingsManager, 24f)
        val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.BOTTOM
        sheet.layoutParams = lp

        val title = TextView(context)
        title.text = "Launcher Settings"
        title.textSize = 20f
        title.setPadding(DisplayUtils.dpToPx(context, 16), DisplayUtils.dpToPx(context, 16), DisplayUtils.dpToPx(context, 16), DisplayUtils.dpToPx(context, 16))
        sheet.addView(title)

        val scroll = ScrollView(context)
        val content = LinearLayout(context)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(DisplayUtils.dpToPx(context, 16), 0, DisplayUtils.dpToPx(context, 16), DisplayUtils.dpToPx(context, 32))

        // Grid Size: columns (3-5), rows (3-6)
        content.addView(createSectionTitle("Grid Layout"))
        content.addView(createRangeSlider("Columns (3-5)", settingsManager.columns.toFloat(), 3f, 5f) { 
            settingsManager.columns = it.toInt()
            onSettingsChanged()
        })
        content.addView(createRangeSlider("Rows (3-6)", settingsManager.gridRows.toFloat(), 3f, 6f) { 
            settingsManager.gridRows = it.toInt()
            onSettingsChanged()
        })

        // Theme Colors
        content.addView(createSectionTitle("Theme Color"))
        val colors = intArrayOf(
            0xFFF44336.toInt(), 0xFFE91E63.toInt(), 0xFF9C27B0.toInt(), 0xFF673AB7.toInt(),
            0xFF3F51B5.toInt(), 0xFF2196F3.toInt(), 0xFF03A9F4.toInt(), 0xFF00BCD4.toInt(),
            0xFF009688.toInt(), 0xFF4CAF50.toInt(), 0xFF8BC34A.toInt(), 0xFFFF9800.toInt()
        )
        val colorGrid = GridLayout(context)
        colorGrid.columnCount = 6
        colors.forEach { color ->
            val colorView = View(context)
            val size = DisplayUtils.dpToPx(context, 40)
            val margin = DisplayUtils.dpToPx(context, 4)
            val vLp = GridLayout.LayoutParams()
            vLp.width = size
            vLp.height = size
            vLp.setMargins(margin, margin, margin, margin)
            colorView.layoutParams = vLp
            
            val bg = GradientDrawable()
            bg.shape = GradientDrawable.OVAL
            bg.setColor(color)
            colorView.background = bg
            
            colorView.setOnClickListener {
                settingsManager.themeColor = color
                onSettingsChanged()
            }
            colorGrid.addView(colorView)
        }
        content.addView(colorGrid)

        // Appearance
        content.addView(createSectionTitle("Appearance"))
        content.addView(createRangeSlider("Transparency", settingsManager.transparency, 0f, 1f) { 
            settingsManager.transparency = it
            onSettingsChanged()
        })
        content.addView(createRangeSlider("Blur Level", settingsManager.blurLevel.toFloat(), 0f, 100f) { 
            settingsManager.blurLevel = it.toInt()
            onSettingsChanged()
        })

        // Icon Customization
        content.addView(createSectionTitle("Icon Style"))
        content.addView(createRangeSlider("Icon Size", settingsManager.iconScale, 0.5f, 1.5f) { 
            settingsManager.iconScale = it
            onSettingsChanged()
        })
        
        val borderToggle = Switch(context)
        borderToggle.text = "Icon Border"
        borderToggle.isChecked = settingsManager.iconBorderOn
        borderToggle.setOnCheckedChangeListener { _, isChecked -> 
            settingsManager.iconBorderOn = isChecked
            onSettingsChanged()
        }
        content.addView(borderToggle)

        content.addView(createRangeSlider("Border Width (px)", settingsManager.iconBorderWidth, 0.5f, 10f) { 
            settingsManager.iconBorderWidth = it
            onSettingsChanged()
        })
        content.addView(createRangeSlider("Border Radius (0-100)", settingsManager.iconBorderRadius, 0f, 100f) { 
            settingsManager.iconBorderRadius = it
            onSettingsChanged()
        })
        content.addView(createRangeSlider("Icon Margin (max 50%)", settingsManager.iconMargin, 0f, 0.5f) { 
            settingsManager.iconMargin = it
            onSettingsChanged()
        })

        val btnClose = Button(context)
        btnClose.text = "Close"
        btnClose.setOnClickListener {
            (parent as? ViewGroup)?.removeView(this)
        }
        content.addView(btnClose)

        scroll.addView(content)
        sheet.addView(scroll)

        addView(sheet)

        setOnClickListener {
            (parent as? ViewGroup)?.removeView(this)
        }
        sheet.setOnClickListener { /* Consume clicks */ }
    }

    private fun createSectionTitle(text: String): TextView {
        val tv = TextView(context)
        tv.text = text
        tv.textSize = 16f
        tv.setTypeface(null, android.graphics.Typeface.BOLD)
        tv.setPadding(0, DisplayUtils.dpToPx(context, 16), 0, DisplayUtils.dpToPx(context, 8))
        return tv
    }

    private fun createRangeSlider(label: String, initialValue: Float, min: Float, max: Float, onChange: (Float) -> Unit): View {
        val container = LinearLayout(context)
        container.orientation = LinearLayout.VERTICAL
        container.setPadding(0, DisplayUtils.dpToPx(context, 8), 0, DisplayUtils.dpToPx(context, 8))

        val tv = TextView(context)
        tv.text = "$label: $initialValue"
        container.addView(tv)

        val seekBar = SeekBar(context)
        seekBar.max = 1000
        seekBar.progress = ((initialValue - min) / (max - min) * 1000).toInt()
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = min + (progress / 1000f) * (max - min)
                val rounded = Math.round(value * 100f) / 100f
                tv.text = "$label: $rounded"
                if (fromUser) {
                    onChange(rounded)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        container.addView(seekBar)

        return container
    }
}
