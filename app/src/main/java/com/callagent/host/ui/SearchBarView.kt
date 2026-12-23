package com.callagent.host.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.callagent.host.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.R as MaterialR

/**
 * The search pill at the top of a page. It takes any text from the system
 * keyboard, clears with one tap, and with [onBack] starts with a back arrow,
 * so a page that is mostly for finding someone needs no title above it.
 */
@SuppressLint("ViewConstructor")
class SearchBarView(
    context: Context,
    hint: String,
    inputId: Int,
    query: String,
    onBack: (() -> Unit)? = null,
    private val onQuery: (String) -> Unit,
) : LinearLayout(context) {
    val input = TextInputEditText(context).apply {
        id = inputId
        this.hint = hint
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        background = null
        setSingleLine(true)
        setPadding(0, 0, 0, 0)
        setTextAppearance(MaterialR.style.TextAppearance_Material3_BodyLarge)
        setTextColor(HostUi.color(context, MaterialR.attr.colorOnSurface))
        setHintTextColor(HostUi.color(context, MaterialR.attr.colorOnSurfaceVariant))
        setText(query)
        setSelection(length())
    }
    private val clear = icon(R.drawable.ic_ui_close, "清除搜索").apply { setOnClickListener { input.text?.clear() } }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(56)
        background = HostUi.pill(context)
        if (onBack != null) {
            addView(icon(R.drawable.call_ui_back, "返回").apply { id = R.id.screen_back; setOnClickListener { onBack() } },
                LayoutParams(dp(48), dp(48)).apply { marginStart = dp(4); marginEnd = dp(4) })
        } else {
            addView(ImageView(context).apply {
                setImageDrawable(HostUi.tint(context, R.drawable.ic_ui_search, MaterialR.attr.colorOnSurfaceVariant))
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LayoutParams(dp(24), dp(24)).apply { marginStart = dp(20); marginEnd = dp(12) })
        }
        addView(input, LayoutParams(0, dp(56), 1f))
        addView(clear, LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(4) })
        clear.visibility = if (query.isEmpty()) INVISIBLE else VISIBLE
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                clear.visibility = if (s.isNullOrEmpty()) INVISIBLE else VISIBLE
                onQuery(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        // Results already follow every letter; the key only has to uncover them.
        input.setOnEditorActionListener { view, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) ViewCompat.getWindowInsetsController(view)?.hide(WindowInsetsCompat.Type.ime())
            action == EditorInfo.IME_ACTION_SEARCH
        }
    }

    private fun icon(drawable: Int, description: String) =
        MaterialButton(context, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
            setIconResource(drawable)
            iconTint = ColorStateList.valueOf(HostUi.color(context, MaterialR.attr.colorOnSurfaceVariant))
            iconSize = dp(24)
            iconPadding = 0
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            contentDescription = description
            cornerRadius = dp(24)
            insetTop = 0
            insetBottom = 0
            minWidth = 0
            minimumWidth = 0
            setPadding(0, 0, 0, 0)
        }

    private fun dp(value: Int) = HostUi.dp(context, value)
}
