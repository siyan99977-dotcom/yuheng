package com.siyan.shenyu.yuheng.ui

import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.siyan.shenyu.yuheng.Prefs
import com.siyan.shenyu.yuheng.R

/**
 * 首次安装引导：三步走完才算配置完成。
 *
 * 1. 说明玉衡的边界（不读壁纸、只读应用清单）
 * 2. 通知使用权（未读徽标）
 * 3. 设为默认桌面（桌面管理器）
 */
class OnboardingActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var stepLabel: TextView
    private lateinit var title: TextView
    private lateinit var body: TextView
    private lateinit var dots: LinearLayout
    private lateinit var primary: TextView
    private lateinit var secondary: TextView

    private var step = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_onboarding)
        stepLabel = findViewById(R.id.ob_step)
        title = findViewById(R.id.ob_title)
        body = findViewById(R.id.ob_body)
        dots = findViewById(R.id.ob_dots)
        primary = findViewById(R.id.ob_primary)
        secondary = findViewById(R.id.ob_secondary)

        primary.setOnClickListener { onPrimary() }
        secondary.setOnClickListener { onSecondary() }
        renderDots()
        render()
    }

    override fun onResume() {
        super.onResume()
        // 从系统设置回来后，如果已经授权就自动前进一步
        if (step == STEP_NOTIFICATION && hasNotificationAccess()) {
            step = STEP_HOME
            render()
        }
    }

    private fun onPrimary() {
        when (step) {
            STEP_WELCOME -> {
                step = STEP_NOTIFICATION
                render()
            }

            STEP_NOTIFICATION -> {
                if (hasNotificationAccess()) {
                    step = STEP_HOME
                    render()
                } else {
                    openNotificationAccessSettings()
                }
            }

            STEP_HOME -> requestDefaultHome()
        }
    }

    private fun onSecondary() {
        when (step) {
            STEP_NOTIFICATION -> {
                step = STEP_HOME
                render()
            }

            STEP_HOME -> finishOnboarding()
        }
    }

    private fun render() {
        when (step) {
            STEP_WELCOME -> {
                stepLabel.text = "第 1 步 / 共 3 步"
                title.text = "神羽 · 玉衡"
                body.text = buildString {
                    append("一个纯本地的 Android 桌面，参考 Niagara 的单列形态。\n\n")
                    append("· 不联网，没有账号，没有统计\n")
                    append("· 不读你的壁纸，界面用自己的深色玻璃底\n")
                    append("· 只读取已安装应用的清单（名字和图标），不读你的桌面布局\n\n")
                    append("接下来两步会把该给的权限一次配好。")
                }
                primary.text = "开始配置"
                secondary.visibility = View.GONE
            }

            STEP_NOTIFICATION -> {
                stepLabel.text = "第 2 步 / 共 3 步"
                title.text = "通知使用权"
                body.text = buildString {
                    append("用来在应用列表右侧显示未读条数。\n\n")
                    append("只统计「哪个应用有几条通知」，不读通知正文，不落盘、不上传。\n\n")
                    append("没有授权也能用，只是不显示徽标。")
                }
                primary.text = if (hasNotificationAccess()) "已授权 · 下一步" else "去开启"
                secondary.text = "跳过"
                secondary.visibility = View.VISIBLE
            }

            STEP_HOME -> {
                stepLabel.text = "第 3 步 / 共 3 步"
                title.text = "设为默认桌面"
                body.text = buildString {
                    append("把玉衡设成默认桌面（桌面管理器）之后：\n\n")
                    append("· 按 Home 键 / 上滑回主屏会回到玉衡，而不是系统桌面\n")
                    append("· 玉衡才算真正接管主屏\n\n")
                    append("不设置也能用，只是主屏仍然是系统桌面。之后可以长按时钟重新设置。")
                }
                primary.text = "设为默认桌面"
                secondary.text = "以后再说"
                secondary.visibility = View.VISIBLE
            }
        }
        renderDots()
    }

    private fun renderDots() {
        dots.removeAllViews()
        val size = (8 * resources.displayMetrics.density).toInt()
        val margin = (6 * resources.displayMetrics.density).toInt()
        repeat(3) { index ->
            val dot = View(this)
            val lp = LinearLayout.LayoutParams(size, size)
            lp.marginEnd = margin
            dot.layoutParams = lp
            dot.setBackgroundResource(if (index == step) R.drawable.dot_on else R.drawable.dot_off)
            dots.addView(dot)
        }
    }

    private fun hasNotificationAccess(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver, "enabled_notification_listeners"
        )
        return flat?.contains(packageName) == true
    }

    private fun openNotificationAccessSettings() {
        val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun requestDefaultHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !rm.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                startActivityForResult(
                    rm.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ_ROLE_HOME
                )
                return
            }
        }
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        var launched = false
        for (intent in candidates) {
            if (runCatching { startActivity(intent) }.isSuccess) {
                launched = true
                break
            }
        }
        if (!launched) finishOnboarding()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_ROLE_HOME) {
            finishOnboarding()
        }
    }

    private fun finishOnboarding() {
        prefs.onboardingDone = true
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    @Deprecated("Activity#onBackPressed")
    override fun onBackPressed() {
        if (step > STEP_WELCOME) {
            step--
            render()
            return
        }
        finishOnboarding()
    }

    companion object {
        private const val STEP_WELCOME = 0
        private const val STEP_NOTIFICATION = 1
        private const val STEP_HOME = 2
        private const val REQ_ROLE_HOME = 2001
    }
}
