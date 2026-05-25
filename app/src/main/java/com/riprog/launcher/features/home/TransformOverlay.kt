package com.riprog.launcher.features.home

import com.riprog.launcher.core.theme.ThemeUtils
import com.riprog.launcher.core.preferences.LauncherPreferences
import com.riprog.launcher.features.widgets.WidgetUtils
import com.riprog.launcher.data.models.HomeItem
import com.riprog.launcher.features.home.HomeView
import com.riprog.launcher.features.main.MainActivity
import com.riprog.launcher.R

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import android.util.TypedValue
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.withTranslation
import kotlin.math.*

class TransformOverlay @JvmOverloads constructor(
    context: Context,
    private val targetView: View? = null,
    private val settingsManager: LauncherPreferences? = null,
    private val onSaveListener: OnSaveListener? = null,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val item: HomeItem? = targetView?.tag as? HomeItem
    private var buttonsContainer: View? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handleSize: Float = dpToPx(12f).toFloat()
    private val rotationHandleDist: Float = dpToPx(50f).toFloat()

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var gestureInitialScaleX = 0f
    private var gestureInitialScaleY = 0f
    private var gestureInitialX = 0f
    private var gestureInitialY = 0f
    private var gestureInitialPivotX = 0f
    private var gestureInitialPivotY = 0f
    private var gestureInitialWidth = 0
    private var gestureInitialHeight = 0
    private var gestureInitialBounds: RectF? = null
    private var currentDrx = 0f
    private var currentDry = 0f
    private var hasPassedThreshold = false
    private var activeHandle = -1
    private var canResizeHorizontal = true
    private var canResizeVertical = true

    interface OnSaveListener {
        fun onMove(x: Float, y: Float)
        fun onMoveStart(x: Float, y: Float)
        fun onSave()
        fun onCancel()
        fun onRemove()
        fun onAppInfo()
        fun onCollision(otherView: View)
        fun findItemAt(x: Float, y: Float, exclude: View): View?
        fun onSnapToGrid(v: View, isResize: Boolean): Boolean
    }

    init {
        if (targetView is AppWidgetHostView) {
            val info = targetView.appWidgetInfo
            if (info != null) {
                canResizeHorizontal = (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0
                canResizeVertical = (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0
            }
        }
        setWillNotDraw(false)
        if (settingsManager != null && item != null) {
            setupButtons()
        }
    }

    fun startImmediateDrag(x: Float, y: Float) {
        if (targetView == null || item == null) return
        activeHandle = ACTION_MOVE
        initialTouchX = x
        initialTouchY = y
        lastTouchX = x
        lastTouchY = y
        gestureInitialScaleX = targetView.scaleX
        gestureInitialScaleY = targetView.scaleY
        gestureInitialX = targetView.x
        gestureInitialY = targetView.y

        gestureInitialWidth = if (targetView.width > 0) targetView.width else {
            val cw = (context as? MainActivity)?.homeView?.getCellWidth() ?: 0f
            (cw * item.spanX).toInt()
        }
        gestureInitialHeight = if (targetView.height > 0) targetView.height else {
            val ch = (context as? MainActivity)?.homeView?.getCellHeight() ?: 0f
            (ch * item.spanY).toInt()
        }

        gestureInitialPivotX = if (targetView.width > 0) targetView.pivotX else gestureInitialWidth / 2f
        gestureInitialPivotY = if (targetView.height > 0) targetView.pivotY else gestureInitialHeight / 2f

        gestureInitialBounds = contentBounds
        currentDrx = 0f
        currentDry = 0f
        hasPassedThreshold = true
        onSaveListener?.onMoveStart(x, y)
    }

    private fun setupButtons() {
        if (settingsManager == null || item == null) return
        val adaptiveColor = ThemeUtils.getAdaptiveColor(context, settingsManager, true)

        val container = LinearLayout(context)
        container.orientation = LinearLayout.VERTICAL
        container.gravity = Gravity.START
        container.setPadding(dpToPx(8f), dpToPx(8f), dpToPx(8f), dpToPx(8f))
        container.background = ThemeUtils.getThemedSurface(context, settingsManager, 16f)
        container.elevation = dpToPx(8f).toFloat()

        if (item.type == HomeItem.Type.APP) {
            val notifContainer = LinearLayout(context)
            notifContainer.orientation = LinearLayout.HORIZONTAL
            notifContainer.gravity = Gravity.CENTER_VERTICAL
            notifContainer.setPadding(dpToPx(16f), dpToPx(12f), dpToPx(16f), dpToPx(12f))
            
            val checkMark = ImageView(context)
            checkMark.setImageResource(R.drawable.ic_info) // Placeholder
            checkMark.setColorFilter(Color.GREEN)
            notifContainer.addView(checkMark, dpToPx(20f), dpToPx(20f))

            val notifText = TextView(context)
            notifText.text = "New Message"
            notifText.textSize = 14f
            notifText.setPadding(dpToPx(12f), 0, 0, 0)
            notifText.setTextColor(adaptiveColor)
            notifContainer.addView(notifText)
            
            container.addView(notifContainer)
        }

        addButton(container, R.drawable.ic_remove, R.string.action_remove, Color.RED) { onSaveListener?.onRemove() }
        
        if (item.type != HomeItem.Type.FOLDER || settingsManager.isFreeformHome) {
            addButton(container, R.drawable.ic_settings, R.string.action_reset, adaptiveColor) { reset() }
        }
        
        if (item.type == HomeItem.Type.APP) {
            addButton(container, R.drawable.ic_info, R.string.action_app_info, adaptiveColor) { onSaveListener?.onAppInfo() }
        }

        addButton(container, R.drawable.ic_settings, R.string.action_save, adaptiveColor) { onSaveListener?.onSave() }

        val tailSize = dpToPx(12f)
        val tail = View(context)
        val tailPath = android.graphics.Path()
        tailPath.moveTo(0f, tailSize.toFloat())
        tailPath.lineTo(tailSize.toFloat() / 2, 0f)
        tailPath.lineTo(tailSize.toFloat(), tailSize.toFloat())
        tailPath.close()

        val tailDrawable = android.graphics.drawable.ShapeDrawable(android.graphics.drawable.shapes.PathShape(tailPath, tailSize.toFloat(), tailSize.toFloat()))
        tailDrawable.paint.color = (container.background as? android.graphics.drawable.GradientDrawable)?.color?.defaultColor ?: Color.WHITE
        tail.background = tailDrawable

        val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        val tLp = LayoutParams(tailSize, tailSize)
        
        // Position it near the item
        targetView?.let { v ->
            val vLoc = IntArray(2)
            v.getLocationInWindow(vLoc)
            val parentLoc = IntArray(2)
            getLocationInWindow(parentLoc)
            
            val x = vLoc[0] - parentLoc[0]
            val y = vLoc[1] - parentLoc[1]

            lp.leftMargin = max(0, x + v.width / 2 - dpToPx(60f))
            lp.topMargin = y + v.height + tailSize
            
            tLp.leftMargin = x + v.width / 2 - tailSize / 2
            tLp.topMargin = y + v.height
        }

        buttonsContainer = container
        addView(container, lp)
        addView(tail, tLp)
    }

    private fun addButton(parent: LinearLayout, iconRes: Int, textRes: Int, color: Int, listener: OnClickListener) {
        val itemContainer = LinearLayout(context)
        itemContainer.orientation = LinearLayout.HORIZONTAL
        itemContainer.gravity = Gravity.CENTER_VERTICAL
        itemContainer.setPadding(dpToPx(16f), dpToPx(12f), dpToPx(16f), dpToPx(12f))
        
        val icon = ImageView(context)
        icon.setImageResource(iconRes)
        icon.setColorFilter(color)
        itemContainer.addView(icon, dpToPx(20f), dpToPx(20f))

        val btn = TextView(context)
        btn.setText(textRes)
        btn.setPadding(dpToPx(12f), 0, 0, 0)
        btn.setTextColor(color)
        btn.textSize = 14f
        btn.gravity = Gravity.START
        itemContainer.addView(btn)
        
        itemContainer.setOnClickListener(listener)
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        parent.addView(itemContainer, lp)
    }

    private fun reset() {
        if (item == null) return

        item.col = item.originalCol
        item.row = item.originalRow
        item.spanX = item.originalSpanX
        item.spanY = item.originalSpanY
        item.page = item.originalPage
        item.rotation = 0f
        item.scale = 1.0f
        item.tiltX = 0f
        item.tiltY = 0f
        item.visualOffsetX = -1f
        item.visualOffsetY = -1f

        onSaveListener?.onCancel()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (settingsManager == null || item == null || targetView == null) return

        if (!settingsManager.isFreeformHome && activeHandle != -1 && hasPassedThreshold) {
            drawGridOverlay(canvas)
            if (activeHandle == ACTION_MOVE) {
                drawSnapPreview(canvas)
            }
        }

        val isFreeform = settingsManager.isFreeformHome
        val isWidget = item.type == HomeItem.Type.WIDGET
        val sx = targetView.scaleX
        val sy = targetView.scaleY
        val r = if (isFreeform) targetView.rotation else 0f

        val isEdgeResizing = activeHandle == HANDLE_TOP || activeHandle == HANDLE_BOTTOM || activeHandle == HANDLE_LEFT || activeHandle == HANDLE_RIGHT
        val cx = if (isEdgeResizing) gestureInitialX + gestureInitialPivotX else targetView.x + targetView.pivotX
        val cy = if (isEdgeResizing) gestureInitialY + gestureInitialPivotY else targetView.y + targetView.pivotY

        val bounds = if (activeHandle != -1 && gestureInitialBounds != null) gestureInitialBounds!! else contentBounds
        var left = (bounds.left - (if (isEdgeResizing) gestureInitialPivotX else targetView.pivotX)) * sx
        var top = (bounds.top - (if (isEdgeResizing) gestureInitialPivotY else targetView.pivotY)) * sy
        var right = (bounds.right - (if (isEdgeResizing) gestureInitialPivotX else targetView.pivotX)) * sx
        var bottom = (bounds.bottom - (if (isEdgeResizing) gestureInitialPivotY else targetView.pivotY)) * sy

        if (isEdgeResizing) {
            when (activeHandle) {
                HANDLE_RIGHT -> right += currentDrx
                HANDLE_LEFT -> left += currentDrx
                HANDLE_BOTTOM -> bottom += currentDry
                HANDLE_TOP -> top += currentDry
            }
        }

        canvas.withTranslation(cx, cy) {
            rotate(r)

            val foregroundColor = ThemeUtils.getAdaptiveColor(context, settingsManager, false)
            paint.color = foregroundColor
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dpToPx(1.2f).toFloat()
            paint.alpha = 80

            if (isFreeform && isWidget) {
                drawRect(left, top, right, bottom, paint)
            }

            val hs = handleSize / 2f

            if (isFreeform) {
                drawHandle(this, left, top, hs, true, foregroundColor)
                drawHandle(this, right, top, hs, true, foregroundColor)
                drawHandle(this, right, bottom, hs, true, foregroundColor)
                drawHandle(this, left, bottom, hs, true, foregroundColor)
            }

            if (isWidget) {
                drawHandle(this, (left + right) / 2f, top, hs, false, foregroundColor)
                drawHandle(this, right, (top + bottom) / 2f, hs, false, foregroundColor)
                drawHandle(this, (left + right) / 2f, bottom, hs, false, foregroundColor)
                drawHandle(this, left, (top + bottom) / 2f, hs, false, foregroundColor)
            }

            if (isFreeform) {
                paint.color = foregroundColor
                paint.alpha = 100
                drawLine((left + right) / 2f, top, (left + right) / 2f, top - rotationHandleDist, paint)
                drawHandle(this, (left + right) / 2f, top - rotationHandleDist, hs * 1.1f, true, foregroundColor)
            }
        }
    }

    private fun drawHandle(canvas: Canvas, cx: Float, cy: Float, radius: Float, isPrimary: Boolean, foregroundColor: Int) {
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.alpha = if (isPrimary) 200 else 120
        canvas.drawCircle(cx, cy, radius, paint)

        paint.style = Paint.Style.STROKE
        paint.color = foregroundColor
        paint.strokeWidth = dpToPx(1.2f).toFloat()
        paint.alpha = if (isPrimary) 220 else 170
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private val contentBounds: RectF
        get() {
            return if (targetView != null) WidgetUtils.getVisualBounds(targetView) else RectF()
        }

    private fun drawGridOverlay(canvas: Canvas) {
        if (settingsManager == null) return
        val activity = context as? MainActivity ?: return
        val homeView = activity.homeView
        val cellWidth = homeView.getCellWidth()
        val cellHeight = homeView.getCellHeight()
        if (cellWidth <= 0 || cellHeight <= 0) return

        val columns = settingsManager.columns
        val rows = homeView.getGridRows()
        val density = resources.displayMetrics.density
        val horizontalPadding = HomeView.HORIZONTAL_PADDING_DP * density

        val homeLoc = IntArray(2)
        homeView.getLocationInWindow(homeLoc)
        val overlayLoc = IntArray(2)
        this.getLocationInWindow(overlayLoc)

        val offsetX = homeLoc[0] - overlayLoc[0] + horizontalPadding
        val offsetY = homeLoc[1] - overlayLoc[1] + homeView.recyclerView.paddingTop.toFloat()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dpToPx(0.8f).toFloat()
        paint.color = ThemeUtils.getAdaptiveColor(context, settingsManager, false)

        for (i in 0..rows) {
            val y = offsetY + i * cellHeight
            paint.alpha = 30
            canvas.drawLine(offsetX, y, offsetX + columns * cellWidth, y, paint)
        }
        for (i in 0..columns) {
            val x = offsetX + i * cellWidth
            paint.alpha = 30
            canvas.drawLine(x, offsetY, x, offsetY + rows * cellHeight, paint)
        }

        paint.alpha = 60
        val cornerSize = dpToPx(8f).toFloat()
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val lx = offsetX + c * cellWidth
                val ty = offsetY + r * cellHeight
                val rx = lx + cellWidth
                val by = ty + cellHeight

                canvas.drawLine(lx, ty, lx + cornerSize, ty, paint)
                canvas.drawLine(lx, ty, lx, ty + cornerSize, paint)

                canvas.drawLine(rx, ty, rx - cornerSize, ty, paint)
                canvas.drawLine(rx, ty, rx, ty + cornerSize, paint)

                canvas.drawLine(lx, by, lx + cornerSize, by, paint)
                canvas.drawLine(lx, by, lx, by - cornerSize, paint)

                canvas.drawLine(rx, by, rx - cornerSize, by, paint)
                canvas.drawLine(rx, by, rx, by - cornerSize, paint)
            }
        }
    }

    private fun drawSnapPreview(canvas: Canvas) {
        if (settingsManager == null || item == null || targetView == null) return
        val activity = context as? MainActivity ?: return
        val homeView = activity.homeView
        val cellWidth = homeView.getCellWidth()
        val cellHeight = homeView.getCellHeight()
        if (cellWidth <= 0 || cellHeight <= 0) return

        val density = resources.displayMetrics.density
        val horizontalPadding = HomeView.HORIZONTAL_PADDING_DP * density

        val vBounds = WidgetUtils.getVisualBounds(targetView)

        val homeLoc = IntArray(2)
        homeView.getLocationInWindow(homeLoc)
        val overlayLoc = IntArray(2)
        this.getLocationInWindow(overlayLoc)

        val offsetX = homeLoc[0] - overlayLoc[0] + horizontalPadding
        val offsetY = homeLoc[1] - overlayLoc[1] + homeView.recyclerView.paddingTop.toFloat()

        val midX = targetView.x + vBounds.centerX()
        val midY = targetView.y + vBounds.centerY()

        val columns = settingsManager.columns
        val targetCol = ((midX - offsetX - (cellWidth * item.spanX / 2f)) / cellWidth).roundToInt()
            .coerceIn(0, columns - item.spanX.toInt())
        val targetRow = ((midY - offsetY - (cellHeight * item.spanY / 2f)) / cellHeight).roundToInt()
            .coerceIn(0, homeView.getGridRows() - item.spanY.toInt())

        val snapX = offsetX + targetCol * cellWidth
        val snapY = offsetY + targetRow * cellHeight
        val snapW = item.spanX * cellWidth
        val snapH = item.spanY * cellHeight

        paint.style = Paint.Style.FILL
        paint.color = ThemeUtils.getAdaptiveColor(context, settingsManager, false)
        paint.alpha = 40
        canvas.drawRoundRect(snapX, snapY, snapX + snapW, snapY + snapH, dpToPx(8f).toFloat(), dpToPx(8f).toFloat(), paint)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (targetView == null || item == null || settingsManager == null) return false
        val x = event.x
        val y = event.y

        if (settingsManager.isFreeformHome) {
            item.lastInteractionTime = System.currentTimeMillis()
        }

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                performClick()
                activeHandle = findHandle(x, y)
                if (activeHandle != ACTION_OUTSIDE) {
                    if (activeHandle == ACTION_MOVE && onSaveListener != null) {
                        onSaveListener.onMoveStart(x, y)
                    }
                    initialTouchX = x
                    initialTouchY = y
                    lastTouchX = x
                    lastTouchY = y
                    gestureInitialScaleX = targetView.scaleX
                    gestureInitialScaleY = targetView.scaleY
                    gestureInitialX = targetView.x
                    gestureInitialY = targetView.y
                    gestureInitialWidth = targetView.width
                    gestureInitialHeight = targetView.height
                    gestureInitialPivotX = if (targetView.width > 0) targetView.pivotX else gestureInitialWidth / 2f
                    gestureInitialPivotY = if (targetView.height > 0) targetView.pivotY else gestureInitialHeight / 2f
                    gestureInitialBounds = contentBounds
                    currentDrx = 0f
                    currentDry = 0f
                    hasPassedThreshold = false
                    return true
                } else {
                    if (onSaveListener != null) {
                        val other = onSaveListener.findItemAt(x, y, targetView)
                        if (other != null) {
                            onSaveListener.onCollision(other)
                            return true
                        }
                        onSaveListener.onSave()
                    }
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (activeHandle != -1) {
                    if (!hasPassedThreshold) {
                        val threshold = dpToPx(MOVE_THRESHOLD_DP).toFloat()
                        if (dist(x, y, initialTouchX, initialTouchY) > threshold) {
                            hasPassedThreshold = true
                        }
                    }
                    if (hasPassedThreshold) {
                        buttonsContainer?.visibility = if (activeHandle == ACTION_MOVE) View.GONE else View.VISIBLE
                        handleInteraction(x, y)
                    }
                    lastTouchX = x
                    lastTouchY = y
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                buttonsContainer?.visibility = View.VISIBLE
                if (activeHandle != -1 && activeHandle != ACTION_OUTSIDE && hasPassedThreshold) {
                    val midX = targetView.x + targetView.width / 2f
                    val midY = targetView.y + targetView.height / 2f

                    val isResize = activeHandle == HANDLE_TOP || activeHandle == HANDLE_BOTTOM ||
                                   activeHandle == HANDLE_LEFT || activeHandle == HANDLE_RIGHT ||
                                   activeHandle == HANDLE_TOP_LEFT || activeHandle == HANDLE_TOP_RIGHT ||
                                   activeHandle == HANDLE_BOTTOM_LEFT || activeHandle == HANDLE_BOTTOM_RIGHT

                    onSaveListener?.onSnapToGrid(targetView, isResize)

                    if (activeHandle == ACTION_MOVE) {
                        val other = onSaveListener?.findItemAt(midX, midY, targetView)
                        if (other != null) {
                            onSaveListener?.onCollision(other)
                        }
                    }
                }
                activeHandle = -1
                hasPassedThreshold = false
                return true
            }
        }
        return true
    }

    private fun findHandle(tx: Float, ty: Float): Int {
        if (targetView == null || item == null || settingsManager == null) return ACTION_OUTSIDE
        val isFreeform = settingsManager.isFreeformHome
        val isWidget = item.type == HomeItem.Type.WIDGET
        val sx = targetView.scaleX
        val sy = targetView.scaleY
        val cx = targetView.x + targetView.pivotX
        val cy = targetView.y + targetView.pivotY

        val angle = if (isFreeform) Math.toRadians((-targetView.rotation).toDouble()) else 0.0
        val rx = (cos(angle) * (tx - cx) - sin(angle) * (ty - cy)).toFloat()
        val ry = (sin(angle) * (tx - cx) + cos(angle) * (ty - cy)).toFloat()

        val bounds = contentBounds
        val left = (bounds.left - targetView.pivotX) * sx
        val top = (bounds.top - targetView.pivotY) * sy
        val right = (bounds.right - targetView.pivotX) * sx
        val bottom = (bounds.bottom - targetView.pivotY) * sy

        val hs = dpToPx(24f).toFloat()

        if (isFreeform && dist(rx, ry, (left + right) / 2f, top - rotationHandleDist) < hs) return HANDLE_ROTATE

        if (isFreeform) {
            if (dist(rx, ry, left, top) < hs) return HANDLE_TOP_LEFT
            if (dist(rx, ry, right, top) < hs) return HANDLE_TOP_RIGHT
            if (dist(rx, ry, right, bottom) < hs) return HANDLE_BOTTOM_RIGHT
            if (dist(rx, ry, left, bottom) < hs) return HANDLE_BOTTOM_LEFT
        }

        if (isWidget) {
            if (dist(rx, ry, (left + right) / 2f, top) < hs) return HANDLE_TOP
            if (dist(rx, ry, right, (top + bottom) / 2f) < hs) return HANDLE_RIGHT
            if (dist(rx, ry, (left + right) / 2f, bottom) < hs) return HANDLE_BOTTOM
            if (dist(rx, ry, left, (top + bottom) / 2f) < hs) return HANDLE_LEFT
        }

        return if (rx >= left && rx <= right && ry >= top && ry <= bottom) ACTION_MOVE else ACTION_OUTSIDE
    }

    private fun handleInteraction(tx: Float, ty: Float) {
        if (targetView == null || settingsManager == null || item == null) return
        val isFreeform = settingsManager.isFreeformHome
        val sx = gestureInitialScaleX
        val sy = gestureInitialScaleY
        val cx = gestureInitialX + gestureInitialPivotX
        val cy = gestureInitialY + gestureInitialPivotY

        if (activeHandle == ACTION_MOVE) {
            val newX = gestureInitialX + (tx - initialTouchX)
            val newY = gestureInitialY + (ty - initialTouchY)

            targetView.x = newX
            targetView.y = newY
            onSaveListener?.onMove(tx, ty)
        } else if (activeHandle == HANDLE_ROTATE) {
            val angle = Math.toDegrees(atan2((ty - cy).toDouble(), (tx - cx).toDouble())) + 90
            var targetR = angle.toFloat()
            val currentR = targetView.rotation
            while (targetR - currentR > 180) targetR -= 360f
            while (targetR - currentR < -180) targetR += 360f
            targetView.rotation = currentR + (targetR - currentR) * SMOOTHING_FACTOR
        } else if (activeHandle == HANDLE_TOP || activeHandle == HANDLE_BOTTOM || activeHandle == HANDLE_LEFT || activeHandle == HANDLE_RIGHT) {
            handleEdgeResize(tx, ty)
        } else {
            if (!isFreeform) return

            val initialDist = dist(initialTouchX, initialTouchY, cx, cy)
            val currDist = dist(tx, ty, cx, cy)
            if (initialDist > 0) {
                val factor = currDist / initialDist
                targetView.scaleX = sx * factor
                targetView.scaleY = sy * factor
            }
        }
    }

    private fun handleEdgeResize(tx: Float, ty: Float) {
        if (targetView == null) return
        val activity = context as? MainActivity ?: return
        val cellWidth = activity.homeView.getCellWidth()
        val cellHeight = activity.homeView.getCellHeight()
        if (cellWidth <= 0 || cellHeight <= 0) return

        val rotAngle = Math.toRadians((-targetView.rotation).toDouble()).toFloat()
        val cx = gestureInitialX + gestureInitialPivotX
        val cy = gestureInitialY + gestureInitialPivotY
        val rx = (cos(rotAngle.toDouble()) * (tx - cx) - sin(rotAngle.toDouble()) * (ty - cy)).toFloat()
        val ry = (sin(rotAngle.toDouble()) * (tx - cx) + cos(rotAngle.toDouble()) * (ty - cy)).toFloat()
        val irx = (cos(rotAngle.toDouble()) * (initialTouchX - cx) - sin(rotAngle.toDouble()) * (initialTouchY - cy)).toFloat()
        val iry = (sin(rotAngle.toDouble()) * (initialTouchX - cx) + cos(rotAngle.toDouble()) * (initialTouchY - cy)).toFloat()

        currentDrx = rx - irx
        currentDry = ry - iry

        val minSize = dpToPx(40f).toFloat()
        val lp = targetView.layoutParams
        when (activeHandle) {
            HANDLE_RIGHT -> {
                lp.width = max(minSize, gestureInitialWidth + currentDrx).toInt()
                currentDrx = (lp.width - gestureInitialWidth).toFloat()
            }
            HANDLE_LEFT -> {
                lp.width = max(minSize, gestureInitialWidth - currentDrx).toInt()
                currentDrx = (gestureInitialWidth - lp.width).toFloat()
                targetView.x = gestureInitialX + currentDrx
            }
            HANDLE_BOTTOM -> {
                lp.height = max(minSize, gestureInitialHeight + currentDry).toInt()
                currentDry = (lp.height - gestureInitialHeight).toFloat()
            }
            HANDLE_TOP -> {
                lp.height = max(minSize, gestureInitialHeight - currentDry).toInt()
                currentDry = (gestureInitialHeight - lp.height).toFloat()
                targetView.y = gestureInitialY + currentDry
            }
        }
        targetView.layoutParams = lp
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        return sqrt((x1 - x2).toDouble().pow(2.0) + (y1 - y2).toDouble().pow(2.0)).toFloat()
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val MOVE_THRESHOLD_DP = 8f
        private const val SMOOTHING_FACTOR = 1.0f

        private const val HANDLE_TOP_LEFT = 0
        private const val HANDLE_TOP = 1
        private const val HANDLE_TOP_RIGHT = 2
        private const val HANDLE_RIGHT = 3
        private const val HANDLE_BOTTOM_RIGHT = 4
        private const val HANDLE_BOTTOM = 5
        private const val HANDLE_BOTTOM_LEFT = 6
        private const val HANDLE_LEFT = 7
        private const val HANDLE_ROTATE = 8
        private const val ACTION_MOVE = 9
        private const val ACTION_OUTSIDE = 10
    }
}
