package com.siyan.shenyu.yuheng.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * 照 `bitpit.launcher.ui.ElasticDragDismissFrameLayout`：往下拖超过阈值就关闭。
 *
 * 只处理「起始点不在可滚动子 View 上」的情况，避免把列表自身的滑动吞掉。
 * 拖动时按 0.55 的阻尼跟随，松手后回弹或回调 [onDismiss]。
 */
class ElasticDragDismissFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    var onDismiss: (() -> Unit)? = null

    /** 弹层里的列表：它不在顶部时，下拉手势应当交给列表滚动 */
    var scrollableChild: android.widget.AbsListView? = null

    private val density = resources.displayMetrics.density
    private val dismissDistance = 150 * density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var downY = 0f
    private var dragging = false
    private var tracking = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = ev.rawY
                tracking = true
                dragging = false
            }

            MotionEvent.ACTION_MOVE -> if (tracking) {
                val dy = ev.rawY - downY
                if (dy > touchSlop && canStartDrag()) {
                    dragging = true
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> tracking = false
        }
        return false
    }

    /** 列表不在顶部时，下拉手势交给列表自己 —— 这条是照 Niagara 的手感来的 */
    private fun canStartDrag(): Boolean {
        val lv = scrollableChild
        return lv == null || lv.firstVisiblePosition == 0
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (dragging) {
                val dy = (event.rawY - downY).coerceAtLeast(0f)
                translationY = dy * 0.55f
                alpha = (1f - dy / (dismissDistance * 1.6f)).coerceIn(0.35f, 1f)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) {
                dragging = false
                val dy = event.rawY - downY
                if (abs(dy) >= dismissDistance) {
                    animate().translationY(height.toFloat()).alpha(0f).setDuration(140)
                        .withEndAction {
                            onDismiss?.invoke()
                            translationY = 0f
                            alpha = 1f
                        }.start()
                } else {
                    animate().translationY(0f).alpha(1f).setDuration(160).start()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
