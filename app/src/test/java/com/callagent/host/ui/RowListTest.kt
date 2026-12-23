package com.callagent.host.ui

import android.app.Activity
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RowListTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val column = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }.also(activity::setContentView)
    private val list = RowList(column)
    private var built = 0

    @Test
    fun aRowThatDidNotChangeKeepsItsViewWhereverItGoes() {
        list.show(rows("a", "b", "c"))
        val (a, b, c) = views()
        list.show(rows("new", "a", "c", "b"))
        assertEquals(listOf("new", "a", "c", "b"), shown())
        assertEquals("only the new row is built", 4, built)
        assertSame(a, column.getChildAt(1))
        assertSame(c, column.getChildAt(2))
        assertSame(b, column.getChildAt(3))
        list.show(rows("c"))
        assertEquals(listOf("c"), shown())
        assertSame(c, column.getChildAt(0))
        assertEquals(4, built)
        list.show(emptyList())
        assertEquals(0, column.childCount)
    }

    @Test
    fun aLongListStartsWithAScreenfulAndGetsTheRestRightAfter() {
        val names = names(60)
        list.show(rows(*names))
        assertEquals("the page must not wait for all of it", names.take(14), shown())
        idle()
        assertEquals(names.toList(), shown())
        assertEquals("each is built once", 60, built)

        // All of what one may be looking at is replaced in one go, however far down.
        val renamed = names.map { "$it!" }.toTypedArray()
        list.show(rows(*renamed))
        assertEquals(renamed.toList(), shown())
    }

    @Test
    fun aPageThatOpensFurtherDownHasAllItsRowsAtOnce() {
        val names = names(60)
        list.show(rows(*names), whole = true)
        assertEquals(names.toList(), shown())
    }

    @Test
    fun aHiddenListWaitsUntilItIsShownAgain() {
        val names = names(60)
        list.show(rows(*names))
        column.visibility = View.GONE
        idle()
        assertEquals(14, column.childCount)
        column.visibility = View.VISIBLE
        list.show(rows(*names))
        assertEquals("coming back must not wait for them either", 14, column.childCount)
        idle()
        assertEquals(names.toList(), shown())
    }

    @Test
    fun newsWhileTheRestIsOnItsWayEndsInTheRightOrder() {
        val names = names(40)
        list.show(rows(*names))
        val changed = (listOf("new") + names.drop(1) + "last").toTypedArray()
        list.show(rows(*changed))
        idle()
        assertEquals(changed.toList(), shown())
    }

    @Test
    fun equalRowsAreOneRow() {
        list.show(rows("a", "a", "b"))
        list.show(rows("a", "b", "a"))
        assertEquals(listOf("a", "b"), shown())
    }

    private fun names(count: Int) = Array(count) { "row $it" }
    private fun rows(vararg names: String) = names.map { name -> RowList.Row(name) { built++; View(activity).apply { tag = name } } }
    private fun views() = (0 until column.childCount).map(column::getChildAt)
    private fun shown() = views().map { it.tag as String }
    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
}
