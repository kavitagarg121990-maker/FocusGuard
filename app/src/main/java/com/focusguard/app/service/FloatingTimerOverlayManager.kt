package com.focusguard.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.focusguard.app.MainActivity
import kotlin.math.abs

/**
 * Displays a draggable floating focus timer pill ("|| 24:51 Time remaining ×")
 * over other apps when an active Focus session is running in the background,
 * collapsing cleanly into a green edge handle ("<") when minimized or dragged to an edge.
 */
class FloatingTimerOverlayManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var timeTextView: TextView? = null
    private var subTextView: TextView? = null
    private var pauseBtnView: TextView? = null
    private var pillContainer: LinearLayout? = null
    private var edgeHandleView: TextView? = null

    private var isCollapsedToEdge = false
    private var lastTimeText = "25:00"
    private var lastPaused = false
    private var lastUltraStrict = false

    fun showOrUpdate(timeText: String, isPaused: Boolean, isUltraStrict: Boolean) {
        lastTimeText = timeText
        lastPaused = isPaused
        lastUltraStrict = isUltraStrict

        mainHandler.post {
            if (!Settings.canDrawOverlays(appContext) || BlockCooldownTracker.isFocusGuardForeground) {
                hideInternal()
                return@post
            }

            if (rootView == null) {
                createAndAttachOverlay()
            }
            updateTexts()
        }
    }

    fun hide() {
        mainHandler.post {
            hideInternal()
        }
    }

    private fun hideInternal() {
        rootView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        rootView = null
        pillContainer = null
        edgeHandleView = null
        timeTextView = null
        subTextView = null
        pauseBtnView = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttachOverlay() {
        val density = appContext.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val root = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Expanded Pill Container
        val pillBg = GradientDrawable().apply {
            setColor(Color.parseColor("#E61C3812"))
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), Color.parseColor("#6692EE50"))
        }

        val pill = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        val pauseBg = GradientDrawable().apply {
            setColor(Color.parseColor("#FF7EE73C"))
            shape = GradientDrawable.OVAL
        }
        val pauseBtn = TextView(appContext).apply {
            text = if (lastPaused) "▶" else "❚❚"
            textSize = 11f
            setTextColor(Color.parseColor("#0A1705"))
            gravity = Gravity.CENTER
            background = pauseBg
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            setOnClickListener {
                if (!lastUltraStrict) {
                    FocusTimerManager.togglePause(appContext)
                } else {
                    openActiveFocusScreen()
                }
            }
        }

        val textCol = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { openActiveFocusScreen() }
        }

        val tvTime = TextView(appContext).apply {
            text = lastTimeText
            textSize = 15f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(Color.WHITE)
        }
        val tvSub = TextView(appContext).apply {
            text = if (lastPaused) "Paused" else "Time remaining"
            textSize = 10f
            setTextColor(Color.parseColor("#C7E8B6"))
        }
        textCol.addView(tvTime)
        textCol.addView(tvSub)

        val closeBtn = TextView(appContext).apply {
            text = "✕"
            textSize = 13f
            setTextColor(Color.parseColor("#CCFFFFFF"))
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(4), dp(4), dp(4))
            setOnClickListener {
                isCollapsedToEdge = true
                applyCollapseState()
            }
        }

        pill.addView(pauseBtn)
        pill.addView(textCol)
        pill.addView(closeBtn)

        // Collapsed Edge Handle ("<" / ">")
        val handleBg = GradientDrawable().apply {
            setColor(Color.parseColor("#EE2B5B17"))
            cornerRadii = floatArrayOf(0f, 0f, dp(10).toFloat(), dp(10).toFloat(), dp(10).toFloat(), dp(10).toFloat(), 0f, 0f)
            setStroke(dp(1), Color.parseColor("#8892EE50"))
        }
        val handle = TextView(appContext).apply {
            text = "›"
            textSize = 18f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = handleBg
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(44))
            visibility = View.GONE
            setOnClickListener {
                isCollapsedToEdge = false
                applyCollapseState()
            }
        }

        root.addView(pill)
        root.addView(handle)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = dp(240)
        }

        // Allow smooth dragging
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false

        val dragListener = View.OnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        dragging = true
                        lp.x = (startX + dx).coerceAtLeast(0)
                        lp.y = (startY + dy).coerceAtLeast(dp(48))
                        try {
                            windowManager.updateViewLayout(root, lp)
                        } catch (_: Exception) {
                        }
                    }
                    dragging
                }
                MotionEvent.ACTION_UP -> dragging
                else -> false
            }
        }
        pill.setOnTouchListener(dragListener)

        try {
            windowManager.addView(root, lp)
            rootView = root
            params = lp
            pillContainer = pill
            edgeHandleView = handle
            timeTextView = tvTime
            subTextView = tvSub
            pauseBtnView = pauseBtn
            applyCollapseState()
        } catch (_: Exception) {
        }
    }

    private fun applyCollapseState() {
        val pill = pillContainer ?: return
        val handle = edgeHandleView ?: return
        val lp = params ?: return
        val root = rootView ?: return
        if (isCollapsedToEdge) {
            pill.visibility = View.GONE
            handle.visibility = View.VISIBLE
            lp.x = 0
        } else {
            pill.visibility = View.VISIBLE
            handle.visibility = View.GONE
        }
        try {
            windowManager.updateViewLayout(root, lp)
        } catch (_: Exception) {
        }
    }

    private fun updateTexts() {
        timeTextView?.text = lastTimeText
        subTextView?.text = when {
            lastPaused -> "Paused"
            lastUltraStrict -> "Ultra Focus • Locked"
            else -> "Time remaining"
        }
        pauseBtnView?.text = if (lastPaused) "▶" else if (lastUltraStrict) "🔒" else "❚❚"
    }

    private fun openActiveFocusScreen() {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_active_focus", true)
        }
        runCatching { appContext.startActivity(intent) }
    }
}
