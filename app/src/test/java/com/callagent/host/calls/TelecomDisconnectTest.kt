package com.callagent.host.calls

import android.os.ParcelUuid
import android.telecom.DisconnectCause
import androidx.core.telecom.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.coroutines.EmptyCoroutineContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class TelecomDisconnectTest {
    private class Control : CallControlScope {
        override val coroutineContext = EmptyCoroutineContext
        val invoked = CompletableDeferred<Unit>()
        val result = CompletableDeferred<Unit>()
        val causes = mutableListOf<Int>()
        var reply: CallControlResult = CallControlResult.Success()
        override fun getCallId() = ParcelUuid(java.util.UUID.randomUUID())
        override suspend fun setActive() = CallControlResult.Success()
        override suspend fun setInactive() = CallControlResult.Success()
        override suspend fun answer(callType: Int) = CallControlResult.Success()
        override suspend fun disconnect(disconnectCause: DisconnectCause): CallControlResult {
            causes.add(disconnectCause.code)
            invoked.complete(Unit)
            result.await()
            return reply
        }
        override suspend fun requestEndpointChange(endpoint: CallEndpointCompat) = CallControlResult.Success()
        override val currentCallEndpoint = emptyFlow<CallEndpointCompat>()
        override val availableEndpoints = emptyFlow<List<CallEndpointCompat>>()
        override val isMuted = emptyFlow<Boolean>()
    }
    @Test fun earlyHangupWaitsForRegistrationAndDisconnectResultBeforeTeardown() = runBlocking {
        val ready = CompletableDeferred<CallControlScope>()
        val control = Control()
        var stopped = false
        val close = launch(start = CoroutineStart.UNDISPATCHED) {
            disconnectTelecom(ready, DisconnectCause.ERROR) { false }
            stopped = true
        }
        assertFalse(stopped)
        assertFalse(ready.isCancelled)
        ready.complete(control)
        control.invoked.await()
        assertFalse("service must stay until platform result", stopped)
        assertEquals(listOf(DisconnectCause.LOCAL), control.causes)
        control.result.complete(Unit)
        close.join()
        assertTrue(stopped)
        assertFalse(ready.isCancelled)
    }
    @Test fun failedRegistrationCompletesTeardownWithoutCancellingItsOwner() = runBlocking {
        val ready = CompletableDeferred<CallControlScope>()
        ready.completeExceptionally(IllegalStateException("registration denied"))
        val result = runCatching { disconnectTelecom(ready, DisconnectCause.LOCAL) { false } }
        assertTrue(result.isFailure)
        assertTrue(currentCoroutineContext().isActive)
    }

    private fun rejecting() = Control().apply { reply = CallControlResult.Error(CallException.ERROR_UNKNOWN); result.complete(Unit) }

    @Test fun confirmedDisconnectReleasesWithoutWaitingForAddCallToReturn() = runBlocking {
        val control = Control().apply { result.complete(Unit) }
        val closed = CompletableDeferred<Unit>()
        assertTrue(disconnectThenRelease(CompletableDeferred<CallControlScope>(control), DisconnectCause.LOCAL, closed))
        assertFalse(closed.isCompleted)
    }

    @Test fun rejectedDisconnectKeepsForegroundUntilPlatformCallReallyCloses() = runBlocking {
        val control = rejecting()
        val closed = CompletableDeferred<Unit>()
        var released: Boolean? = null
        val release = launch { released = disconnectThenRelease(CompletableDeferred<CallControlScope>(control), DisconnectCause.REMOTE, closed, 5000) }
        delay(200)
        // Both the mapped cause and the LOCAL retry were rejected; the platform call may be alive.
        assertEquals(listOf(DisconnectCause.REMOTE, DisconnectCause.LOCAL), control.causes)
        assertNull("service and notification must outlive an unconfirmed disconnect", released)
        closed.complete(Unit)
        release.join()
        assertEquals(true, released)
    }

    @Test fun unconfirmedDisconnectIsReleasedByTheCapIfAddCallNeverReturns() = runBlocking {
        val closed = CompletableDeferred<Unit>()
        assertFalse(disconnectThenRelease(CompletableDeferred<CallControlScope>(rejecting()), DisconnectCause.LOCAL, closed, 100))
        assertTrue(currentCoroutineContext().isActive)
    }

    @Test fun disconnectThatNeverAnswersIsTreatedAsUnconfirmed() = runBlocking {
        val control = Control() // never completes its result: withTimeout(4500) fires inside
        val closed = CompletableDeferred<Unit>()
        var released: Boolean? = null
        val release = launch { released = disconnectThenRelease(CompletableDeferred<CallControlScope>(control), DisconnectCause.LOCAL, closed, 30_000) }
        delay(5200)
        assertNull("a timed-out disconnect must not release the foreground service", released)
        closed.complete(Unit)
        release.join()
        assertEquals(true, released)
    }
}
