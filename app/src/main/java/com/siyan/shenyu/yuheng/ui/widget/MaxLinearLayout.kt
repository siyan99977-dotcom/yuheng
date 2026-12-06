package com.siyan.shenyu.yuheng.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout

/** 照 `bitpit.launcher.ui.MaxLinearLayout`：把宽度封顶，弹层在平板上不会拉得过宽。 */
class MaxLinearLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    var maxWidthPx: Int = 0

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (maxWidthPx > 0) {
            val size = View.MeasureSpec.getSize(widthMeasureSpec)
            if (size > maxWidthPx) {
                super.onMeasure(
                    View.MeasureSpec.makeMeasureSpec(maxWidthPx, View.MeasureSpec.EXACTLY),
                    heightMeasureSpec,
                )
                return
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
