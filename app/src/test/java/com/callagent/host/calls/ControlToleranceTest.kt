package com.callagent.host.calls

import org.junit.Assert.assertEquals
import org.junit.Test

class ControlToleranceTest {
    /** The same 30 s [NetworkRecoveryPolicy] grants a lost network: the shorter of the two is what a call gets. */
    @Test fun aConnectedCallOutlivesSilentControlAsLongAsALostNetwork() {
        assertEquals(30_000_000_000L, RtcCallEngine.controlTolerance(connected = true))
        assertEquals(15_000_000_000L, RtcCallEngine.controlTolerance(connected = false))
        val policy = NetworkRecoveryPolicy()
        val window = policy.networkLost("call", 0L)!!
        assertEquals(RtcCallEngine.controlTolerance(true), window.deadlineElapsedMillis * 1_000_000L)
    }
}
