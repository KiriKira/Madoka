package com.callagent.host.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup

/**
 * The dial pad's bottom row: SIM choice on the left, the call button centered.
 * When the SIM chips would reach under the centered button, the chips go on
 * their own line above it. The choice is made while measuring, so no frame is
 * ever drawn with the two overlapping and nothing moves when a chip is tapped.
 */
internal class DialerBottomRow(
    context: Context,
    private val chips: View,
    private val call: View,
    private val callWidth: Int,
    private val callHeight: Int,
    private val gap: Int
) : ViewGroup(context) {
    /** True when the chips sit above the call button rather than beside it. */
    var stacked = false
        private set

    init {
        addView(chips)
        addView(call)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val inner = (width - paddingLeft - paddingRight).coerceAtLeast(0)
        call.measure(MeasureSpec.makeMeasureSpec(callWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(callHeight, MeasureSpec.EXACTLY))
        chips.measure(MeasureSpec.makeMeasureSpec(inner, MeasureSpec.AT_MOST),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        stacked = chips.visibility != GONE && chips.measuredWidth > 0 &&
            chips.measuredWidth + gap > (inner - callWidth) / 2
        val content = if (stacked) chips.measuredHeight + gap + callHeight
        else maxOf(chips.measuredHeight, callHeight)
        setMeasuredDimension(width, content + paddingTop + paddingBottom)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val inner = r - l - paddingLeft - paddingRight
        val callLeft = paddingLeft + (inner - callWidth) / 2
        if (stacked) {
            val chipsLeft = paddingLeft + (inner - chips.measuredWidth) / 2
            chips.layout(chipsLeft, paddingTop, chipsLeft + chips.measuredWidth, paddingTop + chips.measuredHeight)
            val callTop = paddingTop + chips.measuredHeight + gap
            call.layout(callLeft, callTop, callLeft + callWidth, callTop + callHeight)
        } else {
            val rowHeight = maxOf(chips.measuredHeight, callHeight)
            val chipsTop = paddingTop + (rowHeight - chips.measuredHeight) / 2
            chips.layout(paddingLeft, chipsTop, paddingLeft + chips.measuredWidth, chipsTop + chips.measuredHeight)
            val callTop = paddingTop + (rowHeight - callHeight) / 2
            call.layout(callLeft, callTop, callLeft + callWidth, callTop + callHeight)
        }
    }
}
