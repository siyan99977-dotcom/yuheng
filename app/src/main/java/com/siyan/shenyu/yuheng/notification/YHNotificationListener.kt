package com.siyan.shenyu.yuheng.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * 通知使用权服务：只做计数，不读通知正文、不存内容。
 *
 * 用户没授权时这个服务不会被系统绑定，[BadgeStore] 保持空表，
 * 界面上表现为「没有徽标」，功能降级但不报错。
 */
class YHNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() = recount()

    override fun onListenerDisconnected() = BadgeStore.clear()

    override fun onNotificationPosted(sbn: StatusBarNotification?) = recount()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = recount()

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = recount()

    private fun recount() {
        val map = HashMap<String, Int>()
        runCatching { activeNotifications }
            .getOrNull()
            ?.forEach { sbn ->
                val pkg = sbn?.packageName ?: return@forEach
                if (pkg == packageName) return@forEach
                val flags = sbn.notification?.flags ?: 0
                // 常驻通知（音乐、下载进度）不参与计数，否则一直挂着
                if (flags and Notification.FLAG_ONGOING_EVENT != 0) return@forEach
                if (flags and Notification.FLAG_GROUP_SUMMARY != 0) return@forEach
                map[pkg] = (map[pkg] ?: 0) + 1
            }
        BadgeStore.replace(map)
    }
}
