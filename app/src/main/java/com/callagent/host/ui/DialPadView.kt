package com.callagent.host.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.callagent.host.R
import com.callagent.host.data.SimLine
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textview.MaterialTextView
import com.google.android.material.R as MaterialR

/**
 * The number, the twelve keys, the SIM choice and the call button.
 *
 * Docked, it fills the width of a phone at the bottom. [floating], it is a
 * small card one thumb covers, with a grip to move it by; [FloatingPadLayer]
 * places it. It lives as long as its activity: pages are rebuilt on every
 * sync, and a rebuilt pad would swallow the key being pressed.
 */
@SuppressLint("ViewConstructor")
class DialPadView(context: Context, val floating: Boolean) : LinearLayout(context) {
    var onNumber: (String) -> Unit = {}
    var onSim: (String) -> Unit = {}
    var onCall: () -> Unit = {}

    /** Drag to move, tap to change sides; only on a floating pad. */
    val grip: View?
    val switchSide: View?
    val collapse: View?

    val destination = TextInputEditText(context)
    val callButton: MaterialButton
    val readiness: TextView
    private val matchedName: TextView
    private val keypad = GridLayout(context)
    private val simSelector = ChipGroup(context)
    private var shownSims: List<SimLine>? = null
    private var keyHeight = 0
    private var binding = false
    private val backspace: MaterialButton
    private var backspaceShown = false

    /** The number on the pad; setting it does not report back. */
    var number: String
        get() = destination.text?.toString().orEmpty()
        set(value) {
            if (value == number) return
            binding = true
            destination.setText(value)
            destination.setSelection(destination.length())
            binding = false
        }

    init {
        id = R.id.dialer_panel
        orientation = VERTICAL
        // Taps between the keys must not reach the page underneath.
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        val side = dp(if (floating) 12 else 16)
        setPadding(side, dp(if (floating) 4 else 8), side, dp(12))
        background = GradientDrawable().apply {
            val r = dp(28).toFloat()
            cornerRadii = if (floating) FloatArray(8) { r } else floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setColor(color(if (floating) MaterialR.attr.colorSurfaceContainerHigh else MaterialR.attr.colorSurfaceContainer))
        }
        if (floating) {
            elevation = dp(6).toFloat()
            val bar = FrameLayout(context)
            val handle = View(context).apply {
                id = R.id.dialer_grip
                contentDescription = "移动拨号盘"
                background = GripDrawable(color(MaterialR.attr.colorOutline), resources.displayMetrics.density)
            }
            bar.addView(handle, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            val swap = iconButton(R.drawable.ic_ui_swap_side, "把拨号盘移到另一侧", 20).apply { id = R.id.dialer_switch_side }
            val hide = iconButton(R.drawable.ic_ui_collapse, "收起拨号盘", 22).apply { id = R.id.dialer_collapse }
            bar.addView(swap, FrameLayout.LayoutParams(dp(44), dp(40), Gravity.START or Gravity.CENTER_VERTICAL))
            bar.addView(hide, FrameLayout.LayoutParams(dp(44), dp(40), Gravity.END or Gravity.CENTER_VERTICAL))
            addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)))
            grip = handle
            switchSide = swap
            collapse = hide
        } else {
            grip = null
            switchSide = null
            collapse = null
        }

        destination.apply {
            id = R.id.dialer_destination
            hint = "输入号码"
            inputType = InputType.TYPE_CLASS_PHONE
            gravity = Gravity.CENTER
            background = null
            // The keys below are its keyboard; names are searched in the field above the contacts.
            showSoftInputOnFocus = false
            setSingleLine(true)
            setTextColor(color(MaterialR.attr.colorOnSurface))
            setHintTextColor(color(MaterialR.attr.colorOutline))
            setPadding(dp(44), 0, dp(44), 0)
            textSize = if (floating) 26f else 32f
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val empty = s.isNullOrEmpty()
                    if (backspaceShown == empty) showBackspace(!empty)
                    fitNumber()
                    if (!binding) onNumber(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        matchedName = MaterialTextView(context).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextAppearance(MaterialR.style.TextAppearance_Material3_LabelLarge)
            setTextColor(color(androidx.appcompat.R.attr.colorPrimary))
            visibility = GONE
        }
        val numberRow = FrameLayout(context)
        numberRow.addView(destination, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        numberRow.addView(matchedName, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        backspace = iconButton(R.drawable.host_action_backspace, "删除号码", 24).apply {
            id = R.id.dialer_backspace
            setOnClickListener { deleteBeforeCursor() }
            setOnLongClickListener { destination.text?.clear(); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); true }
            visibility = INVISIBLE
        }
        numberRow.addView(backspace, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER_VERTICAL or Gravity.END))
        addView(numberRow, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(if (floating) 48 else 56)))

        keypad.apply {
            id = R.id.dialer_keypad
            columnCount = 3
            rowCount = 4
            useDefaultMargins = false
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        KEYS.forEach { (key, keyId) -> keypad.addView(keyView(key, keyId)) }
        addView(keypad, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        simSelector.apply {
            id = R.id.dialer_sim_selector
            isSaveEnabled = false
            isSaveFromParentEnabled = false
            isSingleSelection = true
            // A tap on the chosen SIM keeps it chosen instead of leaving none.
            isSelectionRequired = true
            isSingleLine = true
            chipSpacingHorizontal = dp(6)
        }
        callButton = MaterialButton(context).apply {
            id = R.id.dialer_call_button
            contentDescription = "拨出"
            setIconResource(R.drawable.call_ui_phone)
            iconSize = dp(24)
            backgroundTintList = ColorStateList.valueOf(CALL_GREEN)
            iconTint = ColorStateList.valueOf(Color.WHITE)
            setTextColor(Color.WHITE)
            isAllCaps = false
            cornerRadius = dp(28)
            insetTop = 0
            insetBottom = 0
            if (floating) {
                iconPadding = 0
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                minWidth = 0
                minimumWidth = 0
            } else {
                text = "拨打"
                textSize = 16f
                iconPadding = dp(8)
            }
            setOnClickListener { onCall() }
            Motion.press(this, 0.95f)
        }
        val bottom = if (floating) {
            LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                // Two SIMs with long names, or a large font, need more than the pad's width.
                addView(HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    isHorizontalFadingEdgeEnabled = true
                    setFadingEdgeLength(dp(16))
                    addView(simSelector)
                }, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(callButton, LayoutParams(dp(84), dp(48)).apply { marginStart = dp(8) })
            }
        } else {
            DialerBottomRow(context, simSelector, callButton, callWidth = dp(136), callHeight = dp(52), gap = dp(6))
        }
        bottom.setPadding(0, dp(if (floating) 4 else 8), 0, 0)
        addView(bottom, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        readiness = MaterialTextView(context).apply {
            id = R.id.dialer_readiness
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
            setTextAppearance(if (floating) MaterialR.style.TextAppearance_Material3_BodySmall else MaterialR.style.TextAppearance_Material3_BodyMedium)
            setTextColor(color(MaterialR.attr.colorOnSurfaceVariant))
            setPadding(0, dp(6), 0, 0)
            visibility = GONE
        }
        addView(readiness, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        fit(Int.MAX_VALUE)
    }

    /** Sizes the keys to [available] pixels of height, between a comfortable and a still tappable one. */
    fun fit(available: Int) {
        val rest = dp(if (floating) FLOATING_REST_DP else DOCKED_REST_DP)
        val most = if (floating) 50 else 60
        val height = ((available.toLong() - rest) / 4).coerceIn(dp(MIN_KEY_DP).toLong(), dp(most).toLong()).toInt()
        if (height == keyHeight) return
        keyHeight = height
        val small = height < dp(52)
        for (index in 0 until keypad.childCount) {
            val key = keypad.getChildAt(index) as DialPadKeyView
            key.minHeight = height
            key.minimumHeight = height
            key.textSize = if (small) 22f else 28f
            key.layoutParams = (key.layoutParams as GridLayout.LayoutParams).apply { this.height = keyHeight }
        }
    }

    /** The SIMs to call with; the same ones again only move the choice. */
    fun setSims(lines: List<SimLine>, selected: String?) {
        if (lines != shownSims) {
            shownSims = lines
            simSelector.removeAllViews()
            lines.forEach { line -> simSelector.addView(simChip(line)) }
        }
        for (index in 0 until simSelector.childCount) {
            val chip = simSelector.getChildAt(index) as Chip
            if (chip.tag == selected && !chip.isChecked) chip.isChecked = true
        }
    }

    fun setReadiness(ready: Boolean, message: String?) {
        callButton.isEnabled = ready
        // The fixed green hides Material's disabled state, so dim it explicitly.
        callButton.alpha = if (ready) 1f else 0.38f
        readiness.text = message.orEmpty()
        readiness.visibility = if (message == null) GONE else VISIBLE
    }

    /** Whose number is on the pad, under it; the number makes room rather than the pad growing. */
    fun setMatchedName(name: String?) {
        matchedName.text = name.orEmpty()
        val shown = !name.isNullOrBlank()
        if (shown == (matchedName.visibility == VISIBLE)) return
        matchedName.visibility = if (shown) VISIBLE else GONE
        val lift = if (shown) -dp(8).toFloat() else 0f
        if (Motion.enabled && isLaidOut) destination.animate().translationY(lift).setDuration(160L).setInterpolator(Motion.ARRIVE).start()
        else destination.translationY = lift
    }

    /** A long number shrinks instead of scrolling out of sight. */
    private fun fitNumber() {
        val most = if (floating) 26f else 32f
        destination.textSize = when (destination.length()) {
            in 0..12 -> most
            in 13..15 -> most * 0.85f
            else -> most * 0.7f
        }
    }

    private fun showBackspace(shown: Boolean) {
        backspaceShown = shown
        backspace.animate().cancel()
        if (shown) {
            backspace.visibility = VISIBLE
            if (Motion.enabled && isLaidOut) { backspace.alpha = 0f; backspace.animate().alpha(1f).setDuration(120L).start() } else backspace.alpha = 1f
        } else backspace.visibility = INVISIBLE
    }

    private fun deleteBeforeCursor() {
        val input = destination.text ?: return
        val start = destination.selectionStart.coerceAtLeast(0)
        val end = destination.selectionEnd.coerceAtLeast(0)
        if (start != end) input.delete(minOf(start, end), maxOf(start, end)) else if (start > 0) input.delete(start - 1, start)
    }

    private fun type(key: String) {
        val input = destination.text ?: return
        val start = minOf(destination.selectionStart, destination.selectionEnd).coerceAtLeast(0)
        val end = maxOf(destination.selectionStart, destination.selectionEnd).coerceAtLeast(0)
        input.replace(start, end, key)
        destination.setSelection((start + key.length).coerceAtMost(destination.length()))
    }

    private fun keyView(key: String, keyId: Int) = DialPadKeyView(context, key).apply {
        id = keyId
        layoutParams = GridLayout.LayoutParams().apply {
            width = 0
            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            val gap = dp(if (floating) 3 else 5)
            setMargins(gap, dp(3), gap, dp(3))
        }
        if (floating) backgroundTintList = ColorStateList.valueOf(color(MaterialR.attr.colorSurfaceContainerLowest))
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            type(key)
        }
        // The key says "+" under its 0; holding it is how every phone types one.
        if (key == "0") setOnLongClickListener { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); type("+"); true }
        Motion.press(this)
    }

    private fun simChip(line: SimLine) = Chip(context).apply {
        // The chosen SIM is filled with the primary color; the others are plain tonal
        // chips with no outline, so the outline never reads as the selection.
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        id = View.generateViewId()
        tag = line.simId
        text = if (floating) "SIM${line.slotIndex + 1}" else DialerSimChoice.chipLabel(line)
        isCheckable = true
        isSingleLine = true
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        maxWidth = dp(160)
        minHeight = dp(48)
        isCheckedIconVisible = false
        chipBackgroundColor = ColorStateList(states, intArrayOf(
            color(androidx.appcompat.R.attr.colorPrimary), color(MaterialR.attr.colorSurfaceContainerHighest)))
        setTextColor(ColorStateList(states, intArrayOf(
            color(MaterialR.attr.colorOnPrimary), color(MaterialR.attr.colorOnSurfaceVariant))))
        chipStrokeWidth = 0f
        contentDescription = "SIM ${line.slotIndex + 1}, ${line.label}${line.phoneNumber?.let { ", $it" }.orEmpty()}"
        isSaveEnabled = false
        isSaveFromParentEnabled = false
        setOnClickListener { onSim(line.simId) }
    }

    private fun iconButton(drawable: Int, description: String, icon: Int) =
        MaterialButton(context, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
            setIconResource(drawable)
            iconTint = ColorStateList.valueOf(color(MaterialR.attr.colorOnSurfaceVariant))
            iconSize = dp(icon)
            iconPadding = 0
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            contentDescription = description
            cornerRadius = dp(22)
            insetTop = 0
            insetBottom = 0
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            gravity = Gravity.CENTER
        }

    private fun color(attr: Int) = HostUi.color(context, attr)
    private fun dp(value: Int) = HostUi.dp(context, value)

    companion object {
        /** Three keys a thumb covers without shifting the grip. */
        const val FLOATING_WIDTH_DP = 284
        private const val MIN_KEY_DP = 40
        /** Everything but the keys, with the readiness line showing. */
        private const val FLOATING_REST_DP = 208
        private const val DOCKED_REST_DP = 400
        private val CALL_GREEN = Color.rgb(24, 128, 56)
        private val KEYS = listOf(
            "1" to R.id.keypad_1, "2" to R.id.keypad_2, "3" to R.id.keypad_3,
            "4" to R.id.keypad_4, "5" to R.id.keypad_5, "6" to R.id.keypad_6,
            "7" to R.id.keypad_7, "8" to R.id.keypad_8, "9" to R.id.keypad_9,
            "*" to R.id.keypad_star, "0" to R.id.keypad_0, "#" to R.id.keypad_hash,
        )
    }
}
