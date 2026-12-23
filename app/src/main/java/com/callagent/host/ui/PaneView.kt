package com.callagent.host.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

/** One page: a scrolling [content] between a bar that stays at the top and one that stays at the bottom. */
class PanePage(
    /** Same key, same page: it is brought up to date rather than shown anew. */
    val key: String,
    val content: LinearLayout,
    val header: View? = null,
    /** Lies over the end of the page; the page can always be scrolled clear of it. */
    val footer: View? = null,
    /** The dial pad gives its place to the keyboard; a message box stays above it. */
    val footerYieldsToKeyboard: Boolean = false,
    /** Opens at its end and stays there as it grows, like a conversation. */
    val startAtEnd: Boolean = false,
    /** Stays in the window, out of sight, while another page shows, so coming back to it takes no time. */
    val stays: Boolean = false,
    /** Brings the page up to date in place; false when it has to be rebuilt. */
    val refresh: () -> Boolean = { false },
    /** The page is about to go: let go of its views. */
    val onGone: () -> Unit = {},
    /** How far the user just scrolled, in pixels. */
    val onScroll: (Int) -> Unit = {},
)

/**
 * A column of the window that shows one [PanePage] at a time. Header, footer,
 * dial pad and scroll position are all settled in the same layout pass, so a
 * page never draws a frame in the wrong place.
 */
@SuppressLint("ViewConstructor")
class PaneView(context: Context, scrollId: Int, private val maxContentWidth: Int) : ViewGroup(context) {
    /** Holds the page shown and, hidden, those that stay. */
    private val stage = FrameLayout(context)
    private val hidden = HashMap<String, PanePage>()
    val scroll = ScrollView(context).apply {
        id = scrollId
        isFillViewport = true
        clipToPadding = false
        contentDescription = "Madoka 主机页面"
    }
    var page: PanePage? = null
        private set

    /** What the floating dial pad hides of this pane. */
    var cover = PadCover.NONE
        set(value) { if (field != value) { field = value; requestLayout() } }

    var keyboardVisible = false
        set(value) {
            if (field == value) return
            field = value
            val footer = page?.takeIf { it.footerYieldsToKeyboard }?.footer ?: return
            if (value) { footer.animate().cancel(); footer.visibility = GONE } else {
                footer.visibility = VISIBLE
                Motion.rise(footer)
            }
        }

    /** The page's reading position; [END] while it sits at its end. */
    val scrollPosition: Int get() = if (page?.startAtEnd == true && atEnd) END else pending ?: scroll.scrollY

    private val gap = HostUi.dp(context, 12)
    private var atEnd = true
    private var pending: Int? = null
    private var inLayout = false

    init {
        scroll.addView(stage, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll)
        scroll.setOnScrollChangeListener { _, _, y, _, oldY ->
            if (inLayout) return@setOnScrollChangeListener
            val range = stage.height - (scroll.height - scroll.paddingTop - scroll.paddingBottom)
            atEnd = range - y <= gap * 2
            page?.onScroll?.invoke(y - oldY)
        }
    }

    /** The page [key] left hidden here, if it is one that [stays][PanePage.stays]. */
    fun hidden(key: String): PanePage? = hidden[key]

    /** Makes room for another page: this one is hidden if it stays, and otherwise, or [forGood], let go of. */
    fun putAway(forGood: Boolean) {
        val last = page ?: return
        page = null
        if (last.stays && !forGood) {
            hidden[last.key] = last
            last.views().forEach { it.visibility = GONE }
        } else remove(last)
    }

    /** Lets go of the hidden pages whose key is [unwanted]. */
    fun drop(unwanted: (key: String) -> Boolean) {
        hidden.keys.filter(unwanted).forEach { key -> hidden.remove(key)?.let(::remove) }
    }

    private fun remove(gone: PanePage) {
        stage.removeView(gone.content)
        // The bar or the dial pad may be on another page already.
        listOfNotNull(gone.header, gone.footer).filter { it.parent === this }.forEach(::removeView)
        gone.onGone()
    }

    private fun PanePage.views() = listOfNotNull(content, header, footer)

    /** Shows [next], new or [hidden], at [position], or at its beginning (or end, if that is where it starts). */
    fun show(next: PanePage, position: Int?, enter: Motion.Enter?) {
        page = next
        if (hidden.remove(next.key) == null) {
            // As high as the pane at least, for a page that centers what it says.
            stage.addView(next.content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            listOfNotNull(next.header, next.footer).forEach {
                (it.parent as? ViewGroup)?.removeView(it)
                addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
        }
        next.views().forEach { it.visibility = VISIBLE }
        if (next.footerYieldsToKeyboard && keyboardVisible) next.footer?.visibility = GONE
        atEnd = next.startAtEnd && (position == null || position == END)
        pending = if (atEnd) null else position?.coerceAtLeast(0) ?: 0
        if (enter != null) {
            Motion.enter(scroll, enter)
            // Tabs have their search bar in the same place: only what is under it changes.
            if (enter != Motion.Enter.FADE) next.header?.let { Motion.enter(it, Motion.Enter.FADE) }
            if (next.footerYieldsToKeyboard) next.footer?.let(Motion::rise)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val side = ((width - maxContentWidth) / 2).coerceAtLeast(0)
        val inner = MeasureSpec.makeMeasureSpec(width - 2 * side, MeasureSpec.EXACTLY)
        val atMost = MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST)
        val header = page?.header?.also { it.measure(inner, atMost) }
        // The docked dial pad leaves a few people in sight above it, however short the window.
        (page?.footer as? DialPadView)?.fit(height - (header?.measuredHeight ?: 0))
        val footer = page?.footer?.takeIf { it.visibility != GONE }?.also { it.measure(inner, atMost) }
        val bottom = maxOf(footer?.let { it.measuredHeight + if (page?.footerYieldsToKeyboard == true) 0 else gap } ?: 0, cover.bottom)
        if (scroll.paddingLeft != side || scroll.paddingBottom != bottom) scroll.setPadding(side, 0, side, bottom)
        val taken = cover.top + (header?.measuredHeight ?: 0)
        scroll.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec((height - taken).coerceAtLeast(0), MeasureSpec.EXACTLY))
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        val side = ((width - maxContentWidth) / 2).coerceAtLeast(0)
        val header = page?.header
        header?.layout(side, cover.top, side + header.measuredWidth, cover.top + header.measuredHeight)
        val scrollTop = cover.top + (header?.measuredHeight ?: 0)
        inLayout = true
        scroll.layout(0, scrollTop, width, height)
        val target = pending
        if (page?.startAtEnd == true && atEnd) {
            scroll.scrollTo(0, stage.height)
        } else if (target != null) {
            scroll.scrollTo(0, target)
            // Rows may still be on their way; keep asking until the page is long enough, or the user scrolls.
            if (target == 0 || scroll.scrollY >= target) pending = null
        }
        inLayout = false
        page?.footer?.takeIf { it.visibility != GONE }?.let { it.layout(side, height - it.measuredHeight, side + it.measuredWidth, height) }
    }

    override fun onInterceptTouchEvent(event: android.view.MotionEvent): Boolean {
        pending = null
        return false
    }

    companion object {
        /** A reading position that means "at the end", however long the page gets. */
        const val END = -1
    }
}
