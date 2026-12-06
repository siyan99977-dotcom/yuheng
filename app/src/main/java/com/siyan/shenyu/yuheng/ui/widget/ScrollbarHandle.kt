package com.siyan.shenyu.yuheng.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import com.siyan.shenyu.yuheng.R

/**
 * 右侧的滚动手柄：一个圆点 + 当前分组字母。
 * 照 `bitpit.launcher.scrollbar.ScrollbarHandle` 的做法——只负责画，不消费触摸。
 */
class ScrollbarHandle @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val radius = 13 * density

    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x33FFFFFF
    }
    private val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_primary)
        textAlign = Paint.Align.CENTER
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 12f, resources.displayMetrics
        )
        isFakeBoldText = true
    }
    private val rect = RectF()
    private var letter: String = ""
    private val hide = Runnable {
        animate().alpha(0f).setDuration(320).start()
    }

    init {
        alpha = 0f
    }

    fun setSection(section: String) {
        if (section == letter) return
        letter = section
        invalidate()
        flash()
    }

    /** 滚动时露一下，随后自动隐藏 —— 平时不占视线 */
    fun flash() {
        animate().alpha(1f).setDuration(120).start()
        removeCallbacks(hide)
        postDelayed(hide, 1600L)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (letter.isEmpty()) return
        val cx = width / 2f
        val cy = height / 2f
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawRoundRect(rect, radius, radius, bubblePaint)

        val text = if (letter.length > 2) letter.take(2) else letter
        val baseline = cy - (letterPaint.ascent() + letterPaint.descent()) / 2f
        canvas.drawText(text, cx, baseline, letterPaint)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = (radius * 2.4f).toInt()
        setMeasuredDimension(size, size)
    }
}
