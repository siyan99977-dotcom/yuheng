package com.siyan.shenyu.yuheng.model

import android.content.ComponentName

/**
 * 一个可启动的应用条目。
 *
 * [key] 用 `包名/Activity` 形式持久化到桌面布局里，跨版本、跨重装都能对上。
 */
data class AppEntry(
    val label: String,
    val pkg: String,
    val activity: String,
    val isSystem: Boolean = false,
) {
    val cn: ComponentName get() = ComponentName(pkg, activity)
    val key: String get() = "$pkg/$activity"
}
