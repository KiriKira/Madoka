package com.callagent.host.calls

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.telephony.PhoneNumberUtils
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.callagent.host.contacts.HostContactsRepository
import com.callagent.host.ui.CallScreenView
import com.callagent.host.ui.foldGeometry

/**
 * Controls observe the process-wide owner; folding or returning never ends a call.
 *
 * Once the call is over, whoever ended it, the result stays long enough to be
 * read and Madoka then goes to the background, back to what was there before
 * the call. Only a failed call waits for the user, who may want to try again.
 */
class CallActionActivity : AppCompatActivity() {
    private var callId: String? = null
    private var pendingNumber: String? = null
    private var pendingSim: String? = null
    private var started = false
    /** This screen comes back from behind something, or from a process that no longer has its call. */
    private var returning = false
    /** What the closing screen says while it counts down; null while nothing is counting. */
    private var closingWith: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val leaveTask = Runnable { leave() }
    private var keypadVisible = false
    private var dtmfDigits = ""
    private var contactName: String? = null
    private var queriedNumber: String? = null
    private lateinit var screen: CallScreenView
    private val tracker by lazy { WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(this)) }
    private val foldListener = Consumer<WindowLayoutInfo> { info ->
        screen.fold = info.foldGeometry()
    }
    private val updateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.getStringExtra(CallRuntime.EXTRA_CHANGED_CALL_ID) != callId && intent?.getStringExtra("call_id") != callId && callId != "pending") return
            render()
            // Ended out of sight (hung up from the notification, screen off): nothing to read, and
            // the next time Madoka is opened it must not show a call that is long over.
            if (!started && isOver(visibleCall())) leave()
        }
    }

    companion object {
        const val ACTION_SHOW_INCOMING = "com.callagent.host.calls.SHOW_INCOMING"
        /** The notification's Answer button: answer at once, asking for the microphone first if needed. */
        const val ACTION_ANSWER = "com.callagent.host.calls.ANSWER"
        const val ACTION_SHOW_CALL = "com.callagent.host.calls.SHOW_CALL"
        const val EXTRA_CALL_ID = "com.callagent.host.calls.CALL_ID"
        const val EXTRA_PENDING_SIM = "com.callagent.host.calls.PENDING_SIM"
        const val EXTRA_PENDING_NUMBER = "com.callagent.host.calls.PENDING_NUMBER"
        private const val REQUEST_MICROPHONE = 7201
        /** Somewhere a phone is ringing, or about to. */
        private val WAITING_PHASES = setOf(CallPhase.INCOMING_RINGING, CallPhase.AUTHORIZING_OUTBOUND, CallPhase.REGISTERING,
            CallPhase.DIALING, CallPhase.OUTBOUND_RINGING)

        /** Over for good, with nothing for the user to do. A call that is gone from memory ended too. */
        internal fun isOver(call: CallSession?): Boolean = call == null || call.phase == CallPhase.ENDED

        /** How long the ended call stays: a glance for the plain result, longer the more there is to read. */
        internal fun lingerMillis(notice: String): Long = (1_200L + 80L * notice.length).coerceAtMost(6_000L)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CallRuntime.adoptContext(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyLockScreenFlags()
        callId = savedInstanceState?.getString("callId") ?: intent.getStringExtra(EXTRA_CALL_ID)
        keypadVisible = savedInstanceState?.getBoolean("keypad") ?: false
        dtmfDigits = savedInstanceState?.getString("digits").orEmpty()
        pendingNumber = savedInstanceState?.getString("pendingNumber") ?: intent.getStringExtra(EXTRA_PENDING_NUMBER)
        pendingSim = savedInstanceState?.getString("pendingSim") ?: intent.getStringExtra(EXTRA_PENDING_SIM)
        rememberPendingCall()
        returning = savedInstanceState != null && visibleCall() == null
        screen = buildScreen()
        setContentView(screen)
        // For as long as the screen exists: a call can also end while something else is in front.
        ContextCompat.registerReceiver(this, updateReceiver, IntentFilter(CallRuntime.ACTION_STATE_CHANGED).apply{addAction(com.callagent.rtcmedia.RelayStatus.ACTION)}, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (savedInstanceState == null) answerIfRequested(intent)
        render()
    }

    private fun answerIfRequested(source: Intent?) {
        if (source?.action != ACTION_ANSWER) return
        // Handle once: a recreated Activity must not answer again.
        source.action = ACTION_SHOW_CALL
        val call = visibleCall() ?: return
        if (call.phase != CallPhase.INCOMING_RINGING) return
        answer(call.callId)
    }

    private fun answer(activeId: String) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) CallRuntime.answerFromVisibleUser(this, activeId)
        else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MICROPHONE)
    }

    private fun rememberPendingCall() {
        if (callId == "pending" && pendingSim == null) {
            CallRuntime.currentSession?.takeIf { it.direction == CallDirection.OUTGOING }?.let {
                pendingNumber = it.remoteNumber
                pendingSim = it.simId
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("callId", callId)
        outState.putBoolean("keypad", keypadVisible)
        outState.putString("digits", dtmfDigits)
        outState.putString("pendingNumber", pendingNumber)
        outState.putString("pendingSim", pendingSim)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val nextId = intent.getStringExtra(EXTRA_CALL_ID)
        if (nextId != callId) {
            keypadVisible = false
            dtmfDigits = ""
            pendingSim = null
            pendingNumber = null
            contactName = null
            queriedNumber = null
        }
        callId = nextId
        returning = false
        pendingSim = pendingSim ?: intent.getStringExtra(EXTRA_PENDING_SIM)
        pendingNumber = pendingNumber ?: intent.getStringExtra(EXTRA_PENDING_NUMBER)
        rememberPendingCall()
        answerIfRequested(intent)
        render()
    }

    override fun onStart() {
        super.onStart()
        tracker.addWindowLayoutInfoListener(this, ContextCompat.getMainExecutor(this), foldListener)
        started = true
        // The user opened Madoka and this old call was still on top: step aside, not out of the app.
        if (returning && isOver(visibleCall())) finish() else planToLeave()
        returning = false
    }

    override fun onStop() {
        tracker.removeWindowLayoutInfoListener(foldListener)
        started = false
        if (!isChangingConfigurations) {
            returning = true
            if (closingWith != null) leave()
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroy() {
        handler.removeCallbacks(leaveTask)
        runCatching { unregisterReceiver(updateReceiver) }
        super.onDestroy()
    }

    /** Counts down to [leave] once the call on the screen is over; news about how it ended gets its own time. */
    private fun planToLeave() {
        if (!started || isFinishing) return
        val call = visibleCall()
        val closing = if (isOver(call)) call?.endNotice.orEmpty() else null
        if (closing == closingWith) return
        closingWith = closing
        handler.removeCallbacks(leaveTask)
        if (closing == null) return
        val linger = lingerMillis(closing)
        val readable = if (Build.VERSION.SDK_INT < 29) linger else getSystemService(AccessibilityManager::class.java)
            ?.getRecommendedTimeoutMillis(linger.toInt(), AccessibilityManager.FLAG_CONTENT_TEXT)?.toLong() ?: linger
        handler.postDelayed(leaveTask, readable)
    }

    /** Off the screen, and Madoka with it: whatever was there before the call comes back. */
    private fun leave() {
        handler.removeCallbacks(leaveTask)
        closingWith = null
        if (isFinishing) return
        // Unless the user is on another Madoka page by now; only this screen goes then.
        if (!CallRuntime.isAppVisible) moveTaskToBack(true)
        finish()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_MICROPHONE && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            callId?.let { CallRuntime.answerFromVisibleUser(this, it) }
        } else if (requestCode == REQUEST_MICROPHONE) {
            android.widget.Toast.makeText(this, "接听电话需要麦克风权限", android.widget.Toast.LENGTH_LONG).show()
        }
        render()
    }

    private fun visibleCall(): CallSession? {
        if (callId == "pending") {
            CallRuntime.currentSession?.takeIf {
                it.direction == CallDirection.OUTGOING && it.simId == pendingSim && it.remoteNumber == pendingNumber
            }?.let { callId = it.callId; return it }
        }
        return callId?.let(CallRuntime::snapshot)
    }

    /** Brings the one screen up to date; nothing is rebuilt, so a tap or a scroll is never lost to an update. */
    private fun render() {
        val call = visibleCall()
        val activeId = call?.callId
        loadContactName(call?.remoteNumber)
        // One tap toggles speaker and earpiece; a picker for two choices only added a step.
        val speakerOn = activeId != null && (CallRuntime.selectedAudioEndpoint(activeId)?.let { it == CallAudioEndpoint.SPEAKER } ?: call.speaker)
        screen.show(CallScreenView.State(
            line = simLabel(call?.simId),
            name = contactName,
            number = call?.remoteNumber?.takeIf { it.isNotBlank() } ?: "电话",
            phase = phaseLabel(call?.phase),
            buttons = when (call?.phase) {
                CallPhase.INCOMING_RINGING -> CallScreenView.Buttons.ANSWER
                CallPhase.ACTIVE -> CallScreenView.Buttons.TALK
                CallPhase.AUTHORIZING_OUTBOUND, CallPhase.REGISTERING, CallPhase.DIALING,
                CallPhase.OUTBOUND_RINGING, CallPhase.ANSWERING -> CallScreenView.Buttons.HANG_UP
                CallPhase.DISCONNECTING -> CallScreenView.Buttons.NONE
                else -> CallScreenView.Buttons.CLOSE
            },
            waiting = call?.phase in WAITING_PHASES,
            activeSinceNanos = call?.activeSinceNanos,
            route = activeId?.let { com.callagent.rtcmedia.RelayStatus.label(it) },
            notes = listOfNotNull(
                call?.endNotice?.takeIf { it.isNotBlank() },
                "连接失败，请检查网络后重试".takeIf { call?.phase == CallPhase.FAILED },
                "网络连接不稳定，正在恢复…".takeIf {
                    call?.phase == CallPhase.ACTIVE && CallRuntime.currentStatus.let { it.contains("网络") || it.contains("恢复") }
                },
            ),
            muted = call?.muted == true,
            speaker = speakerOn,
            keypad = keypadVisible,
            digits = dtmfDigits,
        ))
        // A finished call must not keep a phone on the table lit.
        val live = !isOver(call) && call?.phase != CallPhase.FAILED
        if (live) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        planToLeave()
    }

    /** What the buttons do. Each acts on the call on the screen at the moment of the tap. */
    private fun buildScreen(): CallScreenView = CallScreenView(this).apply {
        onBack = { finish() }
        onClose = { if (isOver(visibleCall())) leave() else finish() }
        onAnswer = { visibleCall()?.let { answer(it.callId) } }
        onDecline = { visibleCall()?.let { CallRuntime.rejectFromUi(this@CallActionActivity, it.callId) } }
        onHangUp = { visibleCall()?.let { CallRuntime.hangupFromUi(this@CallActionActivity, it.callId) } }
        onMute = { muted -> visibleCall()?.let { CallRuntime.setMuted(this@CallActionActivity, it.callId, muted) } }
        onSpeaker = { on -> visibleCall()?.let { CallRuntime.toggleSpeaker(this@CallActionActivity, it.callId, on) } }
        onKeypad = { shown -> keypadVisible = shown; render() }
        onDigit = { digit ->
            visibleCall()?.takeIf { it.phase == CallPhase.ACTIVE }?.let {
                dtmfDigits = (dtmfDigits + digit).takeLast(24)
                CallRuntime.sendDtmf(this@CallActionActivity, it.callId, digit)
                render()
            }
        }
    }

    private fun simLabel(simId: String?): String = SimLabels.describe(this, simId)

    private fun loadContactName(number: String?) {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            contactName = null
            queriedNumber = null
            return
        }
        if (number.isNullOrBlank() || !number.any(Char::isDigit) || queriedNumber == number) return
        queriedNumber = number
        contactName = null
        val expectedSim = visibleCall()?.simId
        val normalized = PhoneNumberUtils.normalizeNumber(number)
        HostContactsRepository(this).queryAsync { result ->
            if (isDestroyed || isFinishing || queriedNumber != number || visibleCall()?.simId != expectedSim) return@queryAsync
            if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return@queryAsync
            val match = result.getOrDefault(emptyList()).firstOrNull {
                PhoneNumberUtils.normalizeNumber(it.normalizedNumber ?: it.number) == normalized
            }
            if (match != null && contactName != match.name) { contactName = match.name; render() }
        }
    }

    private fun phaseLabel(phase: CallPhase?): String = when (phase) {
        CallPhase.INCOMING_RINGING -> "来电"
        CallPhase.AUTHORIZING_OUTBOUND, CallPhase.REGISTERING, CallPhase.DIALING, CallPhase.OUTBOUND_RINGING -> "正在呼叫…"
        CallPhase.ANSWERING -> "正在接听…"
        CallPhase.ACTIVE -> "通话中"
        CallPhase.DISCONNECTING -> "正在挂断…"
        CallPhase.ENDED -> "通话已结束"
        CallPhase.FAILED -> "通话失败"
        else -> "通话已结束"
    }

    private fun applyLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
    }
}
