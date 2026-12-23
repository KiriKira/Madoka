package com.callagent.host.calls

import android.app.Notification
import android.app.NotificationManager
import com.callagent.host.MainActivity
import com.callagent.host.data.RemoteCall
import com.callagent.host.notify.HostNotificationChannels
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The call screen closes by itself, so a call nobody took leaves a notification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 34])
class MissedCallTest {
    private val ringing = CallSession("missed-1", CallDirection.INCOMING, "sim-1", "+12025550112", CallPhase.INCOMING_RINGING, 0L)

    private fun record(state: String = "ended", reason: String? = "caller_hangup", answeredAt: String? = null) = RemoteCall(
        callId = "missed-1", gatewayId = "gateway", clientId = "phone", simId = "sim-1", mappingRevision = 1, direction = "incoming",
        state = state, stateRevision = 3, from = "+12025550112", to = null, createdAt = "2026-12-23T00:00:00Z", expiresAt = null,
        answeredAt = answeredAt, reason = reason)

    @Test
    fun onlyACallThatRangHereForNothingIsMissed() {
        assertTrue(HostCallService.missed(ringing, record()))
        assertTrue("the server cannot be asked, but this phone rang", HostCallService.missed(ringing, null))
        assertFalse(HostCallService.missed(ringing, record(reason = "answered_elsewhere")))
        assertFalse(HostCallService.missed(ringing, record(answeredAt = "2026-12-23T00:00:05Z")))
        assertFalse(HostCallService.missed(ringing, record(reason = "declined")))
        assertFalse("receiving was switched off here; the others still ring", HostCallService.missed(ringing, record(state = "ringing", reason = null)))
        assertFalse("the user declined or hung up", HostCallService.missed(ringing.copy(phase = CallPhase.DISCONNECTING), record()))
        assertFalse(HostCallService.missed(ringing.copy(phase = CallPhase.ACTIVE), record()))
        assertFalse(HostCallService.missed(ringing.copy(direction = CallDirection.OUTGOING), record()))
    }

    @Test
    fun eachMissedCallKeepsItsOwnQuietNotification() {
        val app = RuntimeEnvironment.getApplication()
        val manager = app.getSystemService(NotificationManager::class.java)
        CallNotificationManager.showMissed(app, ringing)
        CallNotificationManager.showMissed(app, ringing.copy(callId = "missed-2", remoteNumber = null))
        CallNotificationManager.cancel(app)

        val posted = shadowOf(manager).getNotification("missed-1", CallNotificationManager.MISSED_NOTIFICATION_ID)
        assertEquals("+12025550112", posted.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertTrue(posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString().startsWith("未接来电"))
        assertEquals("the lock screen does not name the caller", "未接来电",
            posted.publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(MainActivity::class.java.name, shadowOf(posted.contentIntent).savedIntent.component?.className)
        assertNotNull(shadowOf(manager).getNotification("missed-2", CallNotificationManager.MISSED_NOTIFICATION_ID))
        val channel = manager.getNotificationChannel(HostNotificationChannels.MISSED_CALLS)
        assertNull("the phone has rung already", channel.sound)
    }
}
