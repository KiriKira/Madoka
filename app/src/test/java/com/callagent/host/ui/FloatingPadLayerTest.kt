package com.callagent.host.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import com.callagent.host.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.util.ReflectionHelpers
import java.time.Duration

/** The floating dial pad when its movements are interrupted: it has to end up whole, and in its place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w932dp-h704dp-land-xhdpi")
class FloatingPadLayerTest {
    private lateinit var activity: Activity
    private lateinit var host: FrameLayout
    private lateinit var pad: DialPadView
    private lateinit var layer: FloatingPadLayer

    @Before
    fun setup() {
        // Frames come with the clock, so that a movement can be caught half way.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(10))
        RuntimeEnvironment.getApplication().getSharedPreferences("host-dial-pad", 0).edit().clear().commit()
        activity = Robolectric.buildActivity(Activity::class.java).also {
            it.get().setTheme(com.google.android.material.R.style.Theme_Material3Expressive_DayNight_NoActionBar)
        }.setup().get()
        host = FrameLayout(activity)
        activity.setContentView(host)
        pad = DialPadView(activity, floating = true)
        layer = FloatingPadLayer(activity, pad)
        layer.setArea(DialPadPlacement.Area(0, 0, 1800, 1300))
        host.addView(layer)
        idle(1000)
    }

    @After
    fun animationsBackOn() = durationScale(1f)

    @Test
    fun foldingItAwayWhileItMovesDoesNotFreezeIt() {
        layer.placement.let { assertEquals(DialPadPlacement.Side.RIGHT, it.side) }
        pad.switchSide!!.performClick()
        idle(100)
        pad.collapse!!.performClick()
        idle(1000)
        assertFalse(pad.isShown)
        layer.expand()
        idle(1000)
        assertAtRest()
        // The window changes: the pad follows, which a movement thought to be still under way prevented.
        layer.setArea(DialPadPlacement.Area(400, 0, 1800, 1000))
        layer.requestLayout()
        idle(100)
        assertAtRest(left = 400, bottom = 1000)
    }

    @Test
    fun theKeyboardComingUpWhileItMovesDoesNotFreezeItEither() {
        pad.switchSide!!.performClick()
        idle(100)
        layer.keyboardVisible = true
        idle(1000)
        assertFalse(pad.isShown)
        layer.keyboardVisible = false
        layer.setArea(DialPadPlacement.Area(400, 0, 1800, 1000))
        layer.requestLayout()
        idle(1000)
        assertAtRest(left = 400, bottom = 1000)
    }

    @Test
    fun whatArrivesIsNotCutShortByWhatLeaves() {
        val opener = layer.findViewById<View>(R.id.dialer_open)
        pad.collapse!!.performClick()
        // The pad is gone after 120 ms; the button is still growing then.
        idle(130)
        assertFalse(pad.isShown)
        assertTrue("still on its way in: ${opener.alpha}", opener.alpha < 1f)
        idle(1000)
        assertEquals(1f, opener.alpha)
        assertEquals(1f, opener.scaleX)
    }

    @Test
    fun theKeyboardHidesAPadThatIsStillOpening() {
        pad.collapse!!.performClick()
        idle(1000)
        layer.expand()
        idle(50)
        layer.keyboardVisible = true
        idle(1000)
        assertFalse(pad.isShown)
        assertFalse(layer.findViewById<View>(R.id.dialer_open).isShown)
    }

    @Test
    fun withAnimationsTurnedOffADraggedPadKeepsItsSize() {
        durationScale(0f)
        val down = 1f to 1f
        touch(MotionEvent.ACTION_DOWN, down.first, down.second)
        touch(MotionEvent.ACTION_MOVE, down.first - 900f, down.second)
        assertEquals(1f, pad.scaleX)
        touch(MotionEvent.ACTION_UP, down.first - 900f, down.second)
        idle(100)
        assertEquals(DialPadPlacement.Side.LEFT, layer.placement.side)
        assertEquals(1f, pad.scaleX)
        assertEquals(1f, pad.scaleY)
        assertAtRest()
    }

    @Test
    fun leavingTheWindowInMidDragLetsGo() {
        touch(MotionEvent.ACTION_DOWN, 500f, 500f)
        touch(MotionEvent.ACTION_MOVE, 100f, 500f)
        idle(200)
        host.removeView(layer)
        host.addView(layer)
        idle(1000)
        assertAtRest()
        assertEquals(1f, pad.scaleX)
    }

    private fun assertAtRest(left: Int = 0, bottom: Int = 1300) {
        val margin = HostUi.dp(activity, 12)
        val x = if (layer.placement.side == DialPadPlacement.Side.LEFT) left + margin else 1800 - margin - pad.width
        assertTrue(pad.isShown)
        assertEquals("left edge", x.toFloat(), pad.translationX)
        assertEquals("bottom edge", (bottom - margin).toFloat(), pad.translationY + pad.height)
        assertEquals(1f, pad.alpha)
    }

    private fun touch(action: Int, x: Float, y: Float) {
        val time = android.os.SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(time, time, action, x, y, 0)
        pad.grip!!.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun durationScale(scale: Float) {
        ReflectionHelpers.callStaticMethod<Unit>(ValueAnimator::class.java, "setDurationScale",
            ReflectionHelpers.ClassParameter.from(Float::class.javaPrimitiveType, scale))
    }

    private fun idle(millis: Long) = repeat((millis / 10).toInt()) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10)) }
}
