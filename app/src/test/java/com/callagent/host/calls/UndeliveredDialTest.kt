package com.callagent.host.calls

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * A dial queued on a call service that is then destroyed never reaches the
 * server. Its call screen used to wait forever, and every later dial was
 * refused with "无法启动呼叫。" because the pending call still looked live.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], shadows = [StartupTelecomShadow::class])
class UndeliveredDialTest {
    private val coordinator get() = CallRuntime.coordinator

    @After fun clear() {
        coordinator.current?.let {
            coordinator.failed(it.callId, "fixture complete")
            coordinator.clearTerminal(it.callId)
        }
    }

    @Test fun destroyedServiceFailsTheDialItNeverBegan() {
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550101"))
        destroyWithQueuedDial()
        assertEquals(CallPhase.FAILED, coordinator.current?.phase)
        assertTrue("the next dial is accepted", coordinator.beginOutbound("sim-1", "+12025550102"))
    }

    @Test fun hangupDroppedWithTheDialStillEndsTheCall() {
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550101"))
        assertTrue(coordinator.disconnect("pending"))
        destroyWithQueuedDial()
        assertEquals(CallPhase.ENDED, coordinator.current?.phase)
        assertTrue("the next dial is accepted", coordinator.beginOutbound("sim-1", "+12025550102"))
    }

    @Test fun serviceWithoutQueuedDialLeavesTheCallAlone() {
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550101"))
        val controller = startService()
        controller.destroy()
        assertEquals("another instance may own it", CallPhase.AUTHORIZING_OUTBOUND, coordinator.current?.phase)
    }

    @Test fun refusedDialSaysWhy() {
        assertEquals("上一通电话仍在结束中，请稍候再拨。", CallRuntime.dialBlockedMessage(CallPhase.DISCONNECTING))
        assertEquals("上一次拨号仍在准备中，请稍候或先挂断。", CallRuntime.dialBlockedMessage(CallPhase.AUTHORIZING_OUTBOUND))
        assertEquals("已有通话正在进行。", CallRuntime.dialBlockedMessage(CallPhase.ACTIVE))
    }

    private fun destroyWithQueuedDial() {
        val controller = startService()
        val queued = HostCallService::class.java.getDeclaredField("queuedOutboundStarts")
            .apply { isAccessible = true }.get(controller.get()) as AtomicInteger
        queued.set(1)
        controller.destroy()
    }

    private fun startService() = Robolectric.buildService(HostCallService::class.java).create().also {
        assertTrue(StartupTelecomShadow.returned.await(5, TimeUnit.SECONDS))
    }

    init {
        StartupTelecomShadow.release = CountDownLatch(0)
        StartupTelecomShadow.returned = CountDownLatch(1)
    }
}
