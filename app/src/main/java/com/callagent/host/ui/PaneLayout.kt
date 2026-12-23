package com.callagent.host.ui

/** A small, Android-free description of a reported fold. */
data class FoldGeometry(
    /** Bent, or with a gap: two halves rather than one flat screen. */
    val separating: Boolean,
    val axis: Axis,
    val startPx: Int,
    val endPx: Int,
) {
    enum class Axis { VERTICAL, HORIZONTAL }
}

/**
 * How much room the window has. Android recreates the activity when the phone
 * folds, rotates or is resized, so this is decided once per activity.
 */
enum class WindowRoom {
    /** A phone, or a foldable's cover screen: one page, the dial pad docked at the bottom. */
    COMPACT,
    /** An unfolded screen held upright: one page, but far too wide for one thumb, so the dial pad floats. */
    MEDIUM,
    /** An unfolded screen: navigation rail, list and detail side by side. */
    EXPANDED;

    val floatsDialPad: Boolean get() = this != COMPACT

    companion object {
        private const val MEDIUM_FROM_DP = 600
        /** Below this a rail and two panes leave each side narrower than a small phone. */
        private const val EXPANDED_FROM_DP = 720
        /**
         * A phone on its side is wide too, but too low for two columns and a
         * dial pad under their search bars: 504 for those, the rest for the
         * system bars. One page has the room to put the pad beside itself.
         */
        private const val EXPANDED_HEIGHT_DP = 560

        fun of(widthDp: Int, heightDp: Int): WindowRoom = when {
            widthDp >= EXPANDED_FROM_DP && heightDp >= EXPANDED_HEIGHT_DP -> EXPANDED
            widthDp >= MEDIUM_FROM_DP -> MEDIUM
            else -> COMPACT
        }
    }
}

/** Where the two panes go, in window pixels. */
data class PaneFrames(val listLeft: Int, val listRight: Int, val detailLeft: Int, val detailRight: Int)

object PaneLayout {
    const val RAIL_DP = 88
    private const val MIN_PANE_DP = 280
    /** Kept free on each side of a hinge that is actually bent. */
    private const val HINGE_CLEARANCE_DP = 8

    /**
     * Splits the window at its vertical hinge, so nothing is ever drawn across
     * the crease; without one, in the middle, which is where the hinge of a
     * phone that has not reported it yet will turn out to be.
     */
    fun split(
        windowWidth: Int,
        safeLeft: Int,
        safeRight: Int,
        railWidth: Int,
        density: Float,
        fold: FoldGeometry?,
    ): PaneFrames {
        val left = safeLeft + railWidth
        val right = (windowWidth - safeRight).coerceAtLeast(left)
        val minimum = (MIN_PANE_DP * density).toInt()
        val hinge = fold?.takeIf {
            it.axis == FoldGeometry.Axis.VERTICAL && it.startPx - left >= minimum && right - it.endPx >= minimum
        }
        val clearance = if (hinge?.separating == true) (HINGE_CLEARANCE_DP * density).toInt() else 0
        val middle = (windowWidth / 2).coerceIn(minOf(left + minimum, right), maxOf(right - minimum, left))
        val listEnd = (hinge?.startPx ?: middle) - clearance
        val detailStart = (hinge?.endPx ?: middle) + clearance
        return PaneFrames(
            listLeft = left,
            listRight = listEnd.coerceAtLeast(left),
            detailLeft = detailStart,
            detailRight = right.coerceAtLeast(detailStart),
        )
    }

    /**
     * The rows between [top] and [bottom] a page may use. A screen that bends
     * in one piece shows a page right across its crease; two screens with a
     * gap between them would lose lines in it, so there the page keeps to the
     * larger half. An open keyboard is already outside [bottom].
     */
    fun rows(top: Int, bottom: Int, fold: FoldGeometry?): Pair<Int, Int> {
        val gap = fold?.takeIf {
            it.separating && it.axis == FoldGeometry.Axis.HORIZONTAL && it.endPx > it.startPx &&
                it.startPx in (top + 1) until bottom
        } ?: return top to bottom
        val upper = gap.startPx - top
        val lower = (bottom - gap.endPx).coerceAtLeast(0)
        return if (upper >= lower) top to gap.startPx else gap.endPx to bottom
    }

    /**
     * Where the floating dial pad may go. A phone standing half folded on a
     * table keeps it on the flat lower half, when that half can hold it.
     */
    fun padRows(top: Int, bottom: Int, fold: FoldGeometry?, neededHeight: Int): Pair<Int, Int> {
        val crease = fold?.takeIf { it.separating && it.axis == FoldGeometry.Axis.HORIZONTAL } ?: return top to bottom
        return if (crease.endPx > top && bottom - crease.endPx >= neededHeight) crease.endPx to bottom else top to bottom
    }
}

/** How much of a pane the dial pad lies over, from its top and from its bottom. */
data class PadCover(val top: Int = 0, val bottom: Int = 0) {
    companion object {
        val NONE = PadCover()

        /**
         * The page keeps clear of the pad on its shorter side, so its lines can
         * always be scrolled into the free, taller part. All values are in the
         * same coordinates; [gap] is the space left between the two.
         */
        fun of(
            paneLeft: Int, paneTop: Int, paneRight: Int, paneBottom: Int,
            padLeft: Int, padTop: Int, padRight: Int, padBottom: Int,
            gap: Int,
        ): PadCover {
            if (padRight <= paneLeft || padLeft >= paneRight || padBottom <= paneTop || padTop >= paneBottom) return NONE
            val above = padTop - paneTop
            val below = paneBottom - padBottom
            return if (above >= below) PadCover(bottom = paneBottom - padTop + gap) else PadCover(top = padBottom - paneTop + gap)
        }
    }
}
