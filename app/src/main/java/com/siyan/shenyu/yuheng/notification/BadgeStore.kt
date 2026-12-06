package com.siyan.shenyu.yuheng.notification

/**
 * 通知徽标的唯一数据源。
 *
 * 监听服务负责写，列表/收藏行负责读。用包名做 key，不落盘、不上传。
 */
object BadgeStore {

    private val counts = HashMap<String, Int>()

    @Volatile
    var version: Int = 0
        private set

    fun snapshot(): Map<String, Int> = HashMap(counts)

    fun countOf(pkg: String): Int = counts[pkg] ?: 0

    fun replace(map: Map<String, Int>) {
        counts.clear()
        counts.putAll(map)
        version++
    }

    fun clear() = replace(emptyMap())
}
