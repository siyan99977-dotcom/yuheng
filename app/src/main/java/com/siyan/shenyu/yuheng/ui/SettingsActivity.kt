package com.siyan.shenyu.yuheng.ui

import android.app.Activity
import android.content.Intent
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
 * 桌面设置。全部是圆角玻璃卡片，不再是直角色块。
 */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(build())
    }

    private fun build(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_home)
        }
        root.addView(topBar())

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(2), dp(16), dp(40))
        }
        content.addView(appearanceCard())
        content.addView(listCard())
        content.addView(permissionCard())
        content.addView(aboutCard())

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(content)
        }
        root.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        return root
    }

    private fun topBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(12))
        }
        bar.addView(TextView(this).apply {
            text = "‹"
            textSize = 24f
            setTextColor(getColor(R.color.text_primary))
            setPadding(dp(6), 0, dp(14), 0)
            setOnClickListener { finish() }
        })
        bar.addView(TextView(this).apply {
            text = getString(R.string.settings_title)
            textSize = 18f
            setTextColor(getColor(R.color.text_primary))
        })
        return bar
    }

    private fun card(title: String, block: LinearLayout.() -> Unit): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(14) }
        }
        wrap.addView(TextView(this).apply {
            text = title
            textSize = 11f
            letterSpacing = 0.1f
            setTextColor(getColor(R.color.text_secondary))
            setPadding(dp(6), dp(10), 0, dp(7))
        })
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_glass_card)
            setPadding(dp(16), dp(6), dp(16), dp(8))
        }
        box.block()
        wrap.addView(box)
        return wrap
    }

    private fun appearanceCard(): View = card("外观") {
        addView(iconSizeRow())
        addView(divider())
        addView(switchRow("显示未读徽标", prefs.showBadges) { prefs.showBadges = it })
    }

    private fun listCard(): View = card("列表") {
        addView(switchRow("显示系统应用", prefs.showSystem) { prefs.showSystem = it })
        addView(divider())
        addView(clickRow("恢复全部隐藏应用") {
            prefs.unhideAll()
            Toast.makeText(this@SettingsActivity, "已恢复", Toast.LENGTH_SHORT).show()
        })
    }

    private fun permissionCard(): View = card("权限") {
        addView(clickRow("通知使用权（未读徽标）") {
            runCatching {
                startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
            }
        })
        addView(divider())
        addView(clickRow("重新运行初次引导") {
            prefs.onboardingDone = false
            startActivity(Intent(this@SettingsActivity, OnboardingActivity::class.java))
            finish()
        })
    }

    private fun aboutCard(): View = card("关于") {
        addView(TextView(this@SettingsActivity).apply {
            text = "神羽 · 玉衡 0.4.0\n包名 com.siyan.shenyu.yuheng\n本机数据，不联网，不读壁纸"
            textSize = 11.5f
            setTextColor(getColor(R.color.text_faint))
            setPadding(0, dp(12), 0, dp(12))
        })
    }

    private fun iconSizeRow(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(2))
        }
        val label = TextView(this).apply {
            text = "列表图标大小  ${prefs.listIconSize}dp"
            textSize = 14f
            setTextColor(getColor(R.color.text_primary))
        }
        val seek = SeekBar(this).apply {
            max = 24
            progress = (prefs.listIconSize - 28).coerceIn(0, 24)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    prefs.listIconSize = 28 + value
                    label.text = "列表图标大小  ${prefs.listIconSize}dp"
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }
        box.addView(label)
        box.addView(seek)
        return box
    }

    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(13), 0, dp(13))
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(getColor(R.color.text_primary))
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        })
        return row
    }

    private fun clickRow(label: String, onClick: () -> Unit): View {
        return TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(getColor(R.color.text_primary))
            setPadding(0, dp(15), 0, dp(15))
            setOnClickListener { onClick() }
        }
    }

    private fun divider(): View = View(this).apply {
        setBackgroundColor(0x1AFFFFFF)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
