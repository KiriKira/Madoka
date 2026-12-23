package com.callagent.host.calls

import com.callagent.host.data.ApiFailure
import com.callagent.host.data.CallingNotReady
import com.callagent.host.data.SessionChanged
import com.callagent.host.data.SessionNeedsPairing
import java.io.IOException

/**
 * After a change of network the server is asked whether the call still stands.
 * That request is the first over a route that may not carry anything yet, so
 * only an answer decides the call: silence, a 5xx or a rate limit is asked
 * again, as long as the media session itself outlasts a lost network.
 */
internal object CallAuthorityRetry {
    const val WINDOW_MILLIS = 30_000L
    /** One request may not take the whole window with it: a new route often fails by hanging. */
    const val REQUEST_MILLIS = 5_000L

    /** How long to wait before asking again, or null when [failure] settles it. */
    fun delayMillis(failure: Exception, attempt: Int, elapsedMillis: Long): Long? =
        if (!passing(failure) || elapsedMillis >= WINDOW_MILLIS) null else 250L shl attempt.coerceIn(0, 3)

    private fun passing(failure: Exception): Boolean = when (failure) {
        is ApiFailure -> failure.httpStatus >= 500 || failure.httpStatus == 429 || failure.httpStatus == 408
        is SessionNeedsPairing, is SessionChanged, is CallingNotReady -> false
        else -> failure is IOException
    }
}
