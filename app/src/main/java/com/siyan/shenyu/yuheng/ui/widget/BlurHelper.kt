package com.siyan.shenyu.yuheng.ui.widget

import android.app.Dialog
import android.os.Build
import android.view.WindowManager

/**
 * 窗口级背景模糊（液态玻璃的"真模糊"部分）。
 *
 * Android 只有 31+ 才给应用开放 blur-behind；部分 ROM（含国产）会忽略这个请求，
 * 所以全部包在 runCatching 里——失败时退化成半透明玻璃，不崩、不报错。
 */
object BlurHelper {

    const val DEFAULT_RADIUS = 42

    fun applyDialogBlur(dialog: Dialog, radius: Int = DEFAULT_RADIUS) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val window = dialog.window ?: return
        runCatching {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            val lp = window.attributes
            lp.blurBehindRadius = radius
            window.attributes = lp
            window.setBackgroundBlurRadius(radius)
        }
    }

    /** 系统是否允许跨窗口模糊（Android 12+ 才有这个判断） */
    fun isCrossWindowBlurEnabled(windowManager: WindowManager): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
    }
}
