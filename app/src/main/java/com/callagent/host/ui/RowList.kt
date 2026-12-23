package com.callagent.host.ui

import android.view.View
import android.widget.LinearLayout

/**
 * The rows of a list, in a [column] of a page. A row that did not change keeps
 * its view, so news about one call or message costs one row and not the list.
 * A long list shows a screenful at once and gets the rest a few rows a frame,
 * so opening its page never holds up the finger that opened it.
 */
class RowList(private val column: LinearLayout) {
    /** [content] is everything the view shows: equal content, same view. */
    class Row(val content: Any, val build: () -> View)

    private class Placed(val content: Any, val view: View)

    /** What is in the column, in its order. */
    private val placed = ArrayList<Placed>()
    private var rows: List<Row> = emptyList()
    private val goOn = object : Runnable {
        override fun run() {
            // Rows added out of sight would all be measured in the frame that shows them; [show] takes this up again.
            if (!column.isShown) return
            val start = System.nanoTime()
            if (!place { System.nanoTime() - start < SLICE_NANOS }) column.postOnAnimation(this)
        }
    }

    /** Shows [next]; with [whole], all of it in this frame, for a page that opens further down. */
    fun show(next: List<Row>, whole: Boolean = false) {
        column.removeCallbacks(goOn)
        // What the user may be looking at is replaced at once, however far down it is.
        val now = maxOf(AT_ONCE, placed.size)
        rows = next.distinctBy(Row::content)
        val wanted = rows.mapTo(HashSet(rows.size), Row::content)
        for (index in placed.indices.reversed()) if (placed[index].content !in wanted) {
            column.removeViewAt(index)
            placed.removeAt(index)
        }
        if (!place { index -> whole || index < now }) column.postDelayed(goOn, SETTLE_MS)
    }

    /** Puts the rows in their places from the top and builds the missing ones; false when [mayBuild] ended it early. */
    private fun place(mayBuild: (index: Int) -> Boolean): Boolean {
        val known = placed.associateByTo(HashMap(placed.size), Placed::content)
        rows.forEachIndexed { index, row ->
            if (placed.getOrNull(index)?.content == row.content) return@forEachIndexed
            val there = known[row.content]
            if (there != null) {
                val from = placed.indexOf(there)
                column.removeViewAt(from)
                placed.removeAt(from)
            } else if (!mayBuild(index)) return false
            val next = there ?: Placed(row.content, row.build())
            column.addView(next.view, index)
            placed.add(index, next)
        }
        return true
    }

    private companion object {
        /** More than the tallest screen has room for. */
        const val AT_ONCE = 14
        /** The page comes in first. */
        const val SETTLE_MS = 200L
        /** Leaves most of a 120 Hz frame to drawing. */
        const val SLICE_NANOS = 3_000_000L
    }
}
