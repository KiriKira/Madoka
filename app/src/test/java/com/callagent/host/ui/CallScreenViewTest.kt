package com.callagent.host.ui

import android.app.Activity
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.util.ReflectionHelpers
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w416dp-h657dp-port-mdpi")
class CallScreenViewTest {
    init {
        // Frames come with the clock, so that a movement can be caught half way.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(10))
    }

    private val activity = Robolectric.buildActivity(Activity::class.java).also {
        it.get().setTheme(com.google.android.material.R.style.Theme_Material3Expressive_DayNight_NoActionBar)
    }.setup().get()
    private val screen = CallScreenView(activity)

    private val talking = CallScreenView.State(line = "SIM 1", name = "张三", number = "13800138000", phase = "通话中",
        buttons = CallScreenView.Buttons.TALK, activeSinceNanos = System.nanoTime(), keypad = true)

    @After
    fun forgetTheSide() {
        activity.getSharedPreferences("host-dial-pad", 0).edit().clear().commit()
    }

    /** Half of a split cover screen, with the keypad open: too low for everything. */
    @Test
    fun aLowWindowKeepsTheNameAndHangingUpWithTheKeypadOpen() {
        activity.setContentView(FrameLayout(activity).apply { addView(screen, FrameLayout.LayoutParams(416, 400)) })
        screen.show(talking)
        idle(1000)
        val name = views(screen).filterIsInstance<TextView>().first { it.text.toString() == "张三" }
        val hangUp = views(screen).first { it.contentDescription?.toString() == "挂断" }
        assertTrue("the name is on the screen", visibleHeight(name) >= name.height)
        assertEquals("and so is hanging up", hangUp.height, visibleHeight(hangUp))
    }

    /** The upper half of a split screen: the picture goes before the state does. */
    @Test
    fun aLowWindowShowsTheWholeStateAboveTheButtons() {
        activity.setContentView(FrameLayout(activity).apply { addView(screen, FrameLayout.LayoutParams(416, 480)) })
        screen.show(talking.copy(keypad = false))
        idle(1000)
        val state = views(screen).filterIsInstance<TextView>().first { it.text.toString() == talking.phase }
        assertEquals(state.height, visibleHeight(state))
        val bottom = IntArray(2).also(state::getLocationInWindow)[1] + state.height
        val buttons = views(screen).first { it.contentDescription?.toString() == "静音" }
        assertTrue("clear of the buttons", bottom <= IntArray(2).also(buttons::getLocationInWindow)[1])
    }

    /** A contact has a name and a number, and the route stands under both. */
    @Test
    fun theKeypadLeavesTheWholeCallerInSight() {
        activity.setContentView(screen)
        screen.show(talking.copy(route = "直连", digits = "10"))
        idle(1000)
        val route = text("直连")
        assertEquals(route.height, visibleHeight(route))
        assertTrue("clear of the digits sent", box(route).bottom <= box(text("10")).top)
        assertEquals("and hanging up is whole", button("挂断").height, visibleHeight(button("挂断")))
    }

    @Test
    @Config(qualifiers = INNER)
    fun unfoldedTheButtonsAreOneCardLevelWithTheCaller() {
        activity.setContentView(screen)
        screen.show(talking.copy(keypad = false, route = "直连"))
        idle(1000)
        val card = box(card())
        val parts = listOf("静音", "挂断", "听筒", "发送按键 1", "发送按键 0", "发送按键 #").map { box(button(it)) }
        assertTrue("everything to press is on the card: $card $parts", parts.all(card::contains))
        assertTrue("none over another: $parts", parts.indices.all { i -> (0 until i).none { android.graphics.Rect.intersects(parts[i], parts[it]) } })
        assertTrue("nothing left to open", shown().none { it.contentDescription?.toString() == "键盘" })
        assertEquals("in the middle of the height", screen.height / 2f, card.exactCenterY(), 1f)
        val caller = listOf("张三", "13800138000", "通话中", "SIM 1", "直连").map { box(text(it)) }
        assertTrue("the caller is beside it: $caller", caller.all { it.right <= card.left })
        assertEquals("level with it", card.exactCenterY(), (box(picture()).top + caller.maxOf { it.bottom }) / 2f, 12f)
        assertEquals("in the middle of the rest", card.left / 2f, box(text("张三")).exactCenterX(), 1f)
    }

    @Test
    @Config(qualifiers = INNER)
    fun theCardIsWhereTheDialPadWasLeft() {
        DialPadPlacement(side = DialPadPlacement.Side.LEFT).save(activity)
        val left = CallScreenView(activity)
        activity.setContentView(left)
        left.show(talking)
        idle(1000)
        val hangUp = views(left).first { it.contentDescription?.toString() == "挂断" && it.isShown }
        assertTrue(box(hangUp).right < left.width / 2)
        val back = views(left).first { it.contentDescription?.toString() == "返回" }
        val card = ReflectionHelpers.getField<View>(left, "card")
        assertTrue("clear of the way back", !android.graphics.Rect.intersects(box(back), box(card)))
    }

    @Test
    @Config(qualifiers = INNER)
    fun hangingUpStaysInPlaceFromDialingToTheEnd() {
        val sent = mutableListOf<String>()
        screen.onDigit = { sent += it }
        activity.setContentView(screen)
        screen.show(talking.copy(phase = "正在呼叫…", buttons = CallScreenView.Buttons.HANG_UP, activeSinceNanos = null, keypad = false))
        idle(1000)
        val place = box(button("挂断"))
        val keys = box(button("发送按键 5"))
        assertTrue("it can be ended already", button("挂断").isEnabled)
        listOf("发送按键 5", "静音", "听筒").forEach { assertTrue("$it waits for an answer", !button(it).isEnabled) }
        button("发送按键 5").performClick()
        screen.show(talking.copy(keypad = false))
        idle(1000)
        assertEquals(place, box(button("挂断")))
        assertEquals(keys, box(button("发送按键 5")))
        listOf("发送按键 5", "静音", "听筒").forEach { assertTrue("$it works", button(it).isEnabled) }
        sent.clear()
        button("发送按键 5").performClick()
        assertEquals(listOf("5"), sent)
        screen.show(talking.copy(phase = "通话已结束", buttons = CallScreenView.Buttons.CLOSE, keypad = false))
        idle(1000)
        assertEquals("closing takes its place", place, box(button("关闭")))
        assertTrue(shown().none { it.contentDescription?.toString() == "挂断" })
        assertTrue(!button("发送按键 5").isEnabled)
    }

    @Test
    @Config(qualifiers = INNER)
    fun aCallThatNeverBeganLeavesNoKeypad() {
        activity.setContentView(screen)
        screen.show(ringing)
        idle(1000)
        assertTrue(box(card()).contains(box(button("接听"))) && box(card()).contains(box(button("拒接"))))
        assertTrue(shown().none { it.contentDescription?.toString() == "发送按键 1" })
        screen.show(ringing.copy(phase = "通话已结束", buttons = CallScreenView.Buttons.CLOSE, waiting = false))
        idle(1000)
        assertTrue(!card().isShown)
        assertEquals("one way out, under the caller", box(text("张三")).exactCenterX(), box(button("关闭")).exactCenterX(), 1f)
        assertEquals(screen.width / 2f, box(text("张三")).exactCenterX(), 1f)
    }

    @Test
    @Config(qualifiers = INNER)
    fun theCardGrowsWhenACallIsAnswered() {
        activity.setContentView(screen)
        screen.show(ringing)
        idle(1000)
        val small = card().height
        screen.show(talking)
        idle(60)
        val between = card().height
        idle(1000)
        assertTrue("$small < $between < ${card().height}", between in small + 1 until card().height)
        assertTrue(box(card()).contains(box(button("发送按键 1"))))
    }

    /** Half folded, nothing lies across the hinge. */
    @Test
    @Config(qualifiers = INNER)
    fun halfFoldedLikeABookEachSideHasItsHalf() {
        screen.fold = FoldGeometry(true, FoldGeometry.Axis.VERTICAL, 456, 476)
        activity.setContentView(screen)
        screen.show(talking.copy(route = "中继：东京一号节点、当前节点、新加坡备用节点"))
        idle(1000)
        assertTrue(box(card()).left >= 476)
        listOf("张三", "SIM 1", "中继：东京一号节点、当前节点、新加坡备用节点").forEach { assertTrue(it, box(text(it)).right <= 456) }
    }

    @Test
    @Config(qualifiers = "w704dp-h932dp-port-mdpi")
    fun halfFoldedOnATableTheCardIsOnTheFlatHalf() {
        screen.fold = FoldGeometry(true, FoldGeometry.Axis.HORIZONTAL, 456, 476)
        activity.setContentView(screen)
        screen.show(talking.copy(route = "直连"))
        idle(1000)
        assertTrue(box(card()).top >= 476 && box(card()).bottom <= screen.height)
        assertTrue(box(card()).contains(box(button("挂断"))))
        assertTrue(box(text("直连")).bottom <= 456)
    }

    /** The cover screen on its side, and windows still smaller. */
    @Test
    @Config(qualifiers = "w657dp-h416dp-land-mdpi")
    fun lowWindowsKeepTheWholeCard() {
        val frame = FrameLayout(activity)
        activity.setContentView(frame)
        frame.addView(screen)
        screen.show(talking)
        for ((width, height) in listOf(657 to 416, 657 to 360, 500 to 400, 480 to 360)) {
            screen.layoutParams = FrameLayout.LayoutParams(width, height)
            idle(1000)
            val card = box(card())
            val parts = listOf("静音", "挂断", "听筒", "发送按键 1", "发送按键 #").map { box(button(it)) }
            assertTrue("$width×$height: $card $parts", parts.all(card::contains) && box(screen).contains(card))
            assertTrue("$width×$height: none over another", parts.indices.all { i -> (0 until i).none { android.graphics.Rect.intersects(parts[i], parts[it]) } })
            assertTrue("$width×$height: the name beside it", box(text("张三")).right <= card.left)
        }
    }

    @Test
    fun nothingRunsWhileTheScreenIsOffAndTheTimeIsRightAfterwards() {
        activity.setContentView(screen)
        screen.show(talking.copy(keypad = false))
        idle(100)
        // Robolectric reports every window as hidden until told otherwise.
        hide(false)
        assertTrue(ticking())
        hide(true)
        assertTrue("no work for a dark screen", !ticking())
        hide(false)
        assertTrue(ticking())

        screen.show(talking.copy(buttons = CallScreenView.Buttons.HANG_UP, activeSinceNanos = null, waiting = true, keypad = false))
        assertNotNull(pulse())
        hide(true)
        assertNull(pulse())
        hide(false)
        assertNotNull(pulse())
    }

    private val ringing = talking.copy(phase = "来电", buttons = CallScreenView.Buttons.ANSWER, activeSinceNanos = null, waiting = true, keypad = false)

    private fun shown() = views(screen).filter(View::isShown)
    private fun button(name: String) = shown().first { it.contentDescription?.toString() == name && it.isClickable }
    private fun text(value: String) = shown().filterIsInstance<TextView>().first { it.text.toString() == value }
    private fun card(): View = ReflectionHelpers.getField(screen, "card")
    private fun picture(): View = ReflectionHelpers.getField(screen, "avatar")
    private fun box(view: View) = IntArray(2).also(view::getLocationInWindow).let { android.graphics.Rect(it[0], it[1], it[0] + view.width, it[1] + view.height) }

    private fun hide(on: Boolean) =
        screen.dispatchWindowVisibilityChanged(if (on) View.GONE else View.VISIBLE)

    private fun ticking(): Boolean {
        val timer = views(screen).filterIsInstance<TextView>().first { it.text.matches(Regex("\\d\\d:\\d\\d")) }
        val stale = "99:99"
        timer.text = stale
        idle(1100)
        return timer.text.toString() != stale
    }

    private fun pulse(): Any? = ReflectionHelpers.getField(screen, "pulse")

    private fun visibleHeight(view: View): Int = android.graphics.Rect().let { if (view.getGlobalVisibleRect(it)) it.height() else 0 }

    /** Frame by frame: a longer step would move an animation by one frame only. */
    private fun idle(millis: Long) = repeat((millis / 10).toInt()) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10)) }

    private fun views(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(views(view.getChildAt(index)))
    }

    private companion object {
        /** An unfolded phone. */
        const val INNER = "w932dp-h704dp-land-mdpi"
    }
}
