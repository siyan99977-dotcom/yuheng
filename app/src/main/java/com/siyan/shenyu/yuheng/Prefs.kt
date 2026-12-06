package com.siyan.shenyu.yuheng

import android.content.Context
import com.siyan.shenyu.yuheng.model.AppEntry

/**
 * 本地设置。全部落在 SharedPreferences，不联网、不上传。
 */
class Prefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("yuheng_prefs", Context.MODE_PRIVATE)

    /** 桌面布局。null = 还没初始化过，第一次启动时把全部应用铺到桌面 */
    var homeKeys: String?
        get() = sp.getString(KEY_HOME, null)
        set(v) = sp.edit().putString(KEY_HOME, v).apply()

    /** 桌面列数 4~6 */
    var columns: Int
        get() = sp.getInt(KEY_COLUMNS, 4).coerceIn(3, 6)
        set(v) = sp.edit().putInt(KEY_COLUMNS, v.coerceIn(3, 6)).apply()

    /** 图标缩放 0.8~1.3 */
    var iconScale: Float
        get() = sp.getFloat(KEY_ICON_SCALE, 1f).coerceIn(0.7f, 1.4f)
        set(v) = sp.edit().putFloat(KEY_ICON_SCALE, v.coerceIn(0.7f, 1.4f)).apply()

    /** 抽屉里是否显示系统应用 */
    var showSystem: Boolean
        get() = sp.getBoolean(KEY_SHOW_SYSTEM, true)
        set(v) = sp.edit().putBoolean(KEY_SHOW_SYSTEM, v).apply()

    /** 桌面文字是否显示 */
    var showLabels: Boolean
        get() = sp.getBoolean(KEY_LABELS, true)
        set(v) = sp.edit().putBoolean(KEY_LABELS, v).apply()


    /** 收藏应用（顶栏快捷行），存 `包名/Activity` */
    var favorites: Set<String>
        get() = sp.getStringSet(KEY_FAVORITES, emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet(KEY_FAVORITES, v).apply()

    /** 从列表里隐藏的应用 */
    var hidden: Set<String>
        get() = sp.getStringSet(KEY_HIDDEN, emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet(KEY_HIDDEN, v).apply()

    fun toggleFavorite(entry: com.siyan.shenyu.yuheng.model.AppEntry): Boolean {
        val set = favorites.toMutableSet()
        val added = if (set.contains(entry.key)) {
            set.remove(entry.key); false
        } else {
            set.add(entry.key); true
        }
        favorites = set
        return added
    }

    fun hide(entry: com.siyan.shenyu.yuheng.model.AppEntry) {
        hidden = hidden.toMutableSet().apply { add(entry.key) }
    }

    fun unhideAll() {
        hidden = emptySet()
    }

    /** 首屏显示的应用（最多 7 个，存 `包名/Activity`）。空集 = 显示全部应用 */
    var pinned: Set<String>
        get() = sp.getStringSet(KEY_PINNED, emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet(KEY_PINNED, v).apply()

    /** 首次引导是否走完 */
    var onboardingDone: Boolean
        get() = sp.getBoolean(KEY_ONBOARDING, false)
        set(v) = sp.edit().putBoolean(KEY_ONBOARDING, v).apply()

    /** 列表图标尺寸（dp） */
    var listIconSize: Int
        get() = sp.getInt(KEY_LIST_ICON, 38).coerceIn(28, 52)
        set(v) = sp.edit().putInt(KEY_LIST_ICON, v.coerceIn(28, 52)).apply()

    /** 是否显示未读徽标 */
    var showBadges: Boolean
        get() = sp.getBoolean(KEY_BADGES, true)
        set(v) = sp.edit().putBoolean(KEY_BADGES, v).apply()

    /** 是否已经主动询问过通知使用权（只问一次，之后走横幅入口） */
    var askedNotificationAccess: Boolean
        get() = sp.getBoolean(KEY_ASKED_NOTIF, false)
        set(v) = sp.edit().putBoolean(KEY_ASKED_NOTIF, v).apply()

    fun homeKeyList(): List<String>? {
        val raw = homeKeys ?: return null
        return raw.split(SEP).filter { it.isNotBlank() }
    }

    fun saveHome(list: List<AppEntry>) {
        homeKeys = list.joinToString(SEP) { it.key }
    }

    fun saveHomeKeys(keys: List<String>) {
        homeKeys = keys.joinToString(SEP)
    }

    fun resetHome() {
        sp.edit().remove(KEY_HOME).apply()
    }

    companion object {
        private const val KEY_HOME = "home_keys"
        private const val KEY_COLUMNS = "columns"
        private const val KEY_ICON_SCALE = "icon_scale"
        private const val KEY_SHOW_SYSTEM = "show_system"
        private const val KEY_LABELS = "show_labels"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_HIDDEN = "hidden"
        private const val KEY_ASKED_NOTIF = "asked_notification_access"
        private const val KEY_ONBOARDING = "onboarding_done"
        private const val KEY_LIST_ICON = "list_icon_size"
        private const val KEY_BADGES = "show_badges"
        private const val KEY_PINNED = "pinned_apps"
        const val MAX_PINNED = 7
        const val SEP = "\n"
    }
}
