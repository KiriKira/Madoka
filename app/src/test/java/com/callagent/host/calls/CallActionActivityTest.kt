package com.callagent.host.calls

import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 34])
class CallActionActivityTest {
    private val coordinator get() = CallRuntime.coordinator

    @Before
    fun setup() {
        resetCall()
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }

    @After
    fun resetCall() {
        coordinator.current?.let {
            coordinator.failed(it.callId, "fixture complete")
            coordinator.clearTerminal(it.callId)
        }
    }

    @Test
    fun pendingScreenFollowsAuthorizationEvenBeforeActivityCreation() {
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550101"))
        assertTrue(coordinator.outboundAuthorized("fixture-authorized", System.currentTimeMillis() + 60000, System.currentTimeMillis()))
        val intent = Intent(RuntimeEnvironment.getApplication(), CallActionActivity::class.java)
            .putExtra(CallActionActivity.EXTRA_CALL_ID, "pending")
            .putExtra(CallActionActivity.EXTRA_PENDING_SIM, "sim-1")
            .putExtra(CallActionActivity.EXTRA_PENDING_NUMBER, "+12025550101")
        val controller = Robolectric.buildActivity(CallActionActivity::class.java, intent).setup()
        try {
            val views = descendants(controller.get().findViewById(android.R.id.content)).toList()
            assertTrue(views.filterIsInstance<TextView>().any { it.text.toString() == "正在呼叫…" })
            assertTrue(views.filterIsInstance<MaterialButton>().any { it.contentDescription?.toString() == "挂断" })
            controller.recreate()
            assertEquals(CallPhase.REGISTERING, coordinator.current?.phase)
        } finally { controller.pause().stop().destroy() }
    }

    @Test
    fun keypadStateSurvivesRecreationAndBackDoesNotEndCall() {
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550102"))
        assertTrue(coordinator.outboundAuthorized("fixture-active", System.currentTimeMillis() + 60000, System.currentTimeMillis()))
        assertTrue(coordinator.registrationReady("fixture-active"))
        assertTrue(coordinator.connected("fixture-active"))
        val intent = Intent(RuntimeEnvironment.getApplication(), CallActionActivity::class.java)
            .putExtra(CallActionActivity.EXTRA_CALL_ID, "fixture-active")
        val controller = Robolectric.buildActivity(CallActionActivity::class.java, intent).setup()
        try {
            val activity = controller.get()
            descendants(activity.findViewById(android.R.id.content)).filterIsInstance<MaterialButton>()
                .first { it.contentDescription?.toString() == "键盘" }.performClick()
            descendants(activity.findViewById(android.R.id.content)).filterIsInstance<MaterialButton>()
                .first { it.contentDescription?.toString() == "发送按键 5" }.performClick()
            controller.recreate()
            val views = descendants(controller.get().findViewById(android.R.id.content)).toList()
            assertTrue(views.any { it.contentDescription?.toString() == "已发送的按键 5" })
            views.filterIsInstance<MaterialButton>().first { it.contentDescription?.toString() == "返回" }.performClick()
            assertTrue(controller.get().isFinishing)
            assertEquals(CallPhase.ACTIVE, coordinator.current?.phase)
        } finally { controller.pause().stop().destroy() }
    }

    @Test
    fun openingIncomingScreenNeverAnswersOrRequestsMicrophone() {
        val now = System.currentTimeMillis()
        assertTrue(coordinator.incomingInvite(IncomingInviteIdentity("fixture-engine", "fixture-incoming"),
            CallAuthority("fixture-incoming", "incoming", "ringing", "sim-2", "+12025550103", now + 60000), now))
        val intent = Intent(RuntimeEnvironment.getApplication(), CallActionActivity::class.java)
            .putExtra(CallActionActivity.EXTRA_CALL_ID, "fixture-incoming")
        val controller = Robolectric.buildActivity(CallActionActivity::class.java, intent).setup()
        try {
            val views = descendants(controller.get().findViewById(android.R.id.content)).toList()
            assertTrue(views.filterIsInstance<MaterialButton>().any { it.contentDescription?.toString() == "接听" })
            assertTrue(views.filterIsInstance<MaterialButton>().any { it.contentDescription?.toString() == "拒接" })
            assertEquals(CallPhase.INCOMING_RINGING, coordinator.current?.phase)
            assertNull(Shadows.shadowOf(controller.get()).lastRequestedPermission)
        } finally { controller.pause().stop().destroy() }
    }

    @Test
    fun endedNoticeStillReachesTheVisibleScreenAfterTheServiceStops() {
        val now = System.currentTimeMillis()
        assertTrue(coordinator.incomingInvite(IncomingInviteIdentity("fixture-engine", "fixture-notice"),
            CallAuthority("fixture-notice", "incoming", "ringing", "sim-2", "+120****0104", now + 60000), now))
        val intent = Intent(RuntimeEnvironment.getApplication(), CallActionActivity::class.java)
            .putExtra(CallActionActivity.EXTRA_CALL_ID, "fixture-notice")
        val controller = Robolectric.buildActivity(CallActionActivity::class.java, intent).setup()
        try {
            assertTrue(coordinator.ended("fixture-notice"))
            // No service is attached here: the decline confirmation arrives after call control stopped,
            // and the screen the user is looking at still has to show the final text.
            CallRuntime.updateEndedNotice("fixture-notice", "已拒接，正在等待网关让其他主机停止响铃…")
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(visibleTexts(controller.get()).contains("已拒接，正在等待网关让其他主机停止响铃…"))
            CallRuntime.updateEndedNotice("fixture-notice", "已拒接，所有主机已停止响铃。")
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(visibleTexts(controller.get()).contains("已拒接，所有主机已停止响铃。"))
        } finally { controller.pause().stop().destroy() }
    }

    @Test
    fun updatesKeepTheButtonsUnderTheFinger() {
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550105"))
        assertTrue(coordinator.outboundAuthorized("fixture-updates", System.currentTimeMillis() + 60000, System.currentTimeMillis()))
        assertTrue(coordinator.registrationReady("fixture-updates"))
        val intent = Intent(RuntimeEnvironment.getApplication(), CallActionActivity::class.java)
            .putExtra(CallActionActivity.EXTRA_CALL_ID, "fixture-updates")
        val controller = Robolectric.buildActivity(CallActionActivity::class.java, intent).setup()
        try {
            fun hangUp() = descendants(controller.get().findViewById(android.R.id.content)).filterIsInstance<MaterialButton>()
                .first { it.contentDescription?.toString() == "挂断" }
            val before = hangUp()
            assertFalse("nothing to mute yet", descendants(controller.get().findViewById(android.R.id.content))
                .any { it.contentDescription?.toString() == "静音" })
            assertTrue(coordinator.connected("fixture-updates", System.nanoTime() - 65_000_000_000L))
            controller.pause().resume()
            shadowOf(Looper.getMainLooper()).idle()
            assertSame("the same button before and after the call connects", before, hangUp())
            assertTrue("the time talked is counted from the connection: ${visibleTexts(controller.get())}",
                visibleTexts(controller.get()).any { it.startsWith("01:0") })
            assertTrue(descendants(controller.get().findViewById(android.R.id.content)).any { it.contentDescription?.toString() == "静音" })
        } finally { controller.pause().stop().destroy() }
    }

    @Test
    fun aSecondCallDoesNotShowTheTimeOfTheFirst() {
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550106"))
        assertTrue(coordinator.outboundAuthorized("fixture-first", System.currentTimeMillis() + 60000, System.currentTimeMillis()))
        assertTrue(coordinator.registrationReady("fixture-first"))
        assertTrue(coordinator.connected("fixture-first", System.nanoTime() - 65_000_000_000L))
        fun show(call: String) = Intent(RuntimeEnvironment.getApplication(), CallActionActivity::class.java)
            .putExtra(CallActionActivity.EXTRA_CALL_ID, call)
        val controller = Robolectric.buildActivity(CallActionActivity::class.java, show("fixture-first")).setup()
        try {
            assertTrue(coordinator.ended("fixture-first"))
            controller.pause().resume()
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue("how long it was stays readable", visibleTexts(controller.get()).any { it.startsWith("01:0") })
            assertTrue(coordinator.clearTerminal("fixture-first"))
            val now = System.currentTimeMillis()
            assertTrue(coordinator.incomingInvite(IncomingInviteIdentity("fixture-engine", "fixture-second"),
                CallAuthority("fixture-second", "incoming", "ringing", "sim-2", "+12025550107", now + 60000), now))
            controller.newIntent(show("fixture-second"))
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(visibleTexts(controller.get()).contains("+12025550107"))
            assertFalse(visibleTexts(controller.get()).any { it.startsWith("01:0") })
        } finally { controller.pause().stop().destroy() }
    }

    @Test
    fun callTimeReadsLikeAClock() {
        assertEquals("00:00", com.callagent.host.ui.CallScreenView.elapsed(-5L))
        assertEquals("04:09", com.callagent.host.ui.CallScreenView.elapsed(249_999L))
        assertEquals("1:00:01", com.callagent.host.ui.CallScreenView.elapsed(3_601_000L))
    }

    private fun visibleTexts(activity: CallActionActivity): List<String> =
        descendants(activity.findViewById(android.R.id.content)).filterIsInstance<TextView>().map { it.text.toString() }.toList()

    /** What is on the screen; the buttons of other phases exist but are hidden. */
    private fun descendants(view: View): Sequence<View> = sequence {
        if (view.visibility != View.VISIBLE) return@sequence
        yield(view)
        if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(descendants(view.getChildAt(index)))
    }
}
