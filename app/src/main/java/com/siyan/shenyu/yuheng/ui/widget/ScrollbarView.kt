package com.siyan.shenyu.yuheng.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.min

/**
 * 照 `bitpit.launcher.scrollbar.ScrollbarView` 的结构重写。
 *
 * 它的真身其实有两件事：
 * 1. **上下边缘淡出**：`saveLayer` 里先画子 View，再用 `PorterDuff.Mode.DST_IN` 叠一条
 *    LinearGradient（0 → 0x50 黑 → 全黑），按源的 alpha 裁掉内容，所以列表是"渐隐"而不是被盖住。
 *    渐变节点也是照抄的：顶部 (0, 0.66, 1.0)，底部 (0, 0.33, 1.0)。
 * 2. **滚动条 + 触摸分发**：右下角可拖动，拖动时按比例映射到 RecyclerView 位置。
 */
class ScrollbarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val fadeHeight = (80 * density).toInt()
    private val thumbWidth = (5 * density).toInt()
    private val thumbMinHeight = (44 * density).toInt()
    private val touchZone = (28 * density).toInt()

    private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topRect = Rect()
    private val bottomRect = Rect()
    private var topDirty = true
    private var bottomDirty = true

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x55FFFFFF
    }
    private val thumbRect = RectF()
    private var dragging = false
    private var thumbVisible = false
    private val hideThumb = Runnable {
        thumbVisible = false
        invalidate()
    }

    var onSectionChanged: ((String) -> Unit)? = null
    var sectionAt: ((Int) -> String?)? = null

    private val recyclerView: RecyclerView?
        get() = (0 until childCount).map { getChildAt(it) }
            .firstOrNull { it is RecyclerView } as? RecyclerView

    init {
        setWillNotDraw(false)
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            topDirty = true
            bottomDirty = true
            invalidate()
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun bind(recyclerView: RecyclerView) {
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                val total = rv.adapter?.itemCount ?: 0
                val visible = (rv.layoutManager as? LinearLayoutManager)
                    ?.findFirstVisibleItemPosition() ?: 0
                if (total == 0) thumbVisible = false else showThumb()
                computeThumb(rv)
                sectionAt?.invoke(visible)?.let { onSectionChanged?.invoke(it) }
                invalidate()
            }
        })
        post { computeThumb(recyclerView); invalidate() }
    }

    /** 只在下滑/拖动时露一下，静止 1.5 秒后自己消失 */
    private fun showThumb() {
        thumbVisible = true
        invalidate()
        removeCallbacks(hideThumb)
        postDelayed(hideThumb, 1500L)
    }

    private fun computeThumb(rv: RecyclerView) {
        val total = rv.adapter?.itemCount ?: 0
        if (total == 0) {
            thumbVisible = false
            return
        }
        val lm = rv.layoutManager as? LinearLayoutManager ?: return
        val first = lm.findFirstVisibleItemPosition()
        val visible = lm.findLastVisibleItemPosition() - first + 1
        val ratio = visible.toFloat() / total
        val avail = (height - paddingTop - paddingBottom).toFloat().coerceAtLeast(1f)
        val thumbH = (avail * ratio).coerceAtLeast(thumbMinHeight.toFloat()).coerceAtMost(avail)
        val scrollRatio = if (total > visible) first.toFloat() / (total - visible) else 0f
        val top = paddingTop + (avail - thumbH) * scrollRatio.coerceIn(0f, 1f)
        val right = width - paddingRight - (4 * density)
        thumbRect.set(right - thumbWidth, top, right, top + thumbH)
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (width == 0 || height == 0) {
            super.dispatchDraw(canvas)
            return
        }
        if (topDirty) buildTop()
        if (bottomDirty) buildBottom()

        val layer = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        super.dispatchDraw(canvas)
        canvas.drawRect(topRect, topPaint)
        canvas.drawRect(bottomRect, bottomPaint)
        canvas.restoreToCount(layer)

        // 拇指画在 restore 之后，否则会被 DST_IN 一起裁掉
        if (thumbVisible || dragging) canvas.drawRoundRect(
            thumbRect, thumbWidth / 2f, thumbWidth / 2f, thumbPaint
        )
    }

    private fun buildTop() {
        val top = paddingTop
        val avail = (height - paddingTop - paddingBottom).coerceAtLeast(1)
        val h = min(avail, fadeHeight)
        topRect.set(paddingLeft, top, width - paddingRight, top + h)
        topPaint.shader = LinearGradient(
            paddingLeft.toFloat(), top.toFloat(),
            paddingLeft.toFloat(), (top + h).toFloat(),
            intArrayOf(0x00000000, 0x50000000, -0x1000000),
            floatArrayOf(0f, 0.66f, 1f),
            Shader.TileMode.CLAMP,
        )
        topPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        topDirty = false
    }

    private fun buildBottom() {
        val bottom = height - paddingBottom
        val avail = (height - paddingTop - paddingBottom).coerceAtLeast(1)
        val h = min(avail, fadeHeight)
        bottomRect.set(paddingLeft, bottom - h, width - paddingRight, bottom)
        bottomPaint.shader = LinearGradient(
            paddingLeft.toFloat(), (bottom - h).toFloat(),
            paddingLeft.toFloat(), bottom.toFloat(),
            intArrayOf(-0x1000000, 0x50000000, 0x00000000),
            floatArrayOf(0f, 0.33f, 1f),
            Shader.TileMode.CLAMP,
        )
        bottomPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        bottomDirty = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h != oldh) {
            topDirty = true
            bottomDirty = true
        }
    }

    override fun setPadding(left: Int, top: Int, right: Int, bottom: Int) {
        if (paddingTop != top) topDirty = true
        if (paddingBottom != bottom) bottomDirty = true
        super.setPadding(left, top, right, bottom)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val rv = recyclerView ?: return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (event.x >= width - touchZone && event.y > paddingTop &&
                    event.y < height - paddingBottom
                ) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    jumpTo(event.y, rv)
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> if (dragging) {
                jumpTo(event.y, rv)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) {
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun jumpTo(y: Float, rv: RecyclerView) {
        val total = rv.adapter?.itemCount ?: 0
        if (total == 0) return
        val avail = (height - paddingTop - paddingBottom).toFloat().coerceAtLeast(1f)
        val ratio = ((y - paddingTop) / avail).coerceIn(0f, 1f)
        val position = (ratio * (total - 1)).toInt()
        (rv.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(position, 0)
        sectionAt?.invoke(position)?.let { onSectionChanged?.invoke(it) }
    }
}
