package com.callagent.host.ui

import android.app.Activity
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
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
import org.robolectric.util.ReflectionHelpers
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w416dp-h657dp-port-mdpi")
class CallScreenViewTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).also {
        it.get().setTheme(com.google.android.material.R.style.Theme_Material3Expressive_DayNight_NoActionBar)
    }.setup().get()
    private val screen = CallScreenView(activity)

    private val talking = CallScreenView.State(line = "SIM 1", name = "张三", number = "13800138000", phase = "通话中",
        buttons = CallScreenView.Buttons.TALK, activeSinceNanos = System.nanoTime(), keypad = true)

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

    private fun idle(millis: Long) = Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun views(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(views(view.getChildAt(index)))
    }
}
