package com.siyan.shenyu.yuheng.ui

import android.app.Activity
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.siyan.shenyu.yuheng.Prefs
import com.siyan.shenyu.yuheng.R
import com.siyan.shenyu.yuheng.data.AppListBuilder
import com.siyan.shenyu.yuheng.data.AppRepository
import com.siyan.shenyu.yuheng.data.IconLoader
import com.siyan.shenyu.yuheng.model.AppEntry
import com.siyan.shenyu.yuheng.model.Row
import com.siyan.shenyu.yuheng.notification.BadgeStore
import com.siyan.shenyu.yuheng.ui.widget.ElasticDragDismissFrameLayout
import com.siyan.shenyu.yuheng.ui.widget.ScrollbarHandle
import com.siyan.shenyu.yuheng.ui.widget.ScrollbarView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 桌面本体。结构照 `bitpit.launcher.ui.HomeActivity`：
 * 一个 RecyclerView 铺满、ScrollbarView 包一层、所有二级操作都进同一个弹出层。
 */
class HomeActivity : Activity() {

    private lateinit var prefs: Prefs
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var permBanner: TextView
    private lateinit var dateLabel: TextView
    private lateinit var favRow: LinearLayout
    private lateinit var favScroll: HorizontalScrollView
    private lateinit var recycler: RecyclerView
    private lateinit var scrollView: ScrollbarView
    private lateinit var scrollHandle: ScrollbarHandle
    private lateinit var searchOpen: TextView
    private lateinit var searchLayer: FrameLayout
    private lateinit var searchInput: EditText
    private lateinit var searchList: RecyclerView
    private lateinit var searchEmpty: TextView
    private lateinit var popupContainer: FrameLayout
    private lateinit var popupHeader: TextView
    private lateinit var popupList: ListView
    private lateinit var elastic: ElasticDragDismissFrameLayout
    private lateinit var sidePanel: FrameLayout
    private lateinit var sideScrim: View
    private lateinit var sideCard: LinearLayout
    private lateinit var sideSearch: EditText
    private lateinit var sideList: RecyclerView
    private lateinit var sideAdapter: AppRowAdapter
    private var edgeTracking = false
    private var edgeDownX = 0f
    private var edgeDownY = 0f

    private lateinit var adapter: AppRowAdapter
    private lateinit var searchAdapter: AppRowAdapter

    private var all: List<AppEntry> = emptyList()
    private var visible: List<AppEntry> = emptyList()
    private var rows: List<Row> = emptyList()
    private var loading = false

    private val dateRunnable = object : Runnable {
        override fun run() {
            dateLabel.text = SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(Date())
            handler.postDelayed(this, 30_000L)
        }
    }

    private val reloadRunnable = Runnable { load() }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            handler.removeCallbacks(reloadRunnable)
            handler.postDelayed(reloadRunnable, 600L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_home)
        bindViews()
        applyWindowStyle()

        setupRecycler()
        setupSearch()
        setupPopup()
        setupSide()
        setupMenus()
        setupPermission()

        if (!prefs.onboardingDone) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }

        load()
        dateRunnable.run()
    }

    private fun bindViews() {
        permBanner = findViewById(R.id.perm_banner)
        dateLabel = findViewById(R.id.date)
        favRow = findViewById(R.id.fav_row)
        favScroll = findViewById(R.id.fav_scroll)
        recycler = findViewById(R.id.recycler_view)
        scrollView = findViewById(R.id.scroll_view)
        scrollHandle = findViewById(R.id.scrollbar_handle)
        searchOpen = findViewById(R.id.search_open)
        searchLayer = findViewById(R.id.search_layer)
        searchInput = findViewById(R.id.search_input)
        searchList = findViewById(R.id.search_list)
        searchEmpty = findViewById(R.id.search_empty)
        popupContainer = findViewById(R.id.popup_container)
        popupHeader = findViewById(R.id.popup_header)
        popupList = findViewById(R.id.popup_list)
        elastic = findViewById(R.id.elastic_drag_layout)
        sidePanel = findViewById(R.id.side_panel)
        sideScrim = findViewById(R.id.side_scrim)
        sideCard = findViewById(R.id.side_card)
        sideSearch = findViewById(R.id.side_search)
        sideList = findViewById(R.id.side_list)
    }

    private fun applyWindowStyle() {
        window.statusBarColor = 0
        window.navigationBarColor = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.setSystemBarsAppearance(
                0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        }
    }

    // ---------------------------------------------------------------- 列表

    private fun setupRecycler() {
        adapter = AppRowAdapter(
            activity = this,
            iconPx = dp(prefs.listIconSize),
            onClick = { launchApp(it) },
            onLongClick = { showAppMenu(it) },
        )
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
        recycler.setHasFixedSize(false)

        scrollView.bind(recycler)
        scrollView.sectionAt = { position -> adapter.sectionAt(position) }
        scrollView.onSectionChanged = { section -> scrollHandle.setSection(section) }

        searchAdapter = AppRowAdapter(
            activity = this,
            iconPx = dp(prefs.listIconSize),
            onClick = { launchApp(it) },
            onLongClick = { showAppMenu(it) },
        )
        searchList.layoutManager = LinearLayoutManager(this)
        searchList.adapter = searchAdapter
    }

    private fun load() {
        if (loading) return
        loading = true
        scope.launch {
            val list = withContext(Dispatchers.IO) { AppRepository.queryAll(this@HomeActivity) }
            all = list
            refresh()
            loading = false
        }
    }

    /** 首屏 = 用户在引导里挑的 1–7 个应用；没挑过则退回全部 */
    private fun homeList(): List<AppEntry> {
        val hidden = prefs.hidden
        val pinned = prefs.pinned
        if (pinned.isEmpty()) {
            return all.filter { it.key !in hidden && (prefs.showSystem || !it.isSystem) }
        }
        val byKey = all.associateBy { it.key }
        return pinned.mapNotNull { byKey[it] }.filter { it.key !in hidden }
    }

    /** 侧边栏 = 全部应用（受隐藏/系统应用开关影响） */
    private fun allVisible(): List<AppEntry> {
        val hidden = prefs.hidden
        return all.filter { it.key !in hidden && (prefs.showSystem || !it.isSystem) }
    }

    private fun refresh() {
        visible = homeList()
        adapter.iconPx = dp(prefs.listIconSize)
        searchAdapter.iconPx = dp(prefs.listIconSize)
        if (this::sideAdapter.isInitialized) sideAdapter.iconPx = dp(prefs.listIconSize)
        // 首屏只有几个应用时不加字母分组，列表更干净
        rows = if (visible.size <= Prefs.MAX_PINNED) {
            visible.map { Row.App(it) }
        } else {
            AppListBuilder.build(visible)
        }
        adapter.submit(rows)
        renderFavorites()
        if (searchLayer.visibility == View.VISIBLE) {
            applySearch(searchInput.text?.toString().orEmpty())
        }
    }

    // ---------------------------------------------------------------- 收藏

    private fun renderFavorites() {
        favRow.removeAllViews()
        val favorites = prefs.favorites
        val entries = all.filter { it.key in favorites }
        if (entries.isEmpty()) {
            favScroll.visibility = View.GONE
            return
        }
        favScroll.visibility = View.VISIBLE
        val size = dp(42)
        for (entry in entries) {
            val icon = ImageView(this)
            icon.layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = dp(16) }
            icon.scaleType = ImageView.ScaleType.FIT_CENTER
            icon.tag = entry.key
            favRow.addView(icon)
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    IconLoader.load(this@HomeActivity, entry, size)
                }
                if (icon.tag == entry.key) icon.setImageBitmap(bmp)
            }
            icon.setOnClickListener { launchApp(entry) }
            icon.setOnLongClickListener {
                prefs.toggleFavorite(entry)
                renderFavorites()
                true
            }
        }
    }

    // ---------------------------------------------------------------- 搜索

    private fun setupSearch() {
        searchOpen.setOnClickListener { openSearch() }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = applySearch(s?.toString().orEmpty())
        })
        searchInput.setOnEditorActionListener { _, _, _ ->
            if (searchAdapter.itemCount > 0) {
                searchAdapter.appAt(0)?.let { launchApp(it) }
            }
            true
        }
    }

    private fun openSearch() {
        searchLayer.visibility = View.VISIBLE
        setBackdropBlur(true)
        searchLayer.alpha = 0f
        searchLayer.animate().alpha(1f).setDuration(140).start()
        searchInput.setText("")
        applySearch("")
        searchInput.requestFocus()
        val imm = getSystemService(InputMethodManager::class.java)
        imm?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun closeSearch() {
        searchLayer.visibility = View.GONE
        setBackdropBlur(false)
        val imm = getSystemService(InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    private fun isSearchOpen() = searchLayer.visibility == View.VISIBLE

    private fun applySearch(query: String) {
        val q = query.trim()
        val base = allVisible()
        val matched = if (q.isEmpty()) {
            base
        } else {
            base.filter {
                it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true)
            }
        }
        searchAdapter.submit(matched.map { Row.App(it) })
        searchEmpty.visibility = if (matched.isEmpty()) View.VISIBLE else View.GONE
        searchEmpty.text = if (q.isEmpty()) "输入应用名或包名" else "没有找到「$q」"
    }

    // ---------------------------------------------------------------- 权限

    private fun setupPermission() {
        permBanner.setOnClickListener { openNotificationAccessSettings() }
        if (!hasNotificationAccess() && !prefs.askedNotificationAccess) {
            prefs.askedNotificationAccess = true
            openPopup(
                "开启通知使用权？",
                listOf(
                    "去开启（只统计条数，不读正文）" to { openNotificationAccessSettings() },
                    "以后再说" to { },
                )
            )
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
            toast("系统没有通知使用权设置页")
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun syncPermissionState() {
        permBanner.visibility = if (hasNotificationAccess()) View.GONE else View.VISIBLE
        val badges = BadgeStore.snapshot()
        adapter.showBadges = prefs.showBadges
        searchAdapter.showBadges = prefs.showBadges
        adapter.badgeCounts = badges
        searchAdapter.badgeCounts = badges
    }

    // ---------------------------------------------------------------- 侧边栏

    private fun setupSide() {
        sideAdapter = AppRowAdapter(
            activity = this,
            iconPx = dp(prefs.listIconSize),
            onClick = {
                closeSide()
                launchApp(it)
            },
            onLongClick = { showAppMenu(it) },
        )
        sideList.layoutManager = LinearLayoutManager(this)
        sideList.adapter = sideAdapter

        sideScrim.setOnClickListener { closeSide() }
        sideSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = applySideFilter(s?.toString().orEmpty())
        })
    }

    private fun isSideOpen() = sidePanel.visibility == View.VISIBLE

    private fun openSide() {
        if (isSideOpen()) return
        sideSearch.setText("")
        applySideFilter("")
        sidePanel.visibility = View.VISIBLE
        setBackdropBlur(true)
        sideCard.translationX = sideCard.width.toFloat().coerceAtLeast(1f)
        sideCard.animate().translationX(0f).setDuration(200).start()
    }

    private fun closeSide() {
        if (!isSideOpen()) return
        val imm = getSystemService(InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
        sideCard.animate().translationX(sideCard.width.toFloat()).setDuration(170)
            .withEndAction {
                sidePanel.visibility = View.GONE
                sideCard.translationX = 0f
                setBackdropBlur(false)
            }.start()
    }

    private fun applySideFilter(query: String) {
        val q = query.trim()
        val base = allVisible()
        val list = if (q.isEmpty()) base else base.filter {
            it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true)
        }
        sideAdapter.submit(AppListBuilder.build(list))
    }

    /** 从屏幕右边缘往左滑 40dp 拉出侧边栏 */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                edgeTracking = !isSideOpen() && !isPopupOpen() &&
                    ev.x > window.decorView.width - dp(18)
                edgeDownX = ev.x
                edgeDownY = ev.y
            }

            MotionEvent.ACTION_MOVE -> {
                if (edgeTracking) {
                    val dx = edgeDownX - ev.x
                    val dy = kotlin.math.abs(edgeDownY - ev.y)
                    if (dx > dp(40) && dx > dy * 1.5f) {
                        edgeTracking = false
                        openSide()
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> edgeTracking = false
        }
        return super.dispatchTouchEvent(ev)
    }

    // ---------------------------------------------------------------- 弹层

    private fun setupPopup() {
        findViewById<View>(R.id.dismiss_view).setOnClickListener { closePopup() }
        elastic.onDismiss = { closePopup() }
        elastic.scrollableChild = popupList
    }

    private fun isPopupOpen() = popupContainer.visibility == View.VISIBLE

    /** 打开覆盖层时把背后内容做真高斯模糊（API 31+，低版本静默跳过） */
    private fun setBackdropBlur(blur: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            val effect = if (blur) {
                android.graphics.RenderEffect.createBlurEffect(
                    16f, 16f, android.graphics.Shader.TileMode.CLAMP
                )
            } else {
                null
            }
            recycler.setRenderEffect(effect)
            favScroll.setRenderEffect(effect)
        }
    }

    private fun openPopup(title: String, items: List<Pair<String, () -> Unit>>) {
        if (items.isEmpty()) return
        popupHeader.text = title
        val names = items.map { it.first }
        popupList.adapter = ArrayAdapter(this, R.layout.item_popup_row, R.id.popup_label, names)
        popupList.setOnItemClickListener { _, _, position, _ ->
            val action = items.getOrNull(position)?.second
            closePopup()
            action?.invoke()
        }
        val rowHeight = dp(48)
        popupList.layoutParams = popupList.layoutParams.apply {
            height = rowHeight * items.size.coerceAtMost(6)
        }
        popupContainer.visibility = View.VISIBLE
        popupContainer.alpha = 0f
        popupContainer.animate().alpha(1f).setDuration(130).start()
        setBackdropBlur(true)
    }

    private fun closePopup() {
        if (!isPopupOpen()) return
        popupContainer.animate().alpha(0f).setDuration(110).withEndAction {
            popupContainer.visibility = View.GONE
            setBackdropBlur(false)
        }.start()
    }

    // ---------------------------------------------------------------- 菜单

    private fun setupMenus() {
        val desktopMenu = View.OnLongClickListener { showDesktopMenu(); true }
        findViewById<View>(R.id.clock).setOnLongClickListener(desktopMenu)
        dateLabel.setOnLongClickListener(desktopMenu)
        findViewById<TextView>(R.id.menu_hint).setOnClickListener { showDesktopMenu() }
    }

    private fun showDesktopMenu() {
        val items = mutableListOf<Pair<String, () -> Unit>>()
        items.add(getString(R.string.menu_set_home) to { requestDefaultHome() })
        items.add(getString(R.string.menu_settings) to {
            startActivity(Intent(this, SettingsActivity::class.java))
        })
        if (prefs.hidden.isNotEmpty()) {
            items.add("显示已隐藏的应用（${prefs.hidden.size}）" to {
                prefs.unhideAll()
                refresh()
                toast("已恢复全部隐藏应用")
            })
        }
        items.add(getString(R.string.menu_reload) to { load() })
        openPopup("桌面", items)
    }

    private fun showAppMenu(entry: AppEntry) {
        val items = mutableListOf<Pair<String, () -> Unit>>()

        val shortcuts = listShortcuts(entry)
        if (shortcuts.isNotEmpty()) {
            items.add("快捷方式" to { showShortcutPicker(entry, shortcuts) })
        }

        val inPinned = prefs.pinned.contains(entry.key)
        items.add((if (inPinned) "从首屏移除" else "放到首屏") to {
            val set = prefs.pinned.toMutableSet()
            if (set.contains(entry.key)) {
                set.remove(entry.key)
            } else if (set.size >= Prefs.MAX_PINNED) {
                toast("首屏最多 ${Prefs.MAX_PINNED} 个应用")
            } else {
                set.add(entry.key)
            }
            prefs.pinned = set
            refresh()
        })

        val isFavorite = prefs.favorites.contains(entry.key)
        items.add((if (isFavorite) "取消收藏" else "收藏到顶栏") to {
            val added = prefs.toggleFavorite(entry)
            renderFavorites()
            toast(if (added) "已收藏" else "已取消收藏")
        })

        items.add("从列表隐藏" to {
            prefs.hide(entry)
            refresh()
            toast("已隐藏，长按时钟可恢复")
        })

        items.add(getString(R.string.menu_app_info) to { openAppInfo(entry) })
        items.add(getString(R.string.menu_uninstall) to { requestUninstall(entry) })

        openPopup(entry.label, items)
    }

    private fun showShortcutPicker(
        entry: AppEntry,
        shortcuts: List<android.content.pm.ShortcutInfo>,
    ) {
        val items = shortcuts.map { info ->
            val name = (info.shortLabel ?: info.longLabel ?: info.id).toString()
            name to {
                val launcherApps = getSystemService(LauncherApps::class.java)
                val ok = runCatching {
                    launcherApps?.startShortcut(
                        info.`package`, info.id, null, null, Process.myUserHandle()
                    )
                }.isSuccess
                if (!ok) toast("这条快捷方式启动不了")
            }
        }
        openPopup(entry.label, items)
    }

    /** 读应用快捷方式；非默认桌面时系统会拒绝，静默降级 */
    private fun listShortcuts(entry: AppEntry): List<android.content.pm.ShortcutInfo> {
        val launcherApps = getSystemService(LauncherApps::class.java) ?: return emptyList()
        return runCatching {
            launcherApps.getShortcuts(
                LauncherApps.ShortcutQuery()
                    .setPackage(entry.pkg)
                    .setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                    ),
                Process.myUserHandle()
            )
        }.getOrNull().orEmpty()
    }

    // ---------------------------------------------------------------- 动作

    private fun launchApp(entry: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(entry.pkg, entry.activity))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            startActivity(intent)
            if (isSearchOpen()) closeSearch()
        } catch (t: Throwable) {
            toast("打不开 ${entry.label}：${t.javaClass.simpleName}")
        }
    }

    private fun openAppInfo(entry: AppEntry) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", entry.pkg, null)
        )
        runCatching { startActivity(intent) }.onFailure { toast("系统没有应用信息页") }
    }

    private fun requestUninstall(entry: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${entry.pkg}"))
        runCatching { startActivity(intent) }.onFailure { toast("无法发起卸载") }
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
        for (intent in candidates) {
            if (runCatching { startActivity(intent) }.isSuccess) return
        }
        toast("系统没有默认桌面入口，请到设置里手动选择")
    }

    // ---------------------------------------------------------------- 生命周期

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(packageReceiver, filter)
        }
        load()
    }

    override fun onStop() {
        runCatching { unregisterReceiver(packageReceiver) }
        handler.removeCallbacks(reloadRunnable)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (all.isNotEmpty()) refresh()
        syncPermissionState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isSearchOpen()) closeSearch()
        if (isSideOpen()) closeSide()
        closePopup()
        (recycler.layoutManager as? LinearLayoutManager)?.scrollToPosition(0)
    }

    @Deprecated("Activity#onBackPressed")
    override fun onBackPressed() {
        if (isSideOpen()) {
            closeSide()
            return
        }
        if (isPopupOpen()) {
            closePopup()
            return
        }
        if (isSearchOpen()) {
            closeSearch()
            return
        }
        // 桌面本身：不退出
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        adapter.dispose()
        searchAdapter.dispose()
        scope.cancel()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- 工具

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQ_ROLE_HOME = 1001
    }
}
