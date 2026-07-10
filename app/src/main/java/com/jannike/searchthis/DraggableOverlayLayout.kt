package com.jannike.searchthis

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Rect
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout

class DraggableOverlayLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var windowManager: WindowManager? = null
    private var params: WindowManager.LayoutParams? = null
    private var sharedPrefs: SharedPreferences? = null
    private var onHideRequested: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var initialY = 0
    private var initialViewY = 0
    private var lastX = 0f
    private var isDragging = false
    private var dragStartedInArea = false

    fun setupDrag(
        windowManager: WindowManager,
        params: WindowManager.LayoutParams,
        sharedPrefs: SharedPreferences,
        onHideRequested: () -> Unit
    ) {
        this.windowManager = windowManager
        this.params = params
        this.sharedPrefs = sharedPrefs
        this.onHideRequested = onHideRequested
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        val params = this.params ?: return super.onInterceptTouchEvent(ev)

        val touchX = ev.x.toInt()
        val touchY = ev.y.toInt()

        // Prüfen, ob der Touch auf den Suchergebnissen liegt (wenn diese sichtbar sind)
        val searchResultsView = findViewById<View>(R.id.searchResultsRecyclerView)
        val searchEditText = findViewById<View>(R.id.searchEditText)
        val isTouchOnSearchResults = searchResultsView != null &&
                searchResultsView.visibility == View.VISIBLE &&
                searchEditText != null && touchY >= searchEditText.bottom

        when (ev.action) {
            MotionEvent.ACTION_DOWN -> {
                if (isTouchOnSearchResults) {
                    dragStartedInArea = false
                    return false
                }
                // Bei Touch im Leisten-Bereich vorbereiten, aber false zurückgeben, damit Kinder (EditText, RecyclerView) ACTION_DOWN erhalten
                initialY = ev.rawY.toInt()
                initialViewY = params.y
                lastX = ev.rawX
                isDragging = false
                dragStartedInArea = true
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragStartedInArea) return false

                val currentRawY = ev.rawY.toInt()
                val currentRawX = ev.rawX
                val dy = currentRawY - initialY
                val dx = currentRawX - lastX

                // Wenn vertikal über touchSlop gezogen wird, greifen wir das Event ab!
                if (!isDragging && Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                    isDragging = true
                    // WICHTIG: true zurückgeben sorgt dafür, dass die Kinder ein ACTION_CANCEL bekommen und alle weiteren
                    // Events ab jetzt direkt an unser onTouchEvent geleitet werden!
                    return true
                }
                return false
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                dragStartedInArea = false
                return false
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val params = this.params ?: return super.onTouchEvent(ev)

        val touchX = ev.x.toInt()
        val touchY = ev.y.toInt()
        val isInsideOverlay = touchX >= 0 && touchX <= width && touchY >= 0 && touchY <= height

        when (ev.action) {
            MotionEvent.ACTION_DOWN -> {
                if (!isInsideOverlay) {
                    dragStartedInArea = false
                    onHideRequested?.invoke()
                    return true
                }
                // Wenn ACTION_DOWN unser onTouchEvent erreicht hat, hat kein Kindes-View (z.B. auf dem leeren Hintergrund)
                // das Event konsumiert. Wir akzeptieren es für potenzielles Ziehen.
                if (dragStartedInArea) {
                    initialY = ev.rawY.toInt()
                    initialViewY = params.y
                    lastX = ev.rawX
                    isDragging = false
                    return true
                }
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragStartedInArea) return false

                val currentRawY = ev.rawY.toInt()
                val currentRawX = ev.rawX
                val dy = currentRawY - initialY
                val dx = currentRawX - lastX

                if (!isDragging && Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                    isDragging = true
                }

                if (isDragging) {
                    var newY = initialViewY + dy
                    val displayMetrics = context.resources.displayMetrics
                    val screenHeight = displayMetrics.heightPixels
                    val maxLimit = screenHeight - height
                    newY = newY.coerceIn(-10000, maxLimit)

                    params.y = newY
                    windowManager?.updateViewLayout(this, params)
                    return true
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    sharedPrefs?.edit()?.putInt("overlay_y_position", params.y)?.apply()
                    isDragging = false
                    dragStartedInArea = false
                    return true
                }
                isDragging = false
                dragStartedInArea = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                dragStartedInArea = false
                return true
            }
        }
        return super.onTouchEvent(ev)
    }
}
