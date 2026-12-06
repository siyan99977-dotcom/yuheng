package com.siyan.shenyu.yuheng.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import com.siyan.shenyu.yuheng.model.AppEntry

/**
 * 图标缓存。桌面要一次画上百个图标，必须内存缓存 + 后台解码，
 * 否则每次滑动都在 PackageManager 上做 IPC。
 */
object IconLoader {

    private val cache = object : LruCache<String, Bitmap>(256) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun load(ctx: Context, entry: AppEntry, sizePx: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val key = "${entry.key}@$size"
        cache.get(key)?.let { return it }

        val pm = ctx.packageManager
        val drawable = runCatching { pm.getActivityIcon(entry.cn) }
            .recoverCatching { pm.getApplicationIcon(entry.pkg) }
            .getOrNull()

        val bitmap = drawable?.let {
            runCatching { it.toBitmap(size, size, Bitmap.Config.ARGB_8888) }.getOrNull()
        } ?: letterBitmap(entry.label, size)

        cache.put(key, bitmap)
        return bitmap
    }

    fun clear() = cache.evictAll()

    /** 没有图标（卸载残留/权限异常）时的兜底：深色圆角块 + 首字 */
    private fun letterBitmap(label: String, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFF2A3E56.toInt()
        val r = size * 0.24f
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), r, r, paint)

        val text = label.trim().take(1).ifEmpty { "?" }
        paint.color = 0xFFEAF6FF.toInt()
        paint.textSize = size * 0.44f
        paint.textAlign = Paint.Align.CENTER
        val fm = paint.fontMetrics
        canvas.drawText(text, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint)
        return bmp
    }
}
