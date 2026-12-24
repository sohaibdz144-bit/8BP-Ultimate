package com.sohaibdz.bpultimate

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val bg = 0xFF080D16.toInt()
    private val blue = 0xFF168BFF.toInt()
    private val text = 0xFFE7F0FC.toInt()
    private lateinit var board: PoolTableView
    private lateinit var stats: TextView
    private var pendingPanel = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("open_training", false)) showTraining() else showHome()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getBooleanExtra("open_training", false) == true) showTraining()
    }

    override fun onResume() {
        super.onResume()
        if (pendingPanel && Settings.canDrawOverlays(this)) {
            pendingPanel = false
            startService(Intent(this, FloatingPanelService::class.java))
        }
    }

    private fun showHome() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 28, 20, 28)
            setBackgroundColor(bg)
        }
        page.addView(TextView(this).apply {
            text = "8BP ULTIMATE"
            textSize = 27f
            setTextColor(blue)
            gravity = Gravity.CENTER
        })
        page.addView(TextView(this).apply {
            text = "POOL TRAINING COMPANION  •  BLACK / BLUE"
            textSize = 11f
            setTextColor(0xFF91A8C4.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 22)
        })
        page.addView(actionButton("تشغيل الدائرة العائمة") { enablePanel() })
        page.addView(actionButton("فتح محاكي الطاولة") { showTraining() })
        page.addView(TextView(this).apply {
            text = "تظهر دائرة 8 زرقاء فوق التطبيقات. اضغط عليها لفتح قائمة التدريب."
            textSize = 13f
            setTextColor(0xFF9EB0C6.toInt())
            setPadding(4, 18, 4, 4)
        })
        setContentView(page)
    }

    private fun showTraining() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 20, 16, 20)
            setBackgroundColor(bg)
        }
        page.addView(TextView(this).apply {
            text = "محاكي التدريب"
            textSize = 23f
            setTextColor(blue)
        })
        page.addView(TextView(this).apply {
            text = "اسحب الكرة البيضاء والحمراء لتغيير الوضعية. الخط الأزرق يوضح اتجاه التصويب المتوقع."
            textSize = 13f
            setTextColor(text)
            setPadding(0, 8, 0, 12)
        })
        board = PoolTableView(this)
        page.addView(board, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(250)
        ))
        stats = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFB9D7F8.toInt())
            setPadding(4, 12, 4, 12)
        }
        page.addView(stats)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(actionButton("تصويب مباشر") { board.setMode(PoolTableView.Mode.DIRECT); updateStats() },
            LinearLayout.LayoutParams(0, dp(52), 1f))
        row.addView(actionButton("ارتداد واحد") { board.setMode(PoolTableView.Mode.BANK); updateStats() },
            LinearLayout.LayoutParams(0, dp(52), 1f))
        page.addView(row)
        page.addView(actionButton("إعادة الوضعية") { board.reset(); updateStats() })
        page.addView(actionButton("رجوع") { showHome() })
        board.onMetricsChanged = { updateStats() }
        val scroll = ScrollView(this).apply { addView(page) }
        setContentView(scroll)
        updateStats()
    }

    private fun updateStats() {
        if (!::stats.isInitialized || !::board.isInitialized) return
        val m = board.metrics()
        stats.text = "الزاوية: %.1f°    المسافة: %.1f".format(m.first, m.second) +
            if (board.mode == PoolTableView.Mode.BANK) "\nالوضع: ارتداد تجريبي عن الحافة" else "\nالوضع: تصويب مباشر"
    }

    private fun enablePanel() {
        if (!Settings.canDrawOverlays(this)) {
            pendingPanel = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } else {
            startService(Intent(this, FloatingPanelService::class.java))
        }
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 13f
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(0xFF102B49.toInt())
        setOnClickListener { action() }
        val p = layoutParams as? LinearLayout.LayoutParams
        if (p == null) layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { setMargins(0, dp(5), 0, dp(5)) }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}