
package com.qingping.guard

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var statsText: TextView
    private lateinit var protectionSwitch: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refresh()
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(26), dp(22), dp(24))
            setBackgroundColor(0xFFF5F7FA.toInt())
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(TextView(this).apply {
            text = "清屏"
            textSize = 30f
            setTextColor(0xFF172033.toInt())
            setTypeface(null, android.graphics.Typeface.BOLD)
        })

        root.addView(TextView(this).apply {
            text = "本地广告辅助识别与拦截"
            textSize = 14f
            setTextColor(0xFF657086.toInt())
            setPadding(0, dp(4), 0, dp(20))
        })

        statusText = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFF172033.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        root.addView(statusText, matchWrap())

        protectionSwitch = Switch(this).apply {
            text = "启用广告识别规则"
            textSize = 16f
            setTextColor(0xFF172033.toInt())
            setPadding(0, dp(18), 0, dp(18))
            isChecked = StatsStore.isEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                StatsStore.setEnabled(this@MainActivity, checked)
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "识别规则已启用" else "识别规则已暂停",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        root.addView(protectionSwitch, matchWrap())

        addButton(root, "开启 / 管理无障碍服务") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        addButton(root, "打开使用情况访问设置（可选）") {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "当前设备不支持此设置入口", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(sectionTitle("拦截统计"))

        statsText = TextView(this).apply {
            textSize = 15f
            setTextColor(0xFF253047.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        root.addView(statsText, matchWrap())

        addButton(root, "刷新统计") { refresh() }

        addButton(root, "清空统计数据") {
            StatsStore.clear(this)
            refresh()
            Toast.makeText(this, "统计数据已清空", Toast.LENGTH_SHORT).show()
        }

        root.addView(sectionTitle("使用说明"))

        root.addView(TextView(this).apply {
            text = "1. 在系统无障碍设置中手动开启“清屏广告识别服务”。\n\n" +
                "2. 返回清屏，确认广告识别规则已开启。\n\n" +
                "3. 诊断数据用于判断服务是否收到事件、是否读到跳过文字，以及点击执行情况。\n\n" +
                "4. 统计保存在本机，不上传数据。\n\n" +
                "注意：部分图片广告、自绘界面和受保护窗口可能无法识别。本版本不能保证拦截所有广告。"
            textSize = 14f
            setTextColor(0xFF596579.toInt())
            setPadding(0, dp(8), 0, dp(18))
        })

        root.addView(TextView(this).apply {
            text = "版本 1.0.0 · Android 8.0+"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFF8A94A6.toInt())
            setPadding(0, dp(16), 0, 0)
        })

        refresh()
    }

    private fun refresh() {
        val enabled = isAccessibilityEnabled()

        statusText.text = if (enabled) {
            "服务状态：系统无障碍服务已启用"
        } else {
            "服务状态：尚未启用无障碍服务\n请点击下方按钮，在系统设置中手动开启。"
        }

        statsText.text =
            "检测到疑似广告：${StatsStore.detectedCount(this)} 次\n" +
            "成功执行跳过：${StatsStore.successCount(this)} 次\n" +
            "未能执行跳过：${StatsStore.failedCount(this)} 次\n" +
            "最近检测应用：${StatsStore.lastPackage(this)}\n\n" +
            "—— 诊断数据 ——\n" +
            "收到界面事件：${StatsStore.eventCount(this)} 次\n" +
            "识别到跳过文字：${StatsStore.skipTextCount(this)} 次\n" +
            "找到可点击控件：${StatsStore.clickableCount(this)} 次\n" +
            "手势完成：${StatsStore.gestureCount(this)} 次"

        if (::protectionSwitch.isInitialized) {
            protectionSwitch.isChecked = StatsStore.isEnabled(this)
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(
            this,
            AdAccessibilityService::class.java
        ).flattenToString()

        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabled.split(':').any {
            it.equals(expected, ignoreCase = true)
        }
    }

    private fun addButton(
        parent: LinearLayout,
        label: String,
        action: () -> Unit
    ) {
        val button = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }
        parent.addView(button, matchWrap())
    }

    private fun sectionTitle(label: String) = TextView(this).apply {
        text = label
        textSize = 19f
        setTypeface(null, android.graphics.Typeface.BOLD)
        setTextColor(0xFF172033.toInt())
        setPadding(0, dp(22), 0, dp(10))
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
