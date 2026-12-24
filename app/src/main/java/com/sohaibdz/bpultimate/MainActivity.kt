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
    private val textColor = 0xFFE7F0FC.toInt()
    private lateinit var practice: PracticeControllerView
    private lateinit var stats: TextView
    private lateinit var modeLabel: TextView
    private lateinit var trackingButton: Button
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
            text = "OFFLINE POOL PRACTICE  •  BLACK / BLUE"
            textSize = 11f
            setTextColor(0xFF91A8C4.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 22)
        })
        page.addView(actionButton("تشغيل الدائرة العائمة") { enablePanel() })
        page.addView(actionButton("فتح محاكي التدريب") { showTraining() })
        page.addView(TextView(this).apply {
            text = "تدريب مستقل: تحكم بشري، تسديد تلقائي تجريبي، وتتبع لمسارات الكرات داخل المحاكي فقط."
            textSize = 13f
            setTextColor(0xFF9EB0C6.toInt())
            setPadding(4, 18, 4, 4)
        })
        setContentView(page)
    }

    private fun showTraining() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 16, 14, 16)
            setBackgroundColor(bg)
        }
        page.addView(TextView(this).apply {
            text = "محاكي التدريب المتقدم"
            textSize = 22f
            setTextColor(blue)
        })
        modeLabel = TextView(this).apply {
            text = "النمط: بشري"
            textSize = 14f
            setTextColor(textColor)
            setPadding(0, 7, 0, 8)
        }
        page.addView(modeLabel)
        practice = PracticeControllerView(this)
        page.addView(practice, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(300)
        ))
        stats = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFB9D7F8.toInt())
            setPadding(4, 10, 4, 10)
        }
        page.addView(stats)

        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        modeRow.addView(actionButton("بشري") {
            practice.setControlMode(PracticeControllerView.ControlMode.HUMAN)
            refreshStats()
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        modeRow.addView(actionButton("تلقائي") {
            practice.setControlMode(PracticeControllerView.ControlMode.AUTO)
            refreshStats()
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        page.addView(modeRow)

        page.addView(actionButton("تنفيذ تسديدة تلقائية") {
            val plan = practice.fireAutoShot()
            if (plan == null) {
                stats.text = "لا توجد تسديدة واضحة الآن؛ جرّب تغيير وضعية الكرة البيضاء."
            } else {
                stats.text = "AUTO: ${plan.explanation}\nالقوة: ${(plan.power*100).toInt()}%  •  التقييم: ${"%.2f".format(plan.score)}"
            }
            refreshStats(keepMessage = true)
        })
        trackingButton = actionButton("إيقاف تتبع المسارات") {
            val enabled = practice.toggleTracking()
            trackingButton.text = if (enabled) "إيقاف تتبع المسارات" else "تشغيل تتبع المسارات"
            refreshStats()
        }
        page.addView(trackingButton)
        page.addView(actionButton("إعادة الطاولة") { practice.resetPractice(); refreshStats() })
        page.addView(actionButton("رجوع") { showHome() })
        practice.onStateChanged = { refreshStats() }

        setContentView(ScrollView(this).apply { addView(page) })
        refreshStats()
    }

    private fun refreshStats(keepMessage: Boolean = false) {
        if (!::stats.isInitialized || !::practice.isInitialized || !::modeLabel.isInitialized) return
        val mode = practice.controlMode
        modeLabel.text = "النمط: " + if (mode == PracticeControllerView.ControlMode.HUMAN) "بشري — اسحب من الكرة البيضاء للتصويب" else "تلقائي — اضغط تنفيذ تسديدة تلقائية"
        if (!keepMessage) {
            stats.text = practice.engine.speedSummary() +
                "\nتتبع المسارات: " + if (practice.trackingEnabled) "مفعّل" else "متوقف"
        }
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
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48)
        ).apply { setMargins(0, dp(4), 0, dp(4)) }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}