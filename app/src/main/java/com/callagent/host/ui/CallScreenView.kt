package com.callagent.host.ui

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.callagent.host.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.R as MaterialR

/**
 * The call screen. Who is calling stands above the buttons on a folded phone
 * and beside them on an unfolded one, where the buttons keep to the edge the
 * dial pad was last left at: the same hand holds the phone. Half folded on a
 * table, the caller is on the upright half and the buttons on the flat one.
 *
 * It is built once and [show] changes only what differs, so a tap is never
 * lost to an update and what changes can move.
 */
class CallScreenView(context: Context) : ViewGroup(context) {
    enum class Buttons { ANSWER, HANG_UP, TALK, CLOSE, NONE }

    data class State(
        val line: String,
        val name: String?,
        val number: String,
        val phase: String,
        val buttons: Buttons,
        val waiting: Boolean = false,
        val activeSinceNanos: Long? = null,
        val notes: List<String> = emptyList(),
        val muted: Boolean = false,
        val speaker: Boolean = false,
        val keypad: Boolean = false,
        val digits: String = "",
    )

    var onBack: () -> Unit = {}
    var onClose: () -> Unit = {}
    var onAnswer: () -> Unit = {}
    var onDecline: () -> Unit = {}
    var onHangUp: () -> Unit = {}
    var onMute: (Boolean) -> Unit = {}
    var onSpeaker: (Boolean) -> Unit = {}
    var onKeypad: (Boolean) -> Unit = {}
    var onDigit: (String) -> Unit = {}

    var fold: FoldGeometry? = null
        set(value) { if (field != value) { field = value; requestLayout() } }

    private var state: State? = null
    private val padSide = DialPadPlacement.load(context).side

    private val line = label(14f, MaterialR.attr.colorOnSurfaceVariant)
    private val bar = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(backButton(), LinearLayout.LayoutParams(dp(48), dp(48)))
        addView(line, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(View(context), LinearLayout.LayoutParams(dp(48), dp(48)))
    }

    private val halo = View(context).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(HostUi.color(context, androidx.appcompat.R.attr.colorPrimary)) }
        alpha = 0f
    }
    private val avatar = FrameLayout(context).apply {
        clipChildren = false
        clipToPadding = false
        addView(halo, FrameLayout.LayoutParams(dp(AVATAR_DP), dp(AVATAR_DP), Gravity.CENTER))
    }
    private var pulse: ValueAnimator? = null
    private val name = label(NAME_SP, MaterialR.attr.colorOnSurface).apply {
        maxLines = 2
        ellipsize = android.text.TextUtils.TruncateAt.END
        ViewCompat.setAccessibilityHeading(this, true)
    }
    private val number = label(16f, MaterialR.attr.colorOnSurfaceVariant)
    private val phase = label(16f, androidx.appcompat.R.attr.colorPrimary).apply {
        ViewCompat.setAccessibilityLiveRegion(this, ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE)
    }
    /** Runs while the call does and keeps its last value once it has ended. */
    private val timer = label(16f, MaterialR.attr.colorOnSurfaceVariant).apply {
        fontFeatureSettings = "tnum"
        visibility = GONE
    }
    private val notes = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val caller = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        clipChildren = false
        clipToPadding = false
        setPadding(dp(20), dp(8), dp(20), dp(8))
        addView(avatar, LinearLayout.LayoutParams(dp(AVATAR_DP), dp(AVATAR_DP)).apply { bottomMargin = dp(20) })
        addView(name, LinearLayout.LayoutParams(-1, -2))
        addView(number, LinearLayout.LayoutParams(-1, -2))
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
            addView(phase)
            addView(timer, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        }, LinearLayout.LayoutParams(-1, -2))
        addView(notes, LinearLayout.LayoutParams(-1, -2))
    }

    private val digits = label(24f, MaterialR.attr.colorOnSurface).apply {
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.START
        minHeight = dp(36)
    }
    private val keys = "123456789*0#".map { digit ->
        DialPadKeyView(context, digit.toString()).apply {
            contentDescription = "发送按键 $digit"
            Motion.press(this)
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onDigit(digit.toString())
            }
        }
    }
    private val keypad = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = GONE
        addView(digits, LinearLayout.LayoutParams(-1, -2))
        addView(GridLayout(context).apply {
            columnCount = 3
            useDefaultMargins = false
            keys.forEach { key ->
                addView(key, GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(MAX_KEY_DP)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(6), dp(4), dp(6), dp(4))
                })
            }
        }, LinearLayout.LayoutParams(-1, -2))
    }
    private val mute = RoundButton("静音", R.drawable.call_ui_mic, TOGGLE_DP) { onMute(state?.muted != true) }
    private val keypadToggle = RoundButton("键盘", R.drawable.call_ui_keypad, TOGGLE_DP) { onKeypad(state?.keypad != true) }
    private val speaker = RoundButton("听筒", R.drawable.call_ui_speaker, TOGGLE_DP) { onSpeaker(state?.speaker != true) }
    private val toggles = row(mute, keypadToggle, speaker)
    private val answer = row(
        // Decline on the left, answer on the right, like the system incoming-call screen.
        RoundButton("拒接", R.drawable.call_ui_end, ACTION_DP, DECLINE_RED) { onDecline() },
        RoundButton("接听", R.drawable.call_ui_phone, ACTION_DP, ANSWER_GREEN) { onAnswer() },
    )
    private val hangUp = MaterialButton(context).apply {
        setIconResource(R.drawable.call_ui_end)
        iconSize = dp(32)
        iconPadding = 0
        iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
        iconTint = ColorStateList.valueOf(Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(DECLINE_RED)
        cornerRadius = dp(36)
        insetTop = 0
        insetBottom = 0
        contentDescription = "挂断"
        Motion.press(this)
        setOnClickListener { onHangUp() }
    }
    private val close = MaterialButton(context, null, MaterialR.attr.materialButtonTonalStyle).apply {
        text = "关闭"
        contentDescription = "关闭"
        cornerRadius = dp(28)
        setOnClickListener { onClose() }
    }
    private val controls = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
        setPadding(dp(12), 0, dp(12), dp(20))
        addView(keypad, LinearLayout.LayoutParams(-1, -2))
        addView(toggles, LinearLayout.LayoutParams(-1, -2))
        addView(answer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        addView(hangUp, LinearLayout.LayoutParams(dp(112), dp(HANG_UP_DP)).apply { topMargin = dp(12) })
        addView(close, LinearLayout.LayoutParams(dp(160), dp(56)).apply { topMargin = dp(12) })
    }
    private val callerScroll = scroller(caller, Gravity.CENTER)
    private val controlsScroll = scroller(controls, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)

    private var bars = Insets.NONE
    private val callerArea = android.graphics.Rect()
    private val controlsArea = android.graphics.Rect()
    private var barLeft = 0
    private var barTop = 0
    private var placed = false
    /** False while the phone is at the ear with its screen off, too: nothing has to move then. */
    private var onScreen = false
    private var overflowing = false
    private var tight = false

    private val tick = object : Runnable {
        override fun run() {
            val since = state?.activeSinceNanos ?: return
            if (state?.buttons != Buttons.TALK) return
            val elapsed = (System.nanoTime() - since) / 1_000_000L
            timer.text = elapsed(elapsed)
            if (!onScreen) return
            // On the second, not one second after whenever this ran.
            postDelayed(this, 1000L - Math.floorMod(elapsed, 1000L))
        }
    }

    init {
        setBackgroundColor(HostUi.color(context, MaterialR.attr.colorSurfaceContainer))
        clipChildren = false
        addView(callerScroll)
        addView(controlsScroll)
        addView(bar)
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val next = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            if (next != bars) { bars = next; requestLayout() }
            insets
        }
    }

    fun show(next: State) {
        val before = state
        if (next == before) return
        state = next
        line.text = next.line
        if (before == null || before.name != next.name || before.number != next.number) {
            if (avatar.childCount > 1) avatar.removeViewAt(1)
            avatar.addView(HostUi.avatar(context, next.name, next.number, AVATAR_DP), FrameLayout.LayoutParams(dp(AVATAR_DP), dp(AVATAR_DP), Gravity.CENTER))
            name.text = next.name ?: next.number
            number.text = next.number
            number.visibility = if (next.name == null) GONE else VISIBLE
        }
        if (before?.phase != next.phase) {
            phase.text = next.phase
            if (before != null) Motion.pop(phase)
        }
        if (before?.notes != next.notes) {
            notes.removeAllViews()
            next.notes.forEach { note -> notes.addView(label(15f, MaterialR.attr.colorOnSurface).apply { text = note; setPadding(0, dp(2), 0, dp(2)) }) }
        }
        mute.show(if (next.muted) "取消静音" else "静音", next.muted)
        keypadToggle.show("键盘", next.keypad)
        speaker.show(if (next.speaker) "扬声器" else "听筒", next.speaker)
        if (before?.digits != next.digits) {
            digits.text = next.digits
            digits.contentDescription = "已发送的按键 ${next.digits}"
        }
        val animate = before != null
        val typing = next.keypad && next.buttons == Buttons.TALK
        present(keypad, typing, animate, 32f)
        present(toggles, next.buttons == Buttons.TALK, animate, 24f)
        present(answer, next.buttons == Buttons.ANSWER, animate, 24f)
        present(hangUp, next.buttons == Buttons.TALK || next.buttons == Buttons.HANG_UP, animate, 24f)
        present(close, next.buttons == Buttons.CLOSE, animate, 24f)
        val counting = next.buttons == Buttons.TALK && next.activeSinceNanos != null
        // A second call reuses this screen; the first one's time must not stand beside it.
        if (counting) timer.visibility = VISIBLE else if (before == null || next.activeSinceNanos == null) { timer.visibility = GONE; timer.text = "" }
        removeCallbacks(tick)
        if (counting) tick.run()
        setPulsing(next.waiting)
    }

    /** Gone at once and in with a small rise: nothing overlaps while the column rearranges. */
    private fun present(view: View, shown: Boolean, animate: Boolean, rise: Float) {
        val visibility = if (shown) VISIBLE else GONE
        if (view.visibility == visibility) return
        view.visibility = visibility
        if (shown && animate) Motion.rise(view, rise)
    }

    /** A soft beat behind the picture while a phone rings. */
    private fun setPulsing(on: Boolean) {
        if (on == (pulse != null)) return
        pulse?.cancel()
        pulse = null
        halo.alpha = 0f
        if (!on || !Motion.enabled || !onScreen) return
        pulse = ObjectAnimator.ofPropertyValuesHolder(halo,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.45f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.45f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.28f, 0f)).apply {
            duration = 1600L
            interpolator = Motion.ARRIVE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        setOnScreen(visibility == VISIBLE)
    }

    override fun onDetachedFromWindow() {
        setOnScreen(false)
        super.onDetachedFromWindow()
    }

    private fun setOnScreen(on: Boolean) {
        if (on == onScreen) return
        onScreen = on
        setPulsing(on && state?.waiting == true)
        removeCallbacks(tick)
        if (on) tick.run()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        val left = bars.left
        val top = bars.top
        val right = width - bars.right
        val bottom = height - bars.bottom
        val hinge = fold
        val horizontal = hinge?.axis == FoldGeometry.Axis.HORIZONTAL
        val typing = keypad.visibility == VISIBLE
        val density = resources.displayMetrics.density
        val sideBySide = (right - left) / density >= WIDE_DP || (hinge?.separating == true && !horizontal) ||
            ((bottom - top) / density < SHORT_DP && (right - left) / density >= SHORT_DP)
        val tabletop = hinge != null && hinge.separating && horizontal && hinge.startPx > top && hinge.endPx < bottom
        val column = dp(COLUMN_DP)
        when {
            tabletop -> {
                callerArea.set(left, top + dp(BAR_DP), right, hinge!!.startPx)
                controlsArea.set(centered(left, right, column), hinge.endPx, 0, bottom)
                controlsArea.right = right - (controlsArea.left - left)
            }
            sideBySide -> {
                val inHinge = hinge != null && !horizontal && hinge.startPx > left && hinge.endPx < right
                val leftEnd = if (inHinge) hinge!!.startPx else (left + right) / 2
                val rightStart = if (inHinge) hinge!!.endPx else (left + right) / 2
                // As near the edge as the dial pad, not in the middle of its half.
                if (padSide == DialPadPlacement.Side.LEFT) {
                    controlsArea.set(left, top + dp(BAR_DP), minOf(left + column + dp(12), leftEnd), bottom)
                    callerArea.set(if (inHinge && hinge!!.separating) rightStart else controlsArea.right, top + dp(BAR_DP), right, bottom)
                } else {
                    controlsArea.set(maxOf(right - column - dp(12), rightStart), top + dp(BAR_DP), right, bottom)
                    callerArea.set(left, top + dp(BAR_DP), if (inHinge && hinge!!.separating) leftEnd else controlsArea.left, bottom)
                }
            }
            else -> {
                val start = centered(left, right, column)
                controlsArea.set(start, top + dp(BAR_DP), right - (start - left), bottom)
                callerArea.set(left, top + dp(BAR_DP), right, bottom)
            }
        }
        val stacked = !sideBySide && !tabletop
        val room = controlsArea.height() - if (stacked) dp(CALLER_COMPACT_DP) else 0
        setTight(typing && room < dp(CONTROLS_REST_DP + 4 * MIN_KEY_DP))
        fitKeys(room)
        // Buttons that need more than that may take some of the caller's place, but the name stays.
        val nameLine = if (stacked) dp(NAME_REST_DP) + smallNameLine() else 0
        controlsScroll.measure(exactly(controlsArea.width()), atMost(controlsArea.height() - nameLine))
        if (stacked) callerArea.bottom = controlsArea.bottom - controlsScroll.measuredHeight
        // The picture is shown where the name and the state still fit under it, above whatever the buttons take.
        val pictured = !(typing && stacked) && callerArea.height() >= dp(PICTURED_CALLER_DP)
        avatar.visibility = if (pictured) VISIBLE else GONE
        name.textSize = if (pictured) NAME_SP else SMALL_NAME_SP
        callerScroll.measure(exactly(callerArea.width()), exactly(callerArea.height()))
        barLeft = left
        barTop = top
        bar.measure(exactly(right - left), exactly(dp(BAR_DP)))
    }

    private fun smallNameLine(): Int = android.text.TextPaint(name.paint).run {
        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, SMALL_NAME_SP, resources.displayMetrics)
        getFontMetricsInt(null)
    }

    /** On a window too low for the keypad and everything under it, all of it moves closer: hanging up must stay in reach. */
    private fun setTight(on: Boolean) {
        if (on == tight) return
        tight = on
        listOf(mute, keypadToggle, speaker).forEach { it.tight(on) }
        hangUp.layoutParams = (hangUp.layoutParams as LinearLayout.LayoutParams).apply { height = dp(if (on) 52 else HANG_UP_DP); topMargin = dp(if (on) 2 else 12) }
        controls.setPadding(dp(12), 0, dp(12), dp(if (on) 6 else 20))
        digits.minHeight = dp(if (on) 32 else 36)
        digits.textSize = if (on) 20f else 24f
    }

    /** Keys as tall as is comfortable, less where the window is short. */
    private fun fitKeys(available: Int) {
        val size = ((available - dp(CONTROLS_REST_DP)) / 4).coerceIn(dp(MIN_KEY_DP), dp(MAX_KEY_DP))
        if (keys[0].layoutParams.height == size) return
        keys.forEach { key ->
            key.minHeight = 0
            key.minimumHeight = 0
            key.textSize = if (size < dp(46)) 20f else if (size < dp(54)) 24f else 30f
            key.layoutParams = key.layoutParams.apply { height = size }
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        bar.layout(barLeft, barTop, barLeft + bar.measuredWidth, barTop + bar.measuredHeight)
        val before = avatarTop()
        callerScroll.layout(callerArea.left, callerArea.top, callerArea.right, callerArea.bottom)
        controlsScroll.layout(controlsArea.left, controlsArea.bottom - controlsScroll.measuredHeight, controlsArea.right, controlsArea.bottom)
        // Where they do not all fit, the last one shows first: that is hanging up.
        val overflows = controls.measuredHeight > controlsScroll.measuredHeight
        if (overflows && !overflowing) controlsScroll.scrollTo(0, controls.measuredHeight)
        overflowing = overflows
        // Make room gently when the buttons below grow or shrink.
        val moved = before - avatarTop()
        if (placed && !changed && moved != 0 && Motion.enabled) {
            caller.animate().cancel()
            caller.translationY += moved
            caller.animate().translationY(0f).setDuration(320L).setInterpolator(Motion.ARRIVE).start()
        }
        placed = true
    }

    /** Where the name stands on the screen, for noticing that it moved. */
    private fun avatarTop(): Int = callerScroll.top + caller.top + name.top

    private fun centered(left: Int, right: Int, width: Int): Int = left + maxOf(0, (right - left - width) / 2)

    private fun scroller(content: View, gravity: Int) = NestedScrollView(context).apply {
        isFillViewport = true
        clipChildren = false
        clipToPadding = false
        overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS
        addView(FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            addView(content, FrameLayout.LayoutParams(-1, -2, gravity))
        }, FrameLayout.LayoutParams(-1, -2))
    }

    private fun row(vararg buttons: View) = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        buttons.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
    }

    /** A round button with its name underneath: a toggle, or an action in a color of its own. */
    private inner class RoundButton(text: String, drawable: Int, sizeDp: Int, private val fill: Int? = null, click: () -> Unit) : LinearLayout(context) {
        private val button = MaterialButton(context).apply {
            setIconResource(drawable)
            iconSize = dp(if (sizeDp >= ACTION_DP) 32 else 28)
            iconPadding = 0
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            cornerRadius = dp(sizeDp / 2)
            insetTop = 0
            insetBottom = 0
            minWidth = 0
            minimumWidth = 0
            Motion.press(this)
            setOnClickListener { click(); isChecked = selected }
        }
        private val caption = label(13f, MaterialR.attr.colorOnSurface).apply {
            setPadding(0, dp(8), 0, 0)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private var selected = false
        private var shown = false

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
            addView(button, LayoutParams(dp(sizeDp), dp(sizeDp)))
            addView(caption, LayoutParams(-1, -2))
            button.isCheckable = fill == null
            show(text, false)
        }

        fun tight(on: Boolean) {
            caption.visibility = if (on) GONE else VISIBLE
            val size = dp(if (on) 56 else TOGGLE_DP)
            button.layoutParams = button.layoutParams.apply { width = size; height = size }
            button.cornerRadius = size / 2
            setPadding(0, dp(if (on) 2 else 8), 0, dp(if (on) 2 else 8))
        }

        fun show(text: String, selected: Boolean) {
            if (caption.text.toString() != text) { caption.text = text; button.contentDescription = text }
            if (shown && this.selected == selected) return
            shown = true
            this.selected = selected
            button.isChecked = selected
            val background = fill ?: HostUi.color(context, if (selected) androidx.appcompat.R.attr.colorPrimary else MaterialR.attr.colorSurfaceContainerHighest)
            val icon = if (fill != null) Color.WHITE else HostUi.color(context, if (selected) MaterialR.attr.colorOnPrimary else MaterialR.attr.colorOnSurface)
            button.backgroundTintList = ColorStateList.valueOf(background)
            button.iconTint = ColorStateList.valueOf(icon)
        }
    }

    private fun backButton() = MaterialButton(context, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
        setIconResource(R.drawable.call_ui_back)
        iconTint = ColorStateList.valueOf(HostUi.color(context, MaterialR.attr.colorOnSurface))
        iconSize = dp(24)
        iconPadding = 0
        iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
        contentDescription = "返回"
        cornerRadius = dp(24)
        insetTop = 0
        insetBottom = 0
        minWidth = 0
        minimumWidth = 0
        setOnClickListener { onBack() }
    }

    private fun label(size: Float, colorAttr: Int) = TextView(context).apply {
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(HostUi.color(context, colorAttr))
    }

    private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size.coerceAtLeast(0), MeasureSpec.EXACTLY)
    private fun atMost(size: Int) = MeasureSpec.makeMeasureSpec(size.coerceAtLeast(0), MeasureSpec.AT_MOST)
    private fun dp(value: Int) = HostUi.dp(context, value)

    companion object {
        private const val AVATAR_DP = 112
        private const val TOGGLE_DP = 72
        private const val ACTION_DP = 80
        private const val HANG_UP_DP = 72
        private const val BAR_DP = 56
        private const val COLUMN_DP = 360
        private const val MIN_KEY_DP = 40
        private const val MAX_KEY_DP = 64
        /** Everything in the button column but the keys, with the keypad open. */
        private const val CONTROLS_REST_DP = 280
        /** Name and state above an open keypad. */
        private const val CALLER_COMPACT_DP = 104
        /** Picture, name, number and state. */
        private const val PICTURED_CALLER_DP = 260
        private const val NAME_SP = 34f
        private const val SMALL_NAME_SP = 26f
        /** The space around the name, where only it can stay above the buttons. */
        private const val NAME_REST_DP = 16
        private const val WIDE_DP = 720
        private const val SHORT_DP = 480
        private const val ANSWER_GREEN = 0xFF188038.toInt()
        private const val DECLINE_RED = 0xFFD93025.toInt()

        /** 04:09, or 1:04:09 from an hour on. */
        fun elapsed(millis: Long): String {
            val seconds = millis.coerceAtLeast(0L) / 1000L
            val tail = "%02d:%02d".format(java.util.Locale.ROOT, seconds / 60 % 60, seconds % 60)
            return if (seconds < 3600) tail else "${seconds / 3600}:$tail"
        }
    }
}
