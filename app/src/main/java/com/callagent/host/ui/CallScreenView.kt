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
 * The call screen. On a folded phone who is calling stands above the buttons.
 *
 * With more room the buttons are one card. On an unfolded phone it is where
 * the dial pad was last left, at the left or the right edge: the hand that
 * dialed is already there. Its keys are always open, and hanging up stays in
 * one place from dialing to the end of the call. Held upright, the card is
 * under the caller; half folded on a table, it is on the flat half.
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
        /** How the sound travels: directly, or over which relay. */
        val route: String? = null,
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
    private var avatarDp = AVATAR_DP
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
    /** The SIM, where the bar does not name it, and the route. */
    private val lineTag = tag()
    private val routeTag = tag()
    private val tags = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        listOf(lineTag, routeTag).forEach { addView(it, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4), dp(2), dp(4), dp(2)) }) }
    }
    private val notes = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    /** A call that is over before it began leaves nothing for a card to hold. */
    private val callerClose = closeButton()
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
        addView(tags, LinearLayout.LayoutParams(-1, -2))
        addView(notes, LinearLayout.LayoutParams(-1, -2))
        addView(callerClose, LinearLayout.LayoutParams(dp(160), dp(56)).apply { topMargin = dp(20) })
    }

    private val digits = label(24f, MaterialR.attr.colorOnSurface).apply {
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.START
        minHeight = dp(36)
        setHintTextColor(HostUi.color(context, MaterialR.attr.colorOutline))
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
    private val keyGrid = GridLayout(context).apply {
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
    }
    private val keypad = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = GONE
        addView(digits, LinearLayout.LayoutParams(-1, -2))
        addView(keyGrid, LinearLayout.LayoutParams(-1, -2))
    }
    private val mute = RoundButton("静音", R.drawable.call_ui_mic, TOGGLE_DP) { onMute(state?.muted != true) }
    private val keypadToggle = RoundButton("键盘", R.drawable.call_ui_keypad, TOGGLE_DP) { onKeypad(state?.keypad != true) }
    private val speaker = RoundButton("听筒", R.drawable.call_ui_speaker, TOGGLE_DP) { onSpeaker(state?.speaker != true) }
    /** Between the toggles: the keypad's on a folded phone, the end of the call on the card. */
    private val cardHangUp = endButton()
    private val cardClose = closeButton()
    private val middle = FrameLayout(context).apply {
        addView(keypadToggle, FrameLayout.LayoutParams(-1, -2))
        addView(cardHangUp, FrameLayout.LayoutParams(-1, dp(TOGGLE_DP)).apply { setMargins(dp(4), dp(8), dp(4), 0) })
        addView(cardClose, FrameLayout.LayoutParams(-1, dp(TOGGLE_DP)).apply { setMargins(dp(4), dp(8), dp(4), 0) })
    }
    private val toggles = row(mute, middle, speaker).apply { gravity = Gravity.TOP }
    private val answer = row(
        // Decline on the left, answer on the right, like the system incoming-call screen.
        RoundButton("拒接", R.drawable.call_ui_end, ACTION_DP, DECLINE_RED) { onDecline() },
        RoundButton("接听", R.drawable.call_ui_phone, ACTION_DP, ANSWER_GREEN) { onAnswer() },
    )
    private val hangUp = endButton()
    private val close = closeButton()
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
    /** Lies under the buttons, and grows on its own when there are more of them. */
    private val card = View(context).apply {
        background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(HostUi.color(context, MaterialR.attr.colorSurfaceContainerHigh)) }
        visibility = GONE
    }
    private var cardMotion: ValueAnimator? = null
    private val callerScroll = scroller(caller, Gravity.CENTER)
    private val controlsScroll = scroller(controls, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)

    private var bars = Insets.NONE
    private val callerArea = android.graphics.Rect()
    private val controlsArea = android.graphics.Rect()
    private val cardAt = android.graphics.Rect()
    private var barLeft = 0
    private var barTop = 0
    private var placed = false
    /** False while the phone is at the ear with its screen off, too: nothing has to move then. */
    private var onScreen = false
    private var overflowing = false
    private var tight = false
    /** The buttons are on a card of their own. */
    private var paneled = false
    /** This call got as far as dialing or talking: the card keeps its keys until the next one. */
    private var engaged = false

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
        addView(card)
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
            paintAvatar(next)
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
            digits.contentDescription = if (next.digits.isEmpty()) null else "已发送的按键 ${next.digits}"
            fitDigits()
        }
        lineTag.text = next.line
        routeTag.text = next.route.orEmpty()
        engaged = when (next.buttons) {
            Buttons.TALK, Buttons.HANG_UP -> true
            Buttons.ANSWER -> false
            Buttons.CLOSE, Buttons.NONE -> engaged && before?.number == next.number
        }
        arrange(before != null)
        val counting = next.buttons == Buttons.TALK && next.activeSinceNanos != null
        // A second call reuses this screen; the first one's time must not stand beside it.
        if (counting) timer.visibility = VISIBLE else if (before == null || next.activeSinceNanos == null) { timer.visibility = GONE; timer.text = "" }
        removeCallbacks(tick)
        if (counting) tick.run()
        setPulsing(next.waiting)
    }

    private fun paintAvatar(of: State) {
        if (avatar.childCount > 1) avatar.removeViewAt(1)
        avatar.addView(HostUi.avatar(context, of.name, of.number, avatarDp), FrameLayout.LayoutParams(dp(avatarDp), dp(avatarDp), Gravity.CENTER))
    }

    private fun setAvatarSize(size: Int) {
        if (size == avatarDp) return
        avatarDp = size
        listOf(avatar, halo).forEach { it.layoutParams = it.layoutParams.apply { width = dp(size); height = dp(size) } }
        state?.let(::paintAvatar)
    }

    /** Neither talked nor dialing any more: there is only the caller to show. */
    private fun alone(): Boolean = paneled && !engaged && (state?.buttons == Buttons.CLOSE || state?.buttons == Buttons.NONE)

    /** Which buttons there are, for the state of the call and the room. */
    private fun arrange(animate: Boolean) {
        val now = state ?: return
        val talking = now.buttons == Buttons.TALK
        val onCard = paneled && engaged
        present(keypad, onCard || talking && now.keypad, animate, 32f)
        present(toggles, onCard || talking, animate, 24f)
        present(answer, now.buttons == Buttons.ANSWER, animate, 24f)
        present(hangUp, !onCard && (talking || now.buttons == Buttons.HANG_UP), animate, 24f)
        present(close, !paneled && now.buttons == Buttons.CLOSE, animate, 24f)
        present(callerClose, alone() && now.buttons == Buttons.CLOSE, animate, 24f)
        keypadToggle.visibility = if (onCard) GONE else VISIBLE
        cardHangUp.visibility = if (onCard && now.buttons != Buttons.CLOSE) VISIBLE else GONE
        cardClose.visibility = if (onCard && now.buttons == Buttons.CLOSE) VISIBLE else GONE
        // On the card everything has its place from the start and waits there.
        listOf(mute, speaker).forEach { it.enable(talking) }
        keys.forEach { it.isEnabled = talking }
        listOf(digits, keyGrid).forEach { it.alpha = if (talking) 1f else WAITING_ALPHA }
        cardHangUp.isEnabled = now.buttons != Buttons.NONE
        cardHangUp.alpha = if (cardHangUp.isEnabled) 1f else WAITING_ALPHA
        card.visibility = if (paneled && !alone()) VISIBLE else GONE
        controlsScroll.visibility = if (alone()) GONE else VISIBLE
        line.visibility = if (paneled) INVISIBLE else VISIBLE
        lineTag.visibility = if (paneled && now.line.isNotBlank()) VISIBLE else GONE
        routeTag.visibility = if (now.route.isNullOrBlank()) GONE else VISIBLE
    }

    /** The colors of the dial pad on the page it lies on. */
    private fun setPaneled(on: Boolean) {
        if (on == paneled) return
        paneled = on
        setBackgroundColor(HostUi.color(context, if (on) MaterialR.attr.colorSurface else MaterialR.attr.colorSurfaceContainer))
        val resting = HostUi.color(context, if (on) MaterialR.attr.colorSurfaceContainerLowest else MaterialR.attr.colorSurfaceContainerHighest)
        listOf(mute, keypadToggle, speaker).forEach { it.resting = resting }
        val key = ColorStateList.valueOf(HostUi.color(context, if (on) MaterialR.attr.colorSurfaceContainerLowest else MaterialR.attr.colorSurfaceContainerHigh))
        keys.forEach { it.backgroundTintList = key }
        listOf(lineTag, routeTag).forEach {
            it.background = if (on) tagShape() else null
            it.setPadding(dp(12), dp(if (on) 6 else 0), dp(12), dp(if (on) 6 else 0))
        }
        digits.hint = if (on) "按语音提示输入" else null
        space()
        arrange(false)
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
        val density = resources.displayMetrics.density
        val sideBySide = (right - left) / density >= WIDE_DP || (hinge?.separating == true && !horizontal) ||
            ((bottom - top) / density < SHORT_DP && (right - left) / density >= SHORT_DP)
        val tabletop = hinge != null && hinge.separating && horizontal && hinge.startPx > top && hinge.endPx < bottom
        val column = dp(COLUMN_DP)
        setPaneled(sideBySide || (right - left) / density >= CARD_ROOM_DP)
        val margin = if (!paneled) 0 else dp(if ((bottom - top) / density < SHORT_DP) 12 else 24)
        val cardWidth = if (paneled) dp(CARD_DP) else column
        when {
            tabletop -> {
                callerArea.set(left, top + dp(BAR_DP), right, hinge!!.startPx)
                controlsArea.set(centered(left, right, cardWidth), hinge.endPx + margin, 0, bottom - margin)
                controlsArea.right = right - (controlsArea.left - left)
            }
            sideBySide -> {
                val inHinge = hinge != null && !horizontal && hinge.startPx > left && hinge.endPx < right
                // A narrow window leaves the caller a little less than half.
                val most = ((right - left) * 0.54f).toInt().coerceIn(minOf(dp(MIN_CARD_DP), cardWidth), cardWidth)
                val leftEnd = if (inHinge) hinge!!.startPx - dp(8) else left + margin + most
                val rightStart = if (inHinge) hinge!!.endPx + dp(8) else right - margin - most
                // As near the edge as the dial pad, not in the middle of its half; under the back button only where it has to be.
                if (padSide == DialPadPlacement.Side.LEFT) {
                    controlsArea.set(left + margin, top + dp(BAR_DP), minOf(left + margin + cardWidth, leftEnd), bottom - margin)
                    callerArea.set(if (inHinge && hinge!!.separating) hinge.endPx else controlsArea.right, top, right, bottom)
                } else {
                    controlsArea.set(maxOf(right - margin - cardWidth, rightStart), top + margin, right - margin, bottom - margin)
                    callerArea.set(left, top, if (inHinge && hinge!!.separating) hinge.startPx else controlsArea.left, bottom)
                }
            }
            else -> {
                val start = centered(left, right, cardWidth)
                controlsArea.set(start, top + dp(BAR_DP), right - (start - left), bottom - margin)
                callerArea.set(left, top + dp(BAR_DP), right, bottom)
            }
        }
        if (alone()) callerArea.set(left, top, right, bottom)
        // Side by side while both fit whole; the names of relays can be long.
        val tagsWidth = listOf(lineTag, routeTag).filter { it.visibility == VISIBLE }.sumOf { it.paint.measureText(it.text.toString()).toInt() + dp(34) }
        tags.orientation = if (tagsWidth <= callerArea.width() - dp(40)) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val stacked = !sideBySide && !tabletop
        val room = controlsArea.height() - if (stacked && typing()) compactCaller(callerArea.width()) else 0
        val rest = if (paneled) CARD_REST_DP else CONTROLS_REST_DP
        setTight(typing() && (room < dp(rest + 4 * MIN_KEY_DP) || paneled && controlsArea.width() < dp(NARROW_CARD_DP)))
        fitKeys(room - dp(if (!tight) rest else if (paneled) TIGHT_CARD_REST_DP else TIGHT_CONTROLS_REST_DP))
        // Buttons that need more than that may take some of the caller's place, but the name stays.
        val nameLine = if (stacked) dp(NAME_REST_DP) + smallNameLine() else 0
        controlsScroll.measure(exactly(controlsArea.width()), atMost(controlsArea.height() - nameLine))
        // A large font takes more than was reckoned with.
        val over = controls.measuredHeight - room
        if (typing() && over > 0 && fitKeys(4 * keys[0].layoutParams.height - over)) {
            controlsScroll.measure(exactly(controlsArea.width()), atMost(controlsArea.height() - nameLine))
        }
        if (stacked) callerArea.bottom = controlsArea.bottom - controlsScroll.measuredHeight
        else if (paneled) {
            // Level with the caller beside it.
            val middle = if (tabletop) (controlsArea.top + controlsArea.bottom) / 2 else (top + bottom) / 2
            val height = controlsScroll.measuredHeight
            controlsArea.top = (middle - height / 2).coerceIn(controlsArea.top, maxOf(controlsArea.top, controlsArea.bottom - height))
            controlsArea.bottom = controlsArea.top + height
        }
        // The picture is shown where the name and the state still fit under it, above whatever the buttons take.
        val pictured = !(typing() && !paneled) && callerArea.height() >= dp(PICTURED_CALLER_DP)
        avatar.visibility = if (pictured) VISIBLE else GONE
        val large = paneled && callerArea.width() >= dp(480) && callerArea.height() >= dp(480)
        setAvatarSize(if (large) LARGE_AVATAR_DP else AVATAR_DP)
        name.textSize = if (!pictured) SMALL_NAME_SP else if (large) LARGE_NAME_SP else NAME_SP
        listOf(phase, timer).forEach { it.textSize = if (large) 18f else 16f }
        callerScroll.measure(exactly(callerArea.width()), exactly(callerArea.height()))
        barLeft = left
        barTop = top
        bar.measure(exactly(right - left), exactly(dp(BAR_DP)))
    }

    private fun typing(): Boolean = keypad.visibility == VISIBLE

    /** The height of everything about the caller but the picture. */
    private fun compactCaller(available: Int): Int {
        if (!paneled) name.textSize = SMALL_NAME_SP
        var height = caller.paddingTop + caller.paddingBottom
        for (index in 0 until caller.childCount) {
            val part = caller.getChildAt(index)
            if (part === avatar || part.visibility == GONE) continue
            part.measure(exactly(available - caller.paddingLeft - caller.paddingRight), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            height += part.measuredHeight + (part.layoutParams as LinearLayout.LayoutParams).topMargin
        }
        return height
    }

    private fun smallNameLine(): Int = android.text.TextPaint(name.paint).run {
        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, SMALL_NAME_SP, resources.displayMetrics)
        getFontMetricsInt(null)
    }

    /** On a window too low for the keypad and everything under it, all of it moves closer: hanging up must stay in reach. */
    private fun setTight(on: Boolean) {
        if (on == tight) return
        tight = on
        space()
    }

    /** The distances and sizes for the present form. */
    private fun space() {
        listOf(mute, keypadToggle, speaker).forEach { it.tight(tight) }
        hangUp.layoutParams = (hangUp.layoutParams as LinearLayout.LayoutParams).apply { height = dp(if (tight) 52 else HANG_UP_DP); topMargin = dp(if (tight) 2 else 12) }
        listOf(cardHangUp, cardClose).forEach { button ->
            button.layoutParams = (button.layoutParams as FrameLayout.LayoutParams).apply { height = dp(if (tight) 56 else TOGGLE_DP); topMargin = dp(if (tight) 2 else 8) }
        }
        val side = dp(if (paneled) 16 else 12)
        val bottom = if (paneled) 12 else 20
        controls.setPadding(side, if (paneled) dp(if (tight) 4 else 12) else 0, side, dp(if (tight) 6 else bottom))
        digits.minHeight = dp(if (tight) 32 else 36)
        middle.layoutParams = (middle.layoutParams as LinearLayout.LayoutParams).apply { weight = if (paneled) 1.2f else 1f }
        fitDigits()
    }

    /** The hint is a remark, not a number. */
    private fun fitDigits() {
        digits.textSize = if (digits.text.isEmpty()) 14f else if (tight) 20f else 24f
    }

    /** Keys as tall as is comfortable, less where the window is short; true if they changed. */
    private fun fitKeys(available: Int): Boolean {
        val size = (available / 4).coerceIn(dp(MIN_KEY_DP), dp(MAX_KEY_DP))
        if (keys[0].layoutParams.height == size) return false
        // The digit, its letters and the padding, as large as the system font makes them.
        val text = KEY_SP.firstOrNull { android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, it, resources.displayMetrics) * 1.5f + dp(8) <= size } ?: KEY_SP.last()
        keys.forEach { key ->
            key.minHeight = 0
            key.minimumHeight = 0
            key.textSize = text
            key.layoutParams = key.layoutParams.apply { height = size }
        }
        return true
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        bar.layout(barLeft, barTop, barLeft + bar.measuredWidth, barTop + bar.measuredHeight)
        val before = avatarTop()
        val beforeX = callerScroll.left + callerScroll.width / 2
        callerScroll.layout(callerArea.left, callerArea.top, callerArea.right, callerArea.bottom)
        clip(callerScroll, caller.measuredHeight > callerScroll.measuredHeight)
        controlsScroll.layout(controlsArea.left, controlsArea.bottom - controlsScroll.measuredHeight, controlsArea.right, controlsArea.bottom)
        layCard(placed && !changed)
        // Where they do not all fit, the last one shows first: that is hanging up.
        val overflows = controls.measuredHeight > controlsScroll.measuredHeight
        if (overflows && !overflowing) controlsScroll.scrollTo(0, controls.measuredHeight)
        clip(controlsScroll, overflows)
        overflowing = overflows
        // Make room gently when the buttons below grow or shrink.
        val moved = before - avatarTop()
        val movedX = beforeX - (callerScroll.left + callerScroll.width / 2)
        if (placed && !changed && (moved != 0 || movedX != 0) && Motion.enabled) {
            caller.animate().cancel()
            caller.translationY += moved
            caller.translationX += movedX
            caller.animate().translationY(0f).translationX(0f).setDuration(320L).setInterpolator(Motion.ARRIVE).start()
        }
        placed = true
    }

    /** The beat behind the picture may leave its box, but what has to be scrolled must not cover the rest. */
    private fun clip(scroll: View, on: Boolean) {
        scroll.clipBounds = if (on) android.graphics.Rect(0, 0, scroll.width, scroll.height) else null
    }

    /** From two buttons to a whole keypad when a call is answered: seen to grow, not swapped. */
    private fun layCard(animate: Boolean) {
        val to = android.graphics.Rect(controlsScroll.left, controlsScroll.top, controlsScroll.right, controlsScroll.bottom)
        if (to == cardAt && cardMotion != null) return
        val from = android.graphics.Rect(card.left, card.top, card.right, card.bottom)
        cardAt.set(to)
        cardMotion?.cancel()
        cardMotion = null
        if (from == to || from.isEmpty || !animate || card.visibility != VISIBLE || !Motion.enabled) {
            card.layout(to.left, to.top, to.right, to.bottom)
            return
        }
        cardMotion = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            interpolator = Motion.ARRIVE
            addUpdateListener {
                val done = it.animatedFraction
                fun between(a: Int, b: Int) = a + ((b - a) * done).toInt()
                card.layout(between(from.left, to.left), between(from.top, to.top), between(from.right, to.right), between(from.bottom, to.bottom))
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) { if (cardMotion === animation) cardMotion = null }
            })
            start()
        }
        card.layout(from.left, from.top, from.right, from.bottom)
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

    private fun endButton() = MaterialButton(context).apply {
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

    private fun closeButton() = MaterialButton(context, null, MaterialR.attr.materialButtonTonalStyle).apply {
        text = "关闭"
        contentDescription = "关闭"
        cornerRadius = dp(36)
        insetTop = 0
        insetBottom = 0
        setOnClickListener { onClose() }
    }

    private fun tag() = label(14f, MaterialR.attr.colorOnSurfaceVariant).apply {
        setPadding(dp(12), 0, dp(12), 0)
        visibility = GONE
    }

    private fun tagShape() = GradientDrawable().apply {
        cornerRadius = dp(16).toFloat()
        setColor(HostUi.color(context, MaterialR.attr.colorSurfaceContainerHigh))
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
        /** The fill while it is off, to stand out from what it lies on. */
        var resting = HostUi.color(context, MaterialR.attr.colorSurfaceContainerHighest)
            set(value) { if (field != value) { field = value; paint() } }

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
            paint()
        }

        fun enable(on: Boolean) {
            button.isEnabled = on
            button.alpha = if (on) 1f else WAITING_ALPHA
            caption.alpha = button.alpha
        }

        private fun paint() {
            val background = fill ?: if (selected) HostUi.color(context, androidx.appcompat.R.attr.colorPrimary) else resting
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
        private const val LARGE_AVATAR_DP = 144
        private const val TOGGLE_DP = 72
        private const val ACTION_DP = 80
        private const val HANG_UP_DP = 72
        private const val BAR_DP = 56
        private const val COLUMN_DP = 360
        private const val CARD_DP = 344
        /** Three keys, or two toggles and hanging up between them. */
        private const val MIN_CARD_DP = 264
        /** Below this the round buttons are the smaller ones. */
        private const val NARROW_CARD_DP = 300
        /** From this width on the buttons are on a card. */
        private const val CARD_ROOM_DP = 600
        private const val MIN_KEY_DP = 40
        private const val MAX_KEY_DP = 64
        /** Everything in the button column but the keys, with the keypad open. */
        private const val CONTROLS_REST_DP = 280
        private const val TIGHT_CONTROLS_REST_DP = 188
        /** The same on the card, where hanging up is between the toggles. */
        private const val CARD_REST_DP = 212
        private const val TIGHT_CARD_REST_DP = 136
        private const val WAITING_ALPHA = 0.38f
        /** Picture, name, number and state. */
        private const val PICTURED_CALLER_DP = 260
        private val KEY_SP = listOf(30f, 24f, 20f, 16f)
        private const val NAME_SP = 34f
        private const val LARGE_NAME_SP = 42f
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
