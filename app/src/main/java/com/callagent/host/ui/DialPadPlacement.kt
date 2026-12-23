package com.callagent.host.ui

import android.content.Context

/**
 * Where the floating dial pad rests: against the left or right edge, for the
 * thumb on that side, at any height. [vertical] is a share of the free height,
 * so it means the same place after the screen rotates or changes size.
 */
data class DialPadPlacement(
    val side: Side = Side.RIGHT,
    /** 0 at the top, 1 at the bottom. */
    val vertical: Float = 1f,
    val collapsed: Boolean = false,
) {
    enum class Side { LEFT, RIGHT }

    /** The room the pad may use, in its parent's pixels. */
    data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)

    fun switched() = copy(side = if (side == Side.LEFT) Side.RIGHT else Side.LEFT)

    fun x(area: Area, width: Int): Float =
        (if (side == Side.LEFT) area.left else maxOf(area.left, area.right - width)).toFloat()

    fun y(area: Area, height: Int): Float {
        val free = (area.bottom - area.top - height).coerceAtLeast(0)
        return area.top + free * vertical.coerceIn(0f, 1f)
    }

    /**
     * The resting place for a pad let go at [x], [y]: the nearer edge, or the
     * one it was thrown at, and the height it was left at.
     */
    fun dropped(area: Area, width: Int, height: Int, x: Float, y: Float, velocityX: Float, flingSpeed: Float): DialPadPlacement {
        val center = x + width / 2f
        val side = when {
            velocityX <= -flingSpeed -> Side.LEFT
            velocityX >= flingSpeed -> Side.RIGHT
            center < (area.left + area.right) / 2f -> Side.LEFT
            else -> Side.RIGHT
        }
        val free = area.bottom - area.top - height
        val share = if (free <= 0) vertical else ((y - area.top) / free).coerceIn(0f, 1f)
        return copy(side = side, vertical = share)
    }

    fun save(context: Context) {
        prefs(context).edit()
            .putString(KEY_SIDE, side.name).putFloat(KEY_VERTICAL, vertical).putBoolean(KEY_COLLAPSED, collapsed)
            .apply()
    }

    companion object {
        private const val KEY_SIDE = "side"
        private const val KEY_VERTICAL = "vertical"
        private const val KEY_COLLAPSED = "collapsed"

        private fun prefs(context: Context) = context.getSharedPreferences("host-dial-pad", Context.MODE_PRIVATE)

        fun load(context: Context): DialPadPlacement = prefs(context).let { saved ->
            DialPadPlacement(
                side = runCatching { Side.valueOf(saved.getString(KEY_SIDE, null).orEmpty()) }.getOrDefault(Side.RIGHT),
                vertical = saved.getFloat(KEY_VERTICAL, 1f).takeIf { it in 0f..1f } ?: 1f,
                collapsed = saved.getBoolean(KEY_COLLAPSED, false),
            )
        }
    }
}
