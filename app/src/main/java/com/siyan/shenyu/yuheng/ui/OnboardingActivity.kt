package com.siyan.shenyu.yuheng.ui

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.ListView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.siyan.shenyu.yuheng.Prefs
import com.siyan.shenyu.yuheng.R
import com.siyan.shenyu.yuheng.data.AppRepository
import com.siyan.shenyu.yuheng.data.IconLoader
import com.siyan.shenyu.yuheng.model.AppEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 首次安装引导，四步：
 *
 * 1. 说明边界（不联网 / 不读壁纸 / 只读应用清单）
 * 2. **挑 1–7 个应用放到首屏**，其余收进侧边栏
 * 3. 通知使用权（未读徽标）
 * 4. 设为默认桌面（桌面管理器）
 */
class OnboardingActivity : Activity() {

    private lateinit var prefs: Prefs
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var stepLabel: TextView
    private lateinit var title: TextView
    private lateinit var body: TextView
    private lateinit var dots: LinearLayout
    private lateinit var primary: TextView
    private lateinit var secondary: TextView
    private lateinit var appList: ListView

    private val apps = ArrayList<AppEntry>()
    private val picked = LinkedHashSet<String>()
    private var pickAdapter: PickAdapter? = null
    private var step = STEP_WELCOME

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
        appList = findViewById(R.id.ob_app_list)

        primary.setOnClickListener { onPrimary() }
        secondary.setOnClickListener { onSecondary() }
        setupPickList()
        loadApps()
        render()
    }

    // ---------------------------------------------------------------- 选应用

    private fun setupPickList() {
        pickAdapter = PickAdapter()
        appList.adapter = pickAdapter
        appList.setOnItemClickListener { _, _, position, _ ->
            val entry = apps.getOrNull(position) ?: return@setOnItemClickListener
            if (picked.contains(entry.key)) {
                picked.remove(entry.key)
            } else {
                if (picked.size >= Prefs.MAX_PINNED) {
                    toast("首屏最多 ${Prefs.MAX_PINNED} 个应用")
                    return@setOnItemClickListener
                }
                picked.add(entry.key)
            }
            pickAdapter?.notifyDataSetChanged()
            updatePickPrimary()
        }
    }

    private fun loadApps() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { AppRepository.queryAll(this@OnboardingActivity) }
            apps.clear()
            apps.addAll(list)
            pickAdapter?.notifyDataSetChanged()
        }
    }

    private fun updatePickPrimary() {
        primary.text = if (picked.isEmpty()) {
            "选 1–${Prefs.MAX_PINNED} 个应用（必选）"
        } else {
            "下一步（已选 ${picked.size}/${Prefs.MAX_PINNED}）"
        }
    }

    private inner class PickAdapter : BaseAdapter() {
        override fun getCount(): Int = apps.size

        override fun getItem(position: Int): AppEntry = apps[position]

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(this@OnboardingActivity)
                .inflate(R.layout.item_pick_app, parent, false)
            val entry = apps[position]
            view.findViewById<TextView>(R.id.pick_label).text = entry.label
            view.findViewById<CheckBox>(R.id.pick_check).isChecked = picked.contains(entry.key)

            val icon = view.findViewById<ImageView>(R.id.pick_icon)
            icon.tag = entry.key
            icon.setImageDrawable(null)
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    IconLoader.load(this@OnboardingActivity, entry, dp(32))
                }
                if (icon.tag == entry.key) icon.setImageBitmap(bmp)
            }
            return view
        }
    }

    // ---------------------------------------------------------------- 步骤

    private fun onPrimary() {
        when (step) {
            STEP_WELCOME -> {
                step = STEP_PICK
                render()
            }

            STEP_PICK -> {
                if (picked.isEmpty()) {
                    toast("先选至少一个应用")
                    return
                }
                prefs.pinned = picked.toSet()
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
            STEP_PICK -> {
                // 跳过 = 首屏显示全部应用
                prefs.pinned = emptySet()
                step = STEP_NOTIFICATION
                render()
            }

            STEP_NOTIFICATION -> {
                step = STEP_HOME
                render()
            }

            STEP_HOME -> finishOnboarding()
        }
    }

    private fun render() {
        appList.visibility = if (step == STEP_PICK) View.VISIBLE else View.GONE
        when (step) {
            STEP_WELCOME -> {
                stepLabel.text = "第 1 步 / 共 4 步"
                title.text = "神羽 · 玉衡"
                body.text = buildString {
                    append("一个纯本地的 Android 桌面。\n\n")
                    append("· 不联网，没有账号，没有统计\n")
                    append("· 不读你的壁纸，界面用自己的深色玻璃底\n")
                    append("· 只读取已安装应用的清单，不读系统桌面布局\n\n")
                    append("下一步会让你挑几个应用放首屏，其余收进侧边栏。")
                }
                primary.text = "开始配置"
                secondary.visibility = View.GONE
            }

            STEP_PICK -> {
                stepLabel.text = "第 2 步 / 共 4 步"
                title.text = "首屏放什么"
                body.text = "挑 1–${Prefs.MAX_PINNED} 个最常用的应用。其余应用不会消失——从屏幕右边缘往左滑就能拉出侧边栏，那里能搜到全部。"
                updatePickPrimary()
                secondary.text = "跳过（首屏显示全部应用）"
                secondary.visibility = View.VISIBLE
            }

            STEP_NOTIFICATION -> {
                stepLabel.text = "第 3 步 / 共 4 步"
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
                stepLabel.text = "第 4 步 / 共 4 步"
                title.text = "设为默认桌面"
                body.text = buildString {
                    append("把玉衡设成默认桌面（桌面管理器）之后：\n\n")
                    append("· 按 Home 键 / 上滑回主屏会回到玉衡\n")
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
        val size = dp(8)
        val margin = dp(6)
        repeat(TOTAL_STEPS) { index ->
            val dot = View(this)
            val lp = LinearLayout.LayoutParams(size, size)
            lp.marginEnd = margin
            dot.layoutParams = lp
            dot.setBackgroundResource(if (index == step) R.drawable.dot_on else R.drawable.dot_off)
            dots.addView(dot)
        }
    }

    // ---------------------------------------------------------------- 权限

    private fun hasNotificationAccess(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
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
        if (requestCode == REQ_ROLE_HOME) finishOnboarding()
    }

    override fun onResume() {
        super.onResume()
        if (step == STEP_NOTIFICATION && hasNotificationAccess()) {
            step = STEP_HOME
            render()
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

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val STEP_WELCOME = 0
        private const val STEP_PICK = 1
        private const val STEP_NOTIFICATION = 2
        private const val STEP_HOME = 3
        private const val TOTAL_STEPS = 4
        private const val REQ_ROLE_HOME = 2001
    }
}
