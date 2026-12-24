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

    private fun panelBackground(color: Int, stroke: Int = 0xFF24527D.toInt()) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), stroke)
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
                setStroke(dp(2), 0xFFB5DCFF.toInt())
            }
            elevation = dp(8).toFloat()
            contentDescription = "فتح لوحة 8BP Ultimate التدريبية"
            setOnClickListener { toggleMenu() }
            setOnTouchListener(BubbleDragListener())
        }
        bubbleParams = overlayParams(dp(54), dp(54), dp(12), dp(190))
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
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = panelBackground(0xF20A1422.toInt(), 0xFF168BFF.toInt())
            elevation = dp(12).toFloat()
        }

        card.addView(TextView(this).apply {
            text = "8BP  ULTIMATE"
            textSize = 16f
            setTextColor(0xFF62B4FF.toInt())
            setPadding(dp(3), 0, dp(3), dp(2))
        })
        card.addView(TextView(this).apply {
            text = "TRAINING COMPANION"
            textSize = 9f
            letterSpacing = 0.13f
            setTextColor(0xFF8FAAC7.toInt())
            setPadding(dp(3), 0, dp(3), dp(12))
        })

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = panelBackground(0xFF102B43.toInt(), 0xFF24527D.toInt())
        }
        status.addView(TextView(this).apply {
            text = "●"
            textSize = 11f
            setTextColor(0xFF42D392.toInt())
        })
        status.addView(TextView(this).apply {
            text = "  مستقل • وضع التدريب"
            textSize = 11f
            setTextColor(0xFFD8E8F8.toInt())
        })
        card.addView(status)

        card.addView(menuButton("فتح مختبر التصويب", "تدريب يدوي وحساب المسار") {
            openTraining()
        })
        card.addView(menuButton("محاكاة الزوايا والارتداد", "تجربة ارتداد الكرة على الحواف") {
            openTraining()
        })

        card.addView(TextView(this).apply {
            text = "اسحب الدائرة لتحريكها • اضغط لإخفاء اللوحة"
            textSize = 9f
            setTextColor(0xFF91A8C4.toInt())
            setPadding(dp(3), dp(10), dp(3), dp(5))
        })
        card.addView(TextView(this).apply {
            text = "إغلاق المرافق"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFB5B5.toInt())
            setPadding(dp(8), dp(9), dp(8), dp(9))
            background = panelBackground(0xFF38212A.toInt(), 0xFF75404B.toInt())
            setOnClickListener { stopSelf() }
        })

        menuParams = overlayParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            dp(74), bubbleParams.y
        )
        wm.addView(card, menuParams)
        menu = card
    }

    private fun menuButton(title: String, subtitle: String, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(10), dp(11), dp(10))
            background = panelBackground(0xFF12365A.toInt(), 0xFF285D8E.toInt())
            val titleView = TextView(this@FloatingPanelService).apply {
                text = title
                textSize = 12f
                setTextColor(Color.WHITE)
            }
            val subtitleView = TextView(this@FloatingPanelService).apply {
                text = subtitle
                textSize = 9f
                setTextColor(0xFFB3C8DE.toInt())
                setPadding(0, dp(3), 0, 0)
            }
            addView(titleView)
            addView(subtitleView)
            setOnClickListener { action() }
            val gap = dp(7)
            layoutParams = LinearLayout.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = gap }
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