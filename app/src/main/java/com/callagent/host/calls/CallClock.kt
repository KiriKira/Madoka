package com.callagent.host.calls

import java.time.Instant

/**
 * Call deadlines on this phone's clock.
 *
 * A node's expires_at is a time on the node's clock. A phone whose clock runs
 * ahead of the node by more than a call's window (30 s for a dial, 25 s for
 * ringing) saw every call as already expired: a dial was cancelled the moment
 * it was granted, with no error and the call screen left waiting. Nodes also
 * send remaining_ms, measured on their own clock; counted from when this phone
 * sent the request, it needs no shared clock and errs on the early side.
 */
internal object CallClock {
    fun localExpiry(remainingMs: Long?, expiresAt: String?, requestStartedAtMillis: Long): Long? =
        remainingMs?.takeIf { it >= 0L }?.let { requestStartedAtMillis + it } ?: parse(expiresAt)

    /** How far this phone's clock runs ahead of the node's (negative: behind), when both are known. */
    fun skewMillis(remainingMs: Long?, expiresAt: String?, requestStartedAtMillis: Long): Long? {
        val local = remainingMs?.takeIf { it >= 0L }?.let { requestStartedAtMillis + it } ?: return null
        val remote = parse(expiresAt) ?: return null
        return local - remote
    }

    fun parse(value: String?): Long? = value?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

    fun remainingOf(json: org.json.JSONObject): Long? =
        if (json.has("remaining_ms") && !json.isNull("remaining_ms")) json.optLong("remaining_ms", -1L).takeIf { it >= 0L } else null
}
