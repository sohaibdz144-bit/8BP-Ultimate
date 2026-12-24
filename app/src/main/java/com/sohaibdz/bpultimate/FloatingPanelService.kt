package com.sohaibdz.bpultimate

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
import android.widget.TextView

class FloatingPanelService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var menu: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private lateinit var menuParams: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (bubble == null) showBubble()
        return START_NOT_STICKY
    }

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun overlayParams(width: Int, height: Int, x: Int, y: Int) =
        WindowManager.LayoutParams(
            width, height, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            this.x = x
            this.y = y
        }

    private fun showBubble() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val badge = TextView(this).apply {
            text = "8"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF087BEB.toInt())
                setStroke(dp(2), 0xFF8CC8FF.toInt())
            }
            elevation = dp(8).toFloat()
            contentDescription = "فتح قائمة 8BP Ultimate"
            setOnClickListener { toggleMenu() }
            setOnTouchListener(BubbleDragListener())
        }
        bubbleParams = overlayParams(dp(58), dp(58), dp(14), dp(190))
        wm.addView(badge, bubbleParams)
        bubble = badge
    }

    private fun toggleMenu() {
        if (menu != null) {
            removeMenu()
            return
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(11), dp(13), dp(11))
            background = GradientDrawable().apply {
                setColor(0xF20A1422.toInt())
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0xFF168BFF.toInt())
            }
            elevation = dp(10).toFloat()
        }
        card.addView(TextView(this).apply {
            text = "8BP  •  ULTIMATE"
            textSize = 15f
            setTextColor(0xFF42A5FF.toInt())
            setPadding(dp(4), dp(3), dp(4), dp(9))
        })
        card.addView(menuButton("🎱  فتح تدريب التصويب") { openTraining() })
        card.addView(menuButton("📐  الزوايا والارتداد") { openTraining() })
        card.addView(menuButton("✕  إغلاق القائمة") { removeMenu() })
        card.addView(TextView(this).apply {
            text = "أدوات تدريب مستقلة؛ لا تتحكم في المواجهة المباشرة."
            textSize = 10f
            setTextColor(0xFF9EB0C6.toInt())
            setPadding(dp(4), dp(7), dp(4), 0)
        })
        menuParams = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT, dp(82), bubbleParams.y)
        wm.addView(card, menuParams)
        menu = card
    }

    private fun menuButton(label: String, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 13f
        gravity = Gravity.CENTER_VERTICAL
        setTextColor(Color.WHITE)
        setPadding(dp(10), dp(12), dp(10), dp(12))
        background = GradientDrawable().apply {
            setColor(0xFF12365A.toInt())
            cornerRadius = dp(10).toFloat()
        }
        setOnClickListener { action() }
    }

    private fun openTraining() {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        launch?.putExtra("open_training", true)
        launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (launch != null) startActivity(launch)
        removeMenu()
    }

    private fun removeMenu() {
        menu?.let { view ->
            if (view.isAttachedToWindow) wm.removeView(view)
        }
        menu = null
    }

    private inner class BubbleDragListener : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false
        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = bubbleParams.x
                    startY = bubbleParams.y
                    moved = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) > dp(5) || kotlin.math.abs(dy) > dp(5)) moved = true
                    bubbleParams.x = (startX - dx).coerceAtLeast(0)
                    bubbleParams.y = (startY + dy).coerceAtLeast(0)
                    bubble?.let { wm.updateViewLayout(it, bubbleParams) }
                    menu?.let {
                        menuParams.y = bubbleParams.y
                        wm.updateViewLayout(it, menuParams)
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) v.performClick()
                    return true
                }
            }
            return false
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        removeMenu()
        bubble?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        bubble = null
        super.onDestroy()
    }
}