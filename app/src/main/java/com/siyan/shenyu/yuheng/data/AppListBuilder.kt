package com.siyan.shenyu.yuheng.data

import android.icu.text.AlphabeticIndex
import com.siyan.shenyu.yuheng.model.AppEntry
import com.siyan.shenyu.yuheng.model.Row
import java.util.Locale

/**
 * 把应用列表切成「字母标头 + 应用」的扁平行列表。
 *
 * 中文用 [AlphabeticIndex] 按拼音归桶（A–Z / #），这样「微信」会落到 W，
 * 而不是全部堆在 # 里。ICU 不可用时退回按首字符大写分组。
 */
object AppListBuilder {

    fun build(apps: List<AppEntry>): List<Row> {
        if (apps.isEmpty()) return emptyList()
        return runCatching { buildWithIcu(apps) }.getOrElse { buildByFirstChar(apps) }
    }

    /** 行列表里所有分组的 (字母, 行下标)，给字母索引条用 */
    fun sections(rows: List<Row>): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        rows.forEachIndexed { index, row ->
            if (row is Row.Header) out.add(row.letter to index)
        }
        return out
    }

    private fun buildWithIcu(apps: List<AppEntry>): List<Row> {
        val index = AlphabeticIndex<AppEntry>(Locale.CHINA)
        apps.forEach { index.addRecord(it.label, it) }

        val out = ArrayList<Row>(apps.size + 8)
        for (bucket in index) {
            val records = ArrayList<AppEntry>()
            for (record in bucket) records.add(record.data)
            if (records.isEmpty()) continue
            out.add(Row.Header(normalize(bucket.label)))
            records.forEach { out.add(Row.App(it)) }
        }
        if (out.isEmpty()) return buildByFirstChar(apps)
        return out
    }

    private fun buildByFirstChar(apps: List<AppEntry>): List<Row> {
        val out = ArrayList<Row>(apps.size + 8)
        var current = ""
        for (entry in apps) {
            val letter = letterOf(entry.label)
            if (letter != current) {
                current = letter
                out.add(Row.Header(letter))
            }
            out.add(Row.App(entry))
        }
        return out
    }

    private fun normalize(raw: String?): String {
        val text = raw?.trim().orEmpty()
        return when {
            text.isEmpty() -> "#"
            text == "…" -> "#"
            else -> text.uppercase()
        }
    }

    private fun letterOf(label: String): String {
        val first = label.trim().firstOrNull() ?: return "#"
        return if (first.isLetter() && first.code < 128) first.uppercase() else "#"
    }
}
