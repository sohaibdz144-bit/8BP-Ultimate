package com.sohaibdz.bpultimate

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val blue = 0xFF168BFF.toInt()
    private val dark = 0xFF090D14.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun showHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(dark)
        }
        root.addView(TextView(this).apply {
            text = "8BP ULTIMATE"
            textSize = 28f
            setTextColor(blue)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Floating companion • Black / Blue"
            textSize = 14f
            setTextColor(0xFFCFD8E5.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 28)
        })
        root.addView(actionButton("تفعيل القائمة العائمة") { enablePanel() })
        root.addView(actionButton("وضع التدريب المستقل") { showTraining() })
        root.addView(actionButton("حول التطبيق") { showAbout() })
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(0xFF10243A.toInt())
        setOnClickListener { action() }
        val p = LinearLayout.LayoutParams(-1, -2)
        p.setMargins(0, 8, 0, 8)
        layoutParams = p
    }

    private fun enablePanel() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")))
            return
        }
        startService(Intent(this, FloatingPanelService::class.java))
    }

    private fun showTraining() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
            setBackgroundColor(dark)
        }
        root.addView(TextView(this).apply {
            text = "وضع التدريب"
            textSize = 24f
            setTextColor(blue)
        })
        root.addView(TextView(this).apply {
            text = "هذه مساحة تدريب مستقلة. أدخل زاوية التصويب يدوياً لتتعلم اتجاه المسار. لا تتم قراءة شاشة اللعبة أو التحكم فيها."
            textSize = 16f
            setTextColor(0xFFE3EAF4.toInt())
            setPadding(0, 18, 0, 18)
        })
        root.addView(actionButton("رجوع") { showHome() })
        setContentView(root)
    }

    private fun showAbout() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
            setBackgroundColor(dark)
        }
        root.addView(TextView(this).apply {
            text = "8BP Ultimate\nواجهة عائمة تجريبية بالأسود والأزرق. لا تتصل باللعبة ولا تنفذ حركات داخلها."
            textSize = 17f
            setTextColor(0xFFE3EAF4.toInt())
        })
        root.addView(actionButton("رجوع") { showHome() })
        setContentView(root)
    }
}
