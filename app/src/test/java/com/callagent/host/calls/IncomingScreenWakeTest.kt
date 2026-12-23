package com.callagent.host.calls

import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import java.time.Duration
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPowerManager

/** An incoming call lights the screen even where Android does not open the call by itself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 34])
class IncomingScreenWakeTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val coordinator get() = CallRuntime.coordinator
    private val notifications get() = app.getSystemService(NotificationManager::class.java)

    @Before
    fun setup() {
        endAndForget()
        CallRuntime.adoptContext(app)
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        ShadowPowerManager.reset()
        @Suppress("DEPRECATION")
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(false)
    }

    @After
    fun endAndForget() {
        coordinator.current?.let {
            coordinator.failed(it.callId, "fixture complete")
            coordinator.clearTerminal(it.callId)
        }
        IncomingScreenWake.sync(null)
    }

    @Test
    fun aDarkPhoneLightsUpAndStaysLitWhileItRings() {
        ring("dark")
        IncomingScreenWake.onRinging(app, "dark")
        elapse(IncomingScreenWake.NOTIFICATION_FIRST_MS - 50)
        assertNull("Android's own full-screen call goes first", screenLock())
        elapse(100)
        assertTrue(screenLock()!!.isHeld)
        elapse(40_000)
        CallRuntime.notifyChanged("dark")
        assertTrue("still ringing", screenLock()!!.isHeld)

        assertTrue(coordinator.answer("dark"))
        CallRuntime.notifyChanged("dark")
        assertFalse("answered: the call screen takes over", screenLock()!!.isHeld)
    }

    @Test
    fun aCallThatEndsAtOnceNeverLightsTheScreen() {
        ring("brief")
        IncomingScreenWake.onRinging(app, "brief")
        assertTrue(coordinator.ended("brief"))
        CallRuntime.notifyChanged("brief")
        elapse(5_000)
        assertNull(screenLock())
    }

    @Test
    fun doNotDisturbKeepsTheRoomDark() {
        shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_NOTIFICATION_POLICY)
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        ring("night")
        IncomingScreenWake.onRinging(app, "night")
        elapse(5_000)
        assertNull(screenLock())
    }

    @Test
    fun onlyAnUndisturbedPhoneThatCanShowTheCallIsLit() {
        assertTrue(IncomingScreenWake.allowed(NotificationManager.INTERRUPTION_FILTER_ALL, true))
        assertTrue(IncomingScreenWake.allowed(NotificationManager.INTERRUPTION_FILTER_UNKNOWN, true))
        assertFalse(IncomingScreenWake.allowed(NotificationManager.INTERRUPTION_FILTER_NONE, true))
        assertFalse(IncomingScreenWake.allowed(NotificationManager.INTERRUPTION_FILTER_ALARMS, true))
        assertFalse("nothing would be there to answer", IncomingScreenWake.allowed(NotificationManager.INTERRUPTION_FILTER_ALL, false))
    }

    @Test
    fun theCallServiceStartsItWithTheRingingNotification() {
        ring("service")
        val service = Robolectric.buildService(CallForegroundService::class.java,
            Intent(app, CallForegroundService::class.java).putExtra(CallActionActivity.EXTRA_CALL_ID, "service")).create().startCommand(0, 1)
        try {
            elapse(IncomingScreenWake.NOTIFICATION_FIRST_MS + 50)
            assertTrue(screenLock()!!.isHeld)
        } finally { service.destroy() }
    }

    private fun ring(id: String) {
        val now = System.currentTimeMillis()
        assertTrue(coordinator.incomingInvite(IncomingInviteIdentity("engine-$id", id),
            CallAuthority(id, "incoming", "ringing", "sim-1", "+12025550111", now + 60_000), now))
    }

    private fun elapse(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun screenLock(): PowerManager.WakeLock? =
        ShadowPowerManager.getLatestWakeLock()?.takeIf { shadowOf(it).tag == "host:incoming-screen" }
}
