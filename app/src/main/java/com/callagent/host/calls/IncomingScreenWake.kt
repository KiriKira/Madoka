package com.callagent.host.calls

import android.app.NotificationManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.callagent.host.data.HostRunLog

/**
 * Lights the screen for an incoming call and keeps it lit until the call is
 * answered, declined or gone.
 *
 * Android normally does this itself: the ringing notification's full-screen
 * intent opens [CallActionActivity] on a dark or locked phone. It does not when
 * the user or the phone maker withholds full-screen intents, and then the phone
 * rings in the dark. So the notification gets its moment first (lighting the
 * screen before Android has looked would turn the full-screen call into a mere
 * heads-up), and whatever is still dark after it is lit here.
 */
internal object IncomingScreenWake {
    private val handler = Handler(Looper.getMainLooper())
    private var ringing: String? = null
    private var waiting: Runnable? = null
    private var lock: PowerManager.WakeLock? = null

    /** The ringing notification of [callId] has just been posted. */
    @Synchronized
    fun onRinging(context: Context, callId: String) {
        if (ringing == callId) return
        release()
        ringing = callId
        val app = context.applicationContext
        waiting = Runnable { light(app, callId) }.also { handler.postDelayed(it, NOTIFICATION_FIRST_MS) }
    }

    /** Lets the screen go as soon as [call] is no longer the one ringing. */
    @Synchronized
    fun sync(call: CallSession?) {
        if (ringing != null && !isRinging(call, ringing)) release()
    }

    @Synchronized
    private fun light(app: Context, callId: String) {
        waiting = null
        if (ringing != callId || !isRinging(CallRuntime.currentSession, callId)) return
        val power = app.getSystemService(PowerManager::class.java) ?: return
        val filter = app.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        val dark = !power.isInteractive
        val allowed = allowed(filter, CallNotificationManager.notificationsEnabled(app))
        if (dark) {
            HostRunLog.add("CALL", "screen still dark after the ringing notification " +
                "(full-screen allowed=${CallNotificationManager.fullScreenAllowed(app)}); " +
                if (allowed) "lighting it" else "left dark: Do Not Disturb or notifications off")
        }
        if (!allowed) return
        // Raising targetSdk to 35 makes ACQUIRE_CAUSES_WAKEUP need the TURN_SCREEN_ON permission.
        @Suppress("DEPRECATION")
        lock = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "host:incoming-screen").apply {
            setReferenceCounted(false)
            // Released when the ringing ends; the timeout only bounds a lost release.
            acquire(MAX_HOLD_MS)
        }
    }

    private fun release() {
        waiting?.let(handler::removeCallbacks)
        waiting = null
        lock?.takeIf { it.isHeld }?.let { runCatching { it.release() } }
        lock = null
        ringing = null
    }

    private fun isRinging(call: CallSession?, callId: String?): Boolean =
        call != null && call.callId == callId && call.phase == CallPhase.INCOMING_RINGING

    /**
     * Do Not Disturb may or may not let this caller through, and only Android
     * knows; a dark bedroom stays dark unless Android itself opens the call.
     * Without the notification a lit screen would have nothing to answer.
     */
    internal fun allowed(interruptionFilter: Int, notificationsEnabled: Boolean): Boolean =
        notificationsEnabled && (interruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL ||
            interruptionFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN)

    internal const val NOTIFICATION_FIRST_MS = 1_000L
    private const val MAX_HOLD_MS = 2 * 60 * 1000L
}
