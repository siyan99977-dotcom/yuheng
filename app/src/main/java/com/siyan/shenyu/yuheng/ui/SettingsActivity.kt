package com.siyan.shenyu.yuheng.ui

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.siyan.shenyu.yuheng.Prefs
import com.siyan.shenyu.yuheng.R

/**
 * 桌面设置。M0 只放能立刻生效的几项：列数、图标大小、文字、系统应用过滤、布局重置。
 */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(buildContent())
    }

    private fun buildContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0A1626.toInt())
        }

        // 顶栏
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(18), dp(12), dp(12))
        }
        bar.addView(TextView(this).apply {
            text = "‹"
            textSize = 26f
            setTextColor(0xFFEAF6FF.toInt())
            setPadding(dp(8), 0, dp(14), 0)
            setOnClickListener { finish() }
        })
        bar.addView(TextView(this).apply {
            text = getString(R.string.settings_title)
            textSize = 18f
            setTextColor(0xFFEAF6FF.toInt())
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(bar)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(6), dp(18), dp(36))
        }
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // 列数
        section("桌面列数")
        val columnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(8))
        }
        listOf(3, 4, 5, 6).forEach { n ->
            columnRow.addView(TextView(this).apply {
                text = n.toString()
                gravity = Gravity.CENTER
                textSize = 15f
                setTextColor(if (prefs.columns == n) 0xFF0A1626.toInt() else 0xFFEAF6FF.toInt())
                setBackgroundColor(if (prefs.columns == n) 0xFF7FD3FF.toInt() else 0x33FFFFFF)
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener {
                    prefs.columns = n
                    recreate()
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            })
        }
        content.addView(columnRow)

        // 图标大小
        section("图标大小  ${(prefs.iconScale * 100).toInt()}%")
        content.addView(SeekBar(this).apply {
            max = 70
            progress = ((prefs.iconScale - 0.7f) * 100).toInt().coerceIn(0, 70)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    prefs.iconScale = 0.7f + value / 100f
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        })

        // 开关
        content.addView(switchRow("桌面显示应用名", prefs.showLabels) { prefs.showLabels = it })
        content.addView(switchRow("抽屉显示系统应用", prefs.showSystem) { prefs.showSystem = it })

        // 权限
        section("权限")
        content.addView(clickRow("通知使用权（应用列表未读徽标）") {
            runCatching {
                startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
            }
        })

        // 重置
        content.addView(TextView(this).apply {
            text = "重置桌面布局"
            textSize = 14f
            setTextColor(0xFFFF9C9C.toInt())
            setPadding(0, dp(24), 0, dp(8))
            setOnClickListener {
                prefs.resetHome()
                Toast.makeText(this@SettingsActivity, "已重置，回到桌面即铺满全部应用", Toast.LENGTH_SHORT).show()
            }
        })

        content.addView(TextView(this).apply {
            text = "玉衡 M0 · 桌面骨架版\n包名 com.siyan.shenyu.yuheng · 本机数据，不联网"
            textSize = 11f
            setTextColor(0xFF7A8FA6.toInt())
            setPadding(0, dp(28), 0, 0)
        })

        return root
    }

    private fun section(title: String) {
        content.addView(TextView(this).apply {
            text = title
            textSize = 12f
            setTextColor(0xFF9AB0C8.toInt())
            setPadding(0, dp(20), 0, dp(6))
        })
    }

    private fun clickRow(label: String, onClick: () -> Unit): View {
        return TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(0xFFE7ECF3.toInt())
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener { onClick() }
        }
    }

    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(0xFFEAF6FF.toInt())
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        })
        return row
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
