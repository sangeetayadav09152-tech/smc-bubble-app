package com.smc.copilot

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

class BubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var panelView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble()
    }

    private fun showBubble() {
        if (bubbleView != null) return

        val sizePx = (56 * resources.displayMetrics.density).toInt()
        val bubble = TextView(this).apply {
            text = "SMC"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0D47A1"))
                setStroke(4, Color.WHITE)
            }
            elevation = 12f
        }

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 300
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager.updateViewLayout(bubble, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = bubble
        windowManager.addView(bubbleView, params)
    }

    private fun togglePanel() {
        if (panelView != null) {
            windowManager.removeView(panelView)
            panelView = null
            return
        }

        val pad = (16 * resources.displayMetrics.density).toInt()
        val widthPx = (310 * resources.displayMetrics.density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.parseColor("#111827"))
                setStroke(3, Color.parseColor("#3B82F6"))
            }
        }

        val title = TextView(this).apply {
            text = "SMC AI Co-Pilot — Higher TF Rules"
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(0, 0, 0, 12)
        }

        val rulesText = TextView(this).apply {
            text = """
• Timeframes: 4H, Daily, Weekly, Monthly
• Structure & Liquidity: Sweep check, POI / Order Block, FVG & Equilibrium
• Risk Management: Max 1% risk per trade, own broker capital only
• News Filter: Avoid high-impact news (CPI, FOMC, NFP)
• Discipline: No tips/signals, trust backtesting & own analysis
            """.trimIndent()
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 13f
            setLineSpacing(6f, 1.1f)
        }

        val closeBtn = TextView(this).apply {
            text = "बंद करें (Close)"
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 14f
            gravity = Gravity.END
            setPadding(0, 18, 0, 0)
            setOnClickListener {
                panelView?.let {
                    windowManager.removeView(it)
                    panelView = null
                }
            }
        }

        container.addView(title)
        container.addView(rulesText)
        container.addView(closeBtn)

        val scroll = ScrollView(this).apply {
            addView(container)
        }

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val panelParams = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        panelView = scroll
        windowManager.addView(panelView, panelParams)
    }

    override fun onDestroy() {
        super.onDestroy()
        bubbleView?.let {
            windowManager.removeView(it)
            bubbleView = null
        }
        panelView?.let {
            windowManager.removeView(it)
            panelView = null
        }
    }
}
