package com.siyan.shenyu.yuheng.model

/** 列表行：字母分组标头 或 应用 */
sealed class Row {
    data class Header(val letter: String) : Row()
    data class App(val entry: AppEntry) : Row()
}
