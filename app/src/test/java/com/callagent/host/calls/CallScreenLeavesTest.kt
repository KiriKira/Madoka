package com.callagent.host.calls

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import java.time.Duration
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowActivity
import org.robolectric.shadows.ShadowChoreographer

/** After the call the screen closes by itself and Madoka goes to the background. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 34], shadows = [CallScreenLeavesTest.TaskRecorder::class])
class CallScreenLeavesTest {
    /** Robolectric accepts the request but keeps no record of it. */
    @Implements(Activity::class)
    class TaskRecorder : ShadowActivity() {
        var sentToBack = false
            private set

        @Implementation
        override fun moveTaskToBack(nonRoot: Boolean): Boolean {
            sentToBack = true
            return super.moveTaskToBack(nonRoot)
        }
    }

    init {
        // Unpaused, every animation frame pushes the clock ahead, and the countdown with it.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(FRAME_MS))
    }

    private val app get() = RuntimeEnvironment.getApplication()
    private val coordinator get() = CallRuntime.coordinator

    @Before
    fun setup() {
        endAndForget()
        CallRuntime.adoptContext(app)
        CallRuntime.setAppVisible(app, false)
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }

    @After
    fun endAndForget() {
        CallRuntime.setAppVisible(app, false)
        coordinator.current?.let {
            coordinator.failed(it.callId, "fixture complete")
            coordinator.clearTerminal(it.callId)
        }
    }

    @Test
    fun hangingUpShowsTheResultForAMomentThenMadokaGoesToTheBackground() = withCall("hang-up") { controller ->
        val activity = controller.get()
        elapse(8_000)
        assertStays("a call that goes on stays on the screen", activity)
        assertTrue(activity.keepsScreenOn)

        button(activity, "挂断").performClick()
        elapse(5_000)
        assertStays("the hang-up is still on its way", activity)

        end("hang-up")
        assertTrue(texts(activity).contains("通话已结束"))
        assertFalse("a finished call does not keep the screen lit", activity.keepsScreenOn)
        elapse(1_000)
        assertStays("the result can be read", activity)
        elapse(300)
        assertLeft(activity)
    }

    @Test
    fun theOtherSideHangingUpLeavesToo() = withCall("remote-end") { controller ->
        end("remote-end")
        elapse(1_300)
        assertLeft(controller.get())
    }

    @Test
    fun whyACallDidNotConnectStaysLongerAndLaterNewsGetsItsOwnTime() = withCall("notice") { controller ->
        val activity = controller.get()
        val waiting = "已拒接，正在等待网关让其他主机停止响铃…"
        end("notice", waiting)
        elapse(CallActionActivity.lingerMillis(waiting) - 100)
        assertStays("the notice takes longer to read than the plain result", activity)
        val final = "已拒接，所有主机已停止响铃。"
        CallRuntime.updateEndedNotice("notice", final)
        elapse(CallActionActivity.lingerMillis(final) - 100)
        assertTrue(texts(activity).contains(final))
        assertStays("the final text is not cut short", activity)
        elapse(200)
        assertLeft(activity)
    }

    @Test
    fun theLongestNoticeStillLetsGo() {
        assertEquals(1_200L, CallActionActivity.lingerMillis(""))
        assertEquals(6_000L, CallActionActivity.lingerMillis("字".repeat(180)))
    }

    @Test
    fun theCloseButtonDoesNotWait() = withCall("close") { controller ->
        end("close")
        button(controller.get(), "关闭").performClick()
        assertLeft(controller.get())
    }

    @Test
    fun aFailedCallWaitsForTheUserAndClosesBackToMadoka() = withCall("failed") { controller ->
        val activity = controller.get()
        assertTrue(coordinator.failed("failed", "no media"))
        notifyChanged("failed")
        elapse(8_000)
        assertStays("the reason must be readable, and the number at hand to try again", activity)
        assertFalse(activity.keepsScreenOn)
        button(activity, "关闭").performClick()
        assertTrue(activity.isFinishing)
        assertFalse("back to the page the call was started from", activity.sentToBack)
    }

    @Test
    fun aCallThatEndsOutOfSightLeavesNothingBehind() = withCall("screen-off") { controller ->
        controller.pause().stop()
        end("screen-off")
        assertLeft(controller.get())
    }

    @Test
    fun aCallThatEndsBehindAnotherMadokaPageLeavesThatPageAlone() = withCall("behind-page") { controller ->
        controller.pause().stop()
        CallRuntime.setAppVisible(app, true)
        end("behind-page")
        assertTrue(controller.get().isFinishing)
        assertFalse("the user is reading another Madoka page", controller.get().sentToBack)
    }

    @Test
    fun turningTheScreenOffDuringTheCountdownDoesNotKeepTheOldCall() = withCall("countdown-off") { controller ->
        end("countdown-off")
        controller.pause().stop()
        assertLeft(controller.get())
    }

    @Test
    fun openingMadokaAfterAnUnseenEndDoesNotThrowTheUserOut() = withCall("unseen") { controller ->
        controller.pause().stop()
        // Android may hold the update back from an app in the background.
        assertTrue(coordinator.ended("unseen"))
        controller.restart().start()
        assertTrue("the old call steps aside", controller.get().isFinishing)
        elapse(8_000)
        assertFalse("and Madoka stays open", controller.get().sentToBack)
    }

    @Test
    fun aScreenRestoredWithoutItsCallStepsAside() = withCall("restored") { controller ->
        val saved = Bundle()
        controller.pause().stop().saveInstanceState(saved).destroy()
        // Android stopped the process meanwhile; the call went with it.
        assertTrue(coordinator.ended("restored"))
        assertTrue(coordinator.clearTerminal("restored"))
        val restored = Robolectric.buildActivity(CallActionActivity::class.java, intent("restored")).create(saved).start()
        try {
            assertTrue(restored.get().isFinishing)
            assertFalse("the user opened Madoka, so it stays", restored.get().sentToBack)
        } finally { restored.stop().destroy() }
    }

    @Test
    fun foldingDuringTheCountdownStillEndsInTheBackground() = withCall("folded") { controller ->
        end("folded")
        elapse(600)
        recreate(controller)
        assertStays("a new window, the same result", controller.get())
        elapse(1_300)
        assertLeft(controller.get())
    }

    @Test
    fun aNewCallTakesTheScreenOver() = withCall("first") { controller ->
        end("first")
        elapse(600)
        assertTrue(coordinator.clearTerminal("first"))
        ring("second")
        controller.newIntent(intent("second"))
        elapse(8_000)
        assertStays("the countdown of the first call must not close the second", controller.get())
        assertTrue(controller.get().keepsScreenOn)
    }

    private fun withCall(id: String, block: (ActivityController<CallActionActivity>) -> Unit) {
        ring(id)
        assertTrue(coordinator.answer(id))
        assertTrue(coordinator.connected(id))
        val controller = Robolectric.buildActivity(CallActionActivity::class.java, intent(id)).setup()
        try { block(controller) } finally { runCatching { controller.destroy() } }
    }

    /** Robolectric needs running frames to put the new window up. */
    private fun recreate(controller: ActivityController<CallActionActivity>) {
        ShadowChoreographer.setPaused(false)
        controller.recreate()
        ShadowChoreographer.setPaused(true)
    }

    private fun ring(id: String) {
        val now = System.currentTimeMillis()
        assertTrue(coordinator.incomingInvite(IncomingInviteIdentity("engine-$id", id),
            CallAuthority(id, "incoming", "ringing", "sim-1", "+12025550110", now + 60_000), now))
    }

    private fun intent(id: String) = Intent(app, CallActionActivity::class.java).putExtra(CallActionActivity.EXTRA_CALL_ID, id)

    private fun end(id: String, notice: String? = null) {
        assertTrue(coordinator.ended(id, notice))
        notifyChanged(id)
    }

    private fun notifyChanged(id: String) {
        CallRuntime.notifyChanged(id)
        elapse(20)
    }

    /** Frame by frame, as on a phone: a frame that is due holds back everything behind it. */
    private fun elapse(millis: Long) = repeat((millis / FRAME_MS).toInt()) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
    }

    private fun assertStays(why: String, activity: CallActionActivity) {
        assertFalse(why, activity.isFinishing)
        assertFalse(why, activity.sentToBack)
    }

    private fun assertLeft(activity: CallActionActivity) {
        assertTrue("the call screen is gone", activity.isFinishing)
        assertTrue("Madoka went to the background", activity.sentToBack)
    }

    private val CallActionActivity.sentToBack: Boolean get() = (shadowOf(this) as TaskRecorder).sentToBack

    private val CallActionActivity.keepsScreenOn: Boolean
        get() = window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0

    private fun button(activity: Activity, label: String): MaterialButton =
        shown(activity.findViewById(android.R.id.content)).filterIsInstance<MaterialButton>()
            .first { it.contentDescription?.toString() == label || it.text.toString() == label }

    private fun texts(activity: Activity): List<String> =
        shown(activity.findViewById(android.R.id.content)).filterIsInstance<TextView>().map { it.text.toString() }.toList()

    private fun shown(view: View): Sequence<View> = sequence {
        if (view.visibility != View.VISIBLE) return@sequence
        yield(view)
        if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(shown(view.getChildAt(index)))
    }

    private companion object { const val FRAME_MS = 10L }
}
