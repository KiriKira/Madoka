package com.callagent.host.calls

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flow
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Core-Telecom's isMuted flow cannot be resubscribed: once it is gone, fail safe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CoreTelecomMuteLossTest {
    // The process-wide coordinator remembers ended ids, so each test uses its own call.
    private val callId = "mute-loss-${java.util.UUID.randomUUID()}"

    @After fun tearDown() {
        CallRuntime.coordinator.ended(callId)
        CallRuntime.clearTerminal(callId)
    }

    @Test fun observerFailureIsReportedAsLoss() = runBlocking {
        val lost = mutableListOf<Throwable?>()
        observePlatform({ false }, { lost += it }) { flow<Boolean> { throw IllegalStateException("channel") }.collect {} }
        assertTrue(lost.single() is IllegalStateException)
    }

    @Test fun observerEndingWhileTheCallIsLiveIsAlsoLoss() = runBlocking {
        val lost = mutableListOf<Throwable?>()
        observePlatform({ false }, { lost += it }) { flow { emit(false) }.collect {} }
        assertEquals(listOf<Throwable?>(null), lost)
    }

    @Test fun anInternalCancellationOfTheFlowIsLossNotOwnerCancellation() = runBlocking {
        val lost = mutableListOf<Throwable?>()
        observePlatform({ false }, { lost += it }) { throw CancellationException("scope closed") }
        assertTrue(lost.single() is CancellationException)
        assertTrue(currentCoroutineContext().isActive)
    }

    @Test fun observerEndingBecauseTheCallIsClosingIsNotLoss() = runBlocking {
        val lost = mutableListOf<Throwable?>()
        observePlatform({ true }, { lost += it }) { flow<Boolean> { throw IllegalStateException() }.collect {} }
        observePlatform({ true }, { lost += it }) { flow { emit(true) }.collect {} }
        assertTrue(lost.isEmpty())
    }

    @Test fun ownerCancellationIsNotLoss() = runBlocking {
        val lost = mutableListOf<Throwable?>()
        val started = CompletableDeferred<Unit>()
        val job = launch { observePlatform({ false }, { lost += it }) { started.complete(Unit); awaitCancellation() } }
        started.await()
        job.cancelAndJoin()
        assertTrue(lost.isEmpty())
    }

    @Test fun muteLossWhileRingingStaysPendingUntilActive() {
        ringing()
        assertFalse(CallRuntime.onTelecomMuteLost(callId))
        assertFalse(CallRuntime.snapshot(callId)!!.muted)
        assertTrue(CallRuntime.coordinator.answer(callId))
        assertTrue(CallRuntime.coordinator.connected(callId))
        assertTrue(CallRuntime.onTelecomMuteLost(callId))
        assertTrue(CallRuntime.snapshot(callId)!!.muted)
        assertEquals(CallRuntime.MUTE_SYNC_LOST_STATUS, CallRuntime.currentStatus)
    }

    @Test fun afterFailSafeMuteTheUserMayStillUnmuteInMadoka() {
        ringing()
        CallRuntime.coordinator.answer(callId)
        CallRuntime.coordinator.connected(callId)
        assertTrue(CallRuntime.onTelecomMuteLost(callId))
        assertTrue(CallRuntime.coordinator.setMuted(callId, false))
        assertFalse(CallRuntime.snapshot(callId)!!.muted)
    }

    private fun ringing() {
        val now = System.currentTimeMillis()
        assertTrue(CallRuntime.coordinator.incomingInvite(IncomingInviteIdentity("engine-$callId", callId),
            CallAuthority(callId, "incoming", "ringing", "sim", "+12025550101", now + 60_000), now))
    }
}
