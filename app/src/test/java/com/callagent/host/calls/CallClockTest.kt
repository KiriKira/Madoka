package com.callagent.host.calls

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CallClockTest {
    // The node granted a 30 s dial at 23:29:02.3 by its clock; this phone's
    // clock read 23:29:33.8, 31.5 s ahead.
    private val nodeExpiry = "2026-12-05T23:29:32.311Z"
    private val phoneSentAt = Instant.parse("2026-12-05T23:29:33.800Z").toEpochMilli()

    @Test fun aGrantIsTimedFromWhenThisPhoneAsked() {
        val expiry = CallClock.localExpiry(30_000L, nodeExpiry, phoneSentAt)!!
        assertEquals(phoneSentAt + 30_000L, expiry)
        val coordinator = CallSessionCoordinator()
        assertTrue(coordinator.beginOutbound("sim-1", "+12025550101"))
        assertTrue("a phone ahead of the node keeps its dial",
            coordinator.outboundAuthorized("call-1", expiry, phoneSentAt + 200L))
    }

    @Test fun skewIsReportedFromBothClocks() {
        assertEquals(31_489L, CallClock.skewMillis(30_000L, nodeExpiry, phoneSentAt))
        assertNull("no remaining_ms: no estimate", CallClock.skewMillis(null, nodeExpiry, phoneSentAt))
    }

    @Test fun anOlderNodeWithoutRemainingFallsBackToItsExpiry() {
        assertEquals(Instant.parse(nodeExpiry).toEpochMilli(), CallClock.localExpiry(null, nodeExpiry, phoneSentAt))
        assertNull(CallClock.localExpiry(null, "not a time", phoneSentAt))
    }

    @Test fun remainingIsReadOnlyWhenPresent() {
        assertEquals(1200L, CallClock.remainingOf(JSONObject().put("remaining_ms", 1200)))
        assertNull(CallClock.remainingOf(JSONObject()))
        assertNull(CallClock.remainingOf(JSONObject().put("remaining_ms", JSONObject.NULL)))
        assertNull(CallClock.remainingOf(JSONObject().put("remaining_ms", -5)))
    }
}
