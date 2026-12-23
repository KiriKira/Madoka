package com.callagent.host.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.callagent.host.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.R as MaterialR

/** The crease or hinge of a folding phone. One opened flat reports its crease too: nothing has to avoid that one, but panes meet there. */
fun WindowLayoutInfo.foldGeometry(): FoldGeometry? = displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()?.let {
    val vertical = it.orientation == FoldingFeature.Orientation.VERTICAL
    FoldGeometry(
        separating = it.isSeparating,
        axis = if (vertical) FoldGeometry.Axis.VERTICAL else FoldGeometry.Axis.HORIZONTAL,
        startPx = if (vertical) it.bounds.left else it.bounds.top,
        endPx = if (vertical) it.bounds.right else it.bounds.bottom,
    )
}

/**
 * The window: navigation, one or two panes, and the floating dial pad above
 * them. It lives as long as its activity; only the pages in the panes change.
 *
 * It places everything itself from the window size, the system bars, the
 * keyboard and the hinge, in one layout pass. The keyboard slides, and what
 * sits above it slides along.
 */
@SuppressLint("ViewConstructor")
class HostScaffold(context: Context, val room: WindowRoom) : ViewGroup(context) {
    val navigation: NavigationBarView
    val list = PaneView(context, R.id.main_content_scroll, dp(MAX_CONTENT_DP))
    /** The second column, on a screen wide enough for one. */
    val detail: PaneView? = if (room == WindowRoom.EXPANDED) PaneView(context, R.id.detail_content_scroll, dp(MAX_CONTENT_DP)) else null

    /** Whether the bottom bar shows; a rail always does. */
    var navigationShown = true
        set(value) { if (field != value) { field = value; navigation.visibility = if (value || detail != null) VISIBLE else GONE; requestLayout() } }

    var fold: FoldGeometry? = null
        set(value) { if (field != value) { field = value; requestLayout() } }

    /** The floating dial pad, while the page shown wants one. */
    var padLayer: FloatingPadLayer? = null
        set(value) {
            if (field === value) return
            field?.let(::removeView)
            field = value
            if (value != null) {
                (value.parent as? ViewGroup)?.removeView(value)
                addView(value)
                value.onPlaced = { requestLayout() }
                value.keyboardVisible = keyboardVisible
            }
            requestLayout()
        }

    var keyboardVisible = false
        private set

    private var bars = Insets.NONE
    private var keyboard = 0
    private var keyboardMoving = false
    private var latestInsets: WindowInsetsCompat? = null
    private var frames = PaneFrames(0, 0, 0, 0)
    private var top = 0
    private var bottom = 0

    init {
        id = R.id.adaptive_content_host
        setBackgroundColor(HostUi.color(context, MaterialR.attr.colorSurface))
        clipChildren = false
        navigation = if (detail == null) {
            BottomNavigationView(context).apply { id = R.id.main_bottom_navigation }
        } else {
            NavigationRailView(context).apply {
                id = R.id.main_navigation_rail
                // Halfway down, where the thumb of the hand holding that side already is.
                menuGravity = android.view.Gravity.CENTER
                setBackgroundColor(HostUi.color(context, MaterialR.attr.colorSurface))
            }
        }
        navigation.inflateMenu(R.menu.main_navigation)
        navigation.labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_LABELED
        // This view already accounts for the system bars; Material would add them a second time.
        ViewCompat.setOnApplyWindowInsetsListener(navigation) { _, insets -> insets }
        addView(list)
        detail?.let(::addView)
        addView(navigation)
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            latestInsets = insets
            setKeyboardVisible(insets.isVisible(WindowInsetsCompat.Type.ime()))
            // While the keyboard slides its final place arrives first; follow the slide instead.
            if (!keyboardMoving) apply(insets) else applyBars(insets)
            insets
        }
        ViewCompat.setWindowInsetsAnimationCallback(this, object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_STOP) {
            override fun onPrepare(animation: WindowInsetsAnimationCompat) {
                if (animation.typeMask and WindowInsetsCompat.Type.ime() != 0) keyboardMoving = true
            }
            override fun onProgress(insets: WindowInsetsCompat, running: MutableList<WindowInsetsAnimationCompat>): WindowInsetsCompat {
                if (keyboardMoving) setKeyboard(insets.getInsets(WindowInsetsCompat.Type.ime()).bottom)
                return insets
            }
            override fun onEnd(animation: WindowInsetsAnimationCompat) {
                if (animation.typeMask and WindowInsetsCompat.Type.ime() == 0) return
                keyboardMoving = false
                latestInsets?.let(::apply)
            }
        })
    }

    private fun setKeyboardVisible(visible: Boolean) {
        if (visible == keyboardVisible) return
        keyboardVisible = visible
        list.keyboardVisible = visible
        detail?.keyboardVisible = visible
        padLayer?.keyboardVisible = visible
    }

    private fun apply(insets: WindowInsetsCompat) {
        applyBars(insets)
        setKeyboard(insets.getInsets(WindowInsetsCompat.Type.ime()).bottom)
    }

    private fun applyBars(insets: WindowInsetsCompat) {
        val next = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        if (next != bars) { bars = next; requestLayout() }
    }

    private fun setKeyboard(height: Int) {
        if (height != keyboard) { keyboard = height; requestLayout() }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        val safeBottom = height - maxOf(bars.bottom, keyboard)
        if (detail != null) {
            val rail = dp(PaneLayout.RAIL_DP)
            setPaddingOf(navigation, bars.left, bars.top, 0, bars.bottom)
            navigation.measure(exactly(rail + bars.left), exactly(height))
            frames = PaneLayout.split(width, bars.left, bars.right, rail, resources.displayMetrics.density, fold)
            PaneLayout.rows(bars.top, safeBottom, fold).let { top = it.first; bottom = it.second }
        } else {
            var end = safeBottom
            if (navigation.visibility != GONE) {
                // The bar's color runs on behind the gesture area; an open keyboard simply covers it.
                setPaddingOf(navigation, bars.left, 0, bars.right, bars.bottom)
                navigation.measure(exactly(width), exactly(dp(BAR_DP) + bars.bottom))
                end = minOf(end, height - navigation.measuredHeight)
            }
            PaneLayout.rows(bars.top, end, fold).let { top = it.first; bottom = it.second }
            // Too low for the pad to stay under the search bar: the page makes room beside it instead.
            val beside = padLayer?.takeIf { it.expanded && bottom - top < dp(PAD_BESIDE_HEIGHT_DP) }?.let { it.side to it.columnWidth }
            frames = when (beside?.first) {
                null -> PaneFrames(bars.left, width - bars.right, 0, 0)
                DialPadPlacement.Side.LEFT -> PaneFrames(bars.left + beside.second, width - bars.right, 0, 0)
                DialPadPlacement.Side.RIGHT -> PaneFrames(bars.left, width - bars.right - beside.second, 0, 0)
            }
        }
        val rows = (bottom - top).coerceAtLeast(0)
        val layer = padLayer
        if (layer != null) {
            val right = width - bars.right
            val left = if (detail != null) frames.listLeft else bars.left
            val (padTop, padBottom) = PaneLayout.padRows(top, bottom, fold, dp(PAD_MIN_HEIGHT_DP))
            layer.setArea(DialPadPlacement.Area(left, padTop, right, padBottom))
            layer.measure(exactly(width), exactly(height))
            list.cover = layer.coverOf(frames.listLeft, top, frames.listRight, bottom)
            detail?.cover = layer.coverOf(frames.detailLeft, top, frames.detailRight, bottom)
        } else {
            list.cover = PadCover.NONE
            detail?.cover = PadCover.NONE
        }
        list.measure(exactly(frames.listRight - frames.listLeft), exactly(rows))
        detail?.measure(exactly(frames.detailRight - frames.detailLeft), exactly(rows))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        if (navigation.visibility != GONE) {
            if (detail != null) navigation.layout(0, 0, navigation.measuredWidth, height)
            else navigation.layout(0, height - navigation.measuredHeight, width, height)
        }
        list.layout(frames.listLeft, top, frames.listRight, top + list.measuredHeight)
        detail?.layout(frames.detailLeft, top, frames.detailRight, top + detail.measuredHeight)
        padLayer?.layout(0, 0, width, height)
    }

    private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size.coerceAtLeast(0), MeasureSpec.EXACTLY)

    private fun setPaddingOf(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        if (view.paddingLeft != left || view.paddingTop != top || view.paddingRight != right || view.paddingBottom != bottom) {
            view.setPadding(left, top, right, bottom)
        }
    }

    private fun dp(value: Int) = HostUi.dp(context, value)

    private companion object {
        const val MAX_CONTENT_DP = 760
        const val BAR_DP = 80
        const val PAD_MIN_HEIGHT_DP = 372
        /** The pad at full size with its margins, and a page's header above it. */
        const val PAD_BESIDE_HEIGHT_DP = 504
    }
}
