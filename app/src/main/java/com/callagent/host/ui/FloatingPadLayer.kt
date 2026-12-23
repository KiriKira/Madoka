package com.callagent.host.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.callagent.host.R
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.R as MaterialR

/**
 * Lies over the page and holds the dial pad where a thumb can reach it. The
 * pad follows the finger on its grip and comes to rest against the nearer
 * edge at the height it was let go; tapping the grip sends it to the other
 * edge. Folded away, a round button in the same corner brings it back.
 * Touches anywhere else go to the page.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class FloatingPadLayer(context: Context, private val pad: DialPadView) : FrameLayout(context) {
    /** The pad came to rest, opened or closed: the pages under it have to keep clear of a new place. */
    var onPlaced: () -> Unit = {}

    /** The pad steps aside while the keyboard is up; its place is kept. */
    var keyboardVisible = false
        set(value) {
            if (field == value) return
            field = value
            applyVisibility()
            if (!value) Motion.pop(if (placement.collapsed) opener else pad)
            onPlaced()
        }

    var placement: DialPadPlacement = DialPadPlacement.load(context)
        private set

    private val opener = FloatingActionButton(context).apply {
        id = R.id.dialer_open
        setImageResource(R.drawable.host_action_dial)
        contentDescription = "拨号"
        backgroundTintList = ColorStateList.valueOf(HostUi.color(context, MaterialR.attr.colorPrimaryContainer))
        imageTintList = ColorStateList.valueOf(HostUi.color(context, MaterialR.attr.colorOnPrimaryContainer))
        setOnClickListener { expand() }
    }
    private val margin = dp(12)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var area: DialPadPlacement.Area? = null
    private var dragging = false
    /** On its way to [placement]; a layout pass must not cut that short. */
    private var settling = false
    /** Told of a cancelled movement as well as a finished one. */
    private val settled = object : AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: Animator) { settling = false }
    }
    private var downX = 0f
    private var downY = 0f
    private var startX = 0f
    private var startY = 0f
    private var velocity: VelocityTracker? = null

    init {
        clipChildren = false
        clipToPadding = false
        addView(pad, LayoutParams(dp(DialPadView.FLOATING_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.LEFT))
        addView(opener, LayoutParams(dp(56), dp(56), Gravity.TOP or Gravity.LEFT))
        applyVisibility()
        pad.grip?.setOnTouchListener { _, event -> drag(event) }
        pad.collapse?.setOnClickListener { setCollapsed(true) }
        pad.switchSide?.setOnClickListener { rest(placement.switched()) }
        pad.grip?.let { grip ->
            ViewCompat.replaceAccessibilityAction(grip, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, "移到另一侧") { _, _ ->
                rest(placement.switched()); true
            }
        }
    }

    /** Where the pad may go, in this layer's pixels. Its keys shrink to the height there. */
    fun setArea(next: DialPadPlacement.Area) {
        if (next == area) return
        area = next
        pad.fit(next.bottom - next.top - 2 * margin)
    }

    /** What the pad, at rest, hides of a pane; valid once this layer is measured. */
    fun coverOf(paneLeft: Int, paneTop: Int, paneRight: Int, paneBottom: Int): PadCover {
        val area = inner() ?: return PadCover.NONE
        if (keyboardVisible) return PadCover.NONE
        val view: View = if (placement.collapsed) opener else pad
        val x = placement.x(area, view.measuredWidth).toInt()
        val y = placement.y(area, view.measuredHeight).toInt()
        return PadCover.of(paneLeft, paneTop, paneRight, paneBottom, x, y, x + view.measuredWidth, y + view.measuredHeight, margin)
    }

    /** Whether the pad itself is on the screen, neither folded away nor replaced by the keyboard. */
    val expanded: Boolean get() = !placement.collapsed && !keyboardVisible
    val side: DialPadPlacement.Side get() = placement.side
    /** The width a page gives up to have the pad beside it rather than over it. */
    val columnWidth: Int get() = dp(DialPadView.FLOATING_WIDTH_DP) + margin

    fun expand() = setCollapsed(false)

    private fun setCollapsed(collapsed: Boolean) {
        if (collapsed == placement.collapsed) return
        placement = placement.copy(collapsed = collapsed).also { it.save(context) }
        val leaving = if (collapsed) pad else opener
        val arriving = if (collapsed) opener else pad
        place(animated = false)
        if (!Motion.enabled || !isLaidOut || keyboardVisible) {
            applyVisibility()
        } else {
            // Both grow out of, and shrink into, the corner the pad rests in.
            listOf(leaving, arriving).forEach { view ->
                halt(view)
                view.pivotX = if (placement.side == DialPadPlacement.Side.LEFT) 0f else view.width.toFloat()
                view.pivotY = view.height * placement.vertical
            }
            leaving.animate().alpha(0f).scaleX(0.6f).scaleY(0.6f).setDuration(120L).setInterpolator(Motion.LEAVE)
                .withEndAction { leaving.visibility = View.INVISIBLE; unscaled(leaving) }.start()
            arriving.visibility = View.VISIBLE
            arriving.alpha = 0f
            arriving.scaleX = 0.6f
            arriving.scaleY = 0.6f
            arriving.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(60L).setDuration(280L)
                .setInterpolator(Motion.ARRIVE).withEndAction(null).start()
        }
        onPlaced()
    }

    private fun applyVisibility() {
        listOf(pad to (!keyboardVisible && !placement.collapsed), opener to (!keyboardVisible && placement.collapsed)).forEach { (view, shown) ->
            halt(view)
            unscaled(view)
            // Laid out even while hidden, so it opens at its place and not from the corner of the screen.
            view.visibility = if (shown) View.VISIBLE else View.INVISIBLE
        }
    }

    /** Stops [view] where it is and forgets what was to follow. */
    private fun halt(view: View) {
        view.animate().cancel()
        view.animate().setListener(null).withEndAction(null).setStartDelay(0L)
    }

    private fun unscaled(view: View) {
        view.alpha = 1f
        view.scaleX = 1f
        view.scaleY = 1f
    }

    /** Leaving the window drops the finger and stops every movement; coming back starts at rest. */
    override fun onDetachedFromWindow() {
        dragging = false
        velocity?.recycle()
        velocity = null
        applyVisibility()
        super.onDetachedFromWindow()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!dragging && !settling) place(animated = false)
    }

    private fun inner(): DialPadPlacement.Area? = area?.let {
        DialPadPlacement.Area(it.left + margin, it.top + margin, it.right - margin, it.bottom - margin)
    }

    private fun rest(next: DialPadPlacement) {
        placement = next.also { it.save(context) }
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        place(animated = true)
        onPlaced()
    }

    private fun place(animated: Boolean) {
        val area = inner() ?: return
        listOf<View>(pad, opener).forEach { view ->
            if (view.width == 0) return@forEach
            val x = placement.x(area, view.width)
            val y = placement.y(area, view.height)
            if (animated && Motion.enabled && view === pad) {
                halt(view)
                settling = true
                view.animate().setListener(settled).translationX(x).translationY(y).scaleX(1f).scaleY(1f).setStartDelay(0L).setDuration(380L)
                    .setInterpolator(Motion.SPRING).withEndAction { place(animated = false) }.start()
            } else {
                // Let go with animations turned off: nothing else brings the pad back to its size.
                if (animated) unscaled(view)
                view.translationX = x
                view.translationY = y
            }
        }
    }

    private fun drag(event: MotionEvent): Boolean {
        val area = inner() ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // On its way out; there is nothing left to hold.
                if (placement.collapsed) return false
                halt(pad)
                unscaled(pad)
                downX = event.rawX
                downY = event.rawY
                startX = pad.translationX
                startY = pad.translationY
                velocity?.recycle()
                velocity = VelocityTracker.obtain()
                track(event)
            }
            MotionEvent.ACTION_MOVE -> {
                track(event)
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                if (!dragging && dx * dx + dy * dy > slop * slop) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    pad.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    if (Motion.enabled) pad.animate().scaleX(1.02f).scaleY(1.02f).setDuration(120L).start()
                }
                if (dragging) {
                    pad.translationX = (startX + dx).coerceIn(area.left.toFloat(), maxOf(area.left, area.right - pad.width).toFloat())
                    pad.translationY = (startY + dy).coerceIn(area.top.toFloat(), maxOf(area.top, area.bottom - pad.height).toFloat())
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val moved = dragging
                dragging = false
                velocity?.computeCurrentVelocity(1000)
                val speed = velocity?.xVelocity ?: 0f
                velocity?.recycle()
                velocity = null
                when {
                    moved -> rest(placement.dropped(area, pad.width, pad.height, pad.translationX, pad.translationY, speed, dp(900).toFloat()))
                    event.actionMasked == MotionEvent.ACTION_UP -> rest(placement.switched())
                    else -> place(animated = true)
                }
            }
        }
        return true
    }

    /** The grip moves with the finger, so speed is measured on the screen, not in the view. */
    private fun track(event: MotionEvent) {
        val copy = MotionEvent.obtain(event)
        copy.setLocation(event.rawX, event.rawY)
        velocity?.addMovement(copy)
        copy.recycle()
    }

    private fun dp(value: Int) = HostUi.dp(context, value)
}
