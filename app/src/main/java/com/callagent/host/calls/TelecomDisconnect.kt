package com.callagent.host.calls

import android.telecom.DisconnectCause
import android.util.Log
import androidx.core.telecom.CallControlResult
import androidx.core.telecom.CallControlScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** Closing before registration waits for the actual control; it never cancels addCall. */
internal suspend fun disconnectTelecom(
    ready: Deferred<CallControlScope>,
    cause: Int,
    alreadyClosed: () -> Boolean
) {
    val control = withTimeout(6000) { ready.await() }
    var result = withTimeout(4500) { control.disconnect(DisconnectCause(CoreTelecomAdapter.disconnectCause(cause))) }
    if (result is CallControlResult.Error && !alreadyClosed()) {
        result = withTimeout(4500) { control.disconnect(DisconnectCause(DisconnectCause.LOCAL)) }
    }
    check(result is CallControlResult.Success || alreadyClosed()) { "Telecom disconnect rejected" }
}

/** Upper bound on keeping a call's foreground service after an unconfirmed disconnect. */
internal const val UNCONFIRMED_RELEASE_CAP_MS = 30_000L

/**
 * Disconnects the platform call and returns once the call's foreground service and notification
 * may be released. Media is not held here: callers close the engine independently.
 *
 * A rejected, timed-out or unknown disconnect may leave the platform call alive. Releasing the
 * foreground service then would leave a live platform call with no visible owner, so the release
 * waits until addCall really returns ([closed]), up to [capMillis]. Returns false only when the
 * cap released it.
 */
internal suspend fun disconnectThenRelease(
    ready: Deferred<CallControlScope>,
    cause: Int,
    closed: Deferred<Unit>,
    capMillis: Long = UNCONFIRMED_RELEASE_CAP_MS,
): Boolean {
    try {
        disconnectTelecom(ready, cause) { closed.isCompleted }
        return true
    } catch (failure: Exception) {
        // An internal timeout is a failed disconnect; cancellation of the caller is not.
        if (failure is CancellationException && !currentCoroutineContext().isActive) throw failure
        runCatching { Log.e("CoreTelecom", "disconnect unconfirmed: ${failure.javaClass.simpleName}") }
    }
    return withTimeoutOrNull(capMillis) { closed.await() } != null
}

/**
 * Runs one Core-Telecom state observer. Its flows are single-use channels that cannot be
 * resubscribed, so a failure, or an end of the flow while the call is not closing, means the
 * state is lost for the rest of the call: [onLost] gets the failure, or null for a plain end.
 * Cancellation by the owner (the call closed) is not a loss.
 */
internal suspend fun observePlatform(
    isClosing: () -> Boolean,
    onLost: (Throwable?) -> Unit,
    action: suspend () -> Unit,
) {
    val failure = try {
        action()
        null
    } catch (failure: Exception) {
        if (failure is CancellationException && !currentCoroutineContext().isActive) throw failure
        failure
    }
    if (!isClosing()) onLost(failure)
}
