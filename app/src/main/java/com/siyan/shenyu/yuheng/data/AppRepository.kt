package com.siyan.shenyu.yuheng.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import com.siyan.shenyu.yuheng.Prefs
import com.siyan.shenyu.yuheng.model.AppEntry
import java.text.Collator
import java.util.Locale

/**
 * 应用清单来源。查询一次缓存住，收到安装/卸载广播时由调用方触发 [queryAll] 刷新。
 */
object AppRepository {

    @Volatile
    var all: List<AppEntry> = emptyList()
        private set

    /** 查询所有带 LAUNCHER 入口的应用（排除自己），按中文拼音排序 */
    fun queryAll(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val self = ctx.packageName
        val out = ArrayList<AppEntry>(resolved.size)
        for (ri in resolved) {
            val ai = ri.activityInfo ?: continue
            if (ai.packageName == self) continue
            val label = runCatching { ri.loadLabel(pm)?.toString() }.getOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: ai.packageName
            val flags = ri.activityInfo.applicationInfo?.flags ?: 0
            out.add(
                AppEntry(
                    label = label,
                    pkg = ai.packageName,
                    activity = ai.name,
                    isSystem = flags and ApplicationInfo.FLAG_SYSTEM != 0,
                )
            )
        }

        val collator = Collator.getInstance(Locale.CHINA)
        out.sortWith(Comparator { a, b -> collator.compare(a.label, b.label) })

        all = out
        return out
    }

    /** 桌面列表：首次启动返回全部应用并落盘 */
    fun homeApps(prefs: Prefs): List<AppEntry> {
        val keys = prefs.homeKeyList()
        if (keys == null) {
            val defaults = all
            prefs.saveHome(defaults)
            return defaults
        }
        val byKey = all.associateBy { it.key }
        return keys.mapNotNull { byKey[it] }
    }

    fun addToHome(prefs: Prefs, entry: AppEntry): Boolean {
        val keys = (prefs.homeKeyList() ?: all.map { it.key }).toMutableList()
        if (keys.contains(entry.key)) return false
        keys.add(entry.key)
        prefs.saveHomeKeys(keys)
        return true
    }

    fun removeFromHome(prefs: Prefs, entry: AppEntry) {
        val keys = (prefs.homeKeyList() ?: all.map { it.key }).toMutableList()
        keys.remove(entry.key)
        prefs.saveHomeKeys(keys)
    }
}
