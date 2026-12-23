package com.callagent.host

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.graphics.drawable.GradientDrawable
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.callagent.host.background.HostBackgroundRuntime
import com.callagent.host.background.BackgroundStatus
import com.callagent.host.calls.CallNotificationManager
import com.callagent.host.calls.CallPhase
import com.callagent.host.calls.CallPreferences
import com.callagent.host.calls.CallEngineFactory
import com.callagent.host.calls.CallRuntime
import com.callagent.host.calls.ReceptionV2
import com.callagent.host.calls.CallActionActivity
import com.callagent.host.data.ApiClient
import com.callagent.host.data.ApiFailure
import com.callagent.host.data.ClientDatabase
import com.callagent.host.data.ClientPreferences
import com.callagent.host.data.GatewaySnapshot
import com.callagent.host.data.HostSession
import com.callagent.host.data.PairedHost
import com.callagent.host.data.RemoteCall
import com.callagent.host.data.inUse
import com.callagent.host.data.pairingStateLabel
import com.callagent.host.data.OutboundTask
import com.callagent.host.data.RetryEnvelope
import com.callagent.host.data.RetryAction
import com.callagent.host.data.SessionNeedsPairing
import com.callagent.host.data.SessionChanged
import com.callagent.host.data.SessionStore
import com.callagent.host.data.SimLine
import com.callagent.host.data.SmsDraft
import com.callagent.host.data.SmsRecord
import com.callagent.host.data.CallHistoryCache
import com.callagent.host.data.SmsSubmissionClients
import com.callagent.host.data.SmsStatus
import com.callagent.host.data.toRetryEnvelope
import com.callagent.host.data.databaseName
import com.callagent.host.data.sameProfile
import com.callagent.host.data.newTaskKey
import com.callagent.host.data.retryAction
import com.callagent.host.data.sameSessionInstance
import com.callagent.host.data.parsePairedHosts
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.textview.MaterialTextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.callagent.host.ui.DialPadView
import com.callagent.host.ui.FloatingPadLayer
import com.callagent.host.ui.HostScaffold
import com.callagent.host.ui.Motion
import com.callagent.host.ui.PanePage
import com.callagent.host.ui.PaneView
import com.callagent.host.ui.SearchBarView
import com.callagent.host.ui.SettingsSection
import com.callagent.host.ui.WindowRoom
import com.callagent.host.ui.foldGeometry
import com.callagent.host.ui.ServerLink
import com.callagent.host.ui.PairingOperationState
import com.callagent.host.ui.PairingFormViewModel
import com.callagent.host.ui.HostDestination
import com.callagent.host.ui.HostNavigationState
import com.callagent.host.ui.HostTab
import com.callagent.host.ui.DialerSimChoice
import com.callagent.host.ui.PhoneRowView
import com.callagent.host.ui.RowList
import com.callagent.host.ui.SmsPeerKey
import com.callagent.host.ui.SmsThread
import com.callagent.host.ui.SmsThreadIndex
import com.callagent.host.ui.GatewayStatusPresenter
import com.callagent.host.ui.CallReadiness
import com.callagent.host.ui.GatewayStatusView
import com.callagent.host.ui.HostUi
import com.callagent.host.ui.NodeListView
import com.callagent.host.ui.NodeRowPresenter
import com.callagent.host.notify.InboundSmsNotifications
import com.callagent.host.mesh.HostNodes
import com.callagent.host.mesh.JoinEntry
import com.callagent.host.mesh.JoinLink
import com.callagent.host.mesh.NodeMonitor
import com.callagent.host.contacts.ContactDirectory
import com.callagent.host.contacts.ContactEntry
import com.callagent.host.contacts.ContactPerson
import com.callagent.host.contacts.SavedNumbers
import com.callagent.host.ui.ContactPickerView
import com.callagent.host.contacts.HostContactsRepository
import androidx.core.util.Consumer
import java.io.IOException
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private sealed class PairedHostsRefresh {
        data class Loaded(val items: List<PairedHost>) : PairedHostsRefresh()
        object Unsupported : PairedHostsRefresh()
        object TemporarilyUnavailable : PairedHostsRefresh()
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    /** Node probes may take seconds; they never delay user actions on [executor]. */
    private val nodeExecutor = Executors.newSingleThreadExecutor()
    /** Reads the messages ahead of the tab that shows them. */
    private val threadsExecutor = Executors.newSingleThreadExecutor()
    private lateinit var sessionStore: SessionStore
    private lateinit var preferences: ClientPreferences
    private lateinit var pairingForm: PairingFormViewModel
    private lateinit var database: ClientDatabase
    private var session: HostSession? = null
    private var gateway: GatewaySnapshot? = null
    /** Result of this screen's latest server sync; a stale gateway snapshot is only "offline" when Connected. */
    private var serverLink: ServerLink = ServerLink.Checking
    private var pairedHosts: List<PairedHost> = emptyList()
    private var pairedHostsAvailable: Boolean? = null
    private var pairedHostsRefreshIssue: String? = null
    private var sims: List<SimLine> = emptyList()
    private var selectedSimId: String? = null
    /** Latest user-facing outcome; each new non-blank value is shown once as a snackbar. */
    private var statusMessage: String = ""
        set(value) {
            val changed = field != value
            field = value
            if (changed && value.isNotBlank()) announceStatus(value)
        }
    private var syncing = false
    private var resumed = false
    private var pairingButton: MaterialButton? = null
    private var searchQuery = ""
    private var callSearchQuery = ""
    private var callSearchEdit: EditText? = null
    private var dialerSearchQuery = ""
    private var dialerSearchEdit: EditText? = null
    private var phoneStatusSlot: LinearLayout? = null
    private var messagesStatusSlot: LinearLayout? = null
    /** What is currently shown; the same again is not drawn again. */
    private var shownPhoneStatus: Any? = null
    private var shownMessagesStatus: Any? = null
    private var shownPhoneContacts: List<ContactEntry>? = null
    private var shownConversation: Pair<List<SmsRecord>, Int>? = null
    private var navigation = HostNavigationState()
    private var draftSimId: String? = null
    /** Whom the open composer writes to; the navigation may already be at the next conversation. */
    private var draftPeer: String? = null
    private var composerTransfer: Pair<String, String>? = null
    private var smsThreadVisibleCount = 100
    private var smsConversationVisibleCount = 100
    private var smsConversationList: LinearLayout? = null
    private var smsThreadRows: RowList? = null
    /** The conversations, and the state of the messages they were made from. */
    private var smsThreadCache: Pair<SmsThreadSource, List<SmsThread>>? = null
    private var callHistoryRows: RowList? = null
    private var callHistoryVisibleCount = 100
    private var dialerContactsList: LinearLayout? = null
    private var phoneContactsList: LinearLayout? = null
    private var callHistory: List<RemoteCall> = emptyList()
    /** One row per call, and the history it was worked out from: that compares every call with the others. */
    private var callHistoryOnce: Pair<List<RemoteCall>, List<RemoteCall>> = emptyList<RemoteCall>() to emptyList()
    private var callHistoryCursor: String? = null
    private var callHistoryLoading = false
    /** This phone's contacts A to Z, for names and for the dialer and new-message pickers. */
    private var contactPeople: List<ContactPerson> = emptyList()
    private var savedNumbers = SavedNumbers(emptyList())
    private var contactsLoadGeneration = 0L
    private var contactsLoaded = false
    private var recipientContactsUpdate: (() -> Unit)? = null
    /**
     * One picker for the activity's lifetime, like the bottom bar: its rows
     * are built once per phone book instead of on every render.
     */
    private var contactPicker: ContactPickerView? = null
    private var smsThreadSendButton: MaterialButton? = null
    private val contactsRepository by lazy { HostContactsRepository(applicationContext) }
    private var composeRecipient: EditText? = null
    private var composeBody: EditText? = null
    private var bindingDraft = false
    private var previousMappingRevision: Long? = null
    private var databaseName: String = ""
    private var databaseScope: String = ""
    /** Join-link nodes to add once the first entry's pairing succeeds. */
    private var pendingJoinNodes: List<JoinEntry> = emptyList()
    private var backgroundStatus: BackgroundStatus? = null
    private var backgroundSwitch: MaterialSwitch? = null
    private var backgroundSummary: TextView? = null
    private var backgroundRestartButton: MaterialButton? = null
    private var lastRenderedBackgroundSyncAt = 0L
    private var backgroundReceiverRegistered = false
    private var callDestination: String = ""
    private var searchEdit: EditText? = null
    private var callServerAvailable: Boolean? = null
    private var callServerReason: String? = null
    private var callAvailabilityLoading = false
    private var callAvailabilityCheckedAt = 0L
    private var callAvailabilityGeneration = 0L
    private var pendingDialAfterMicGrant: (() -> Unit)? = null
    private var selectedRestoreSimId: String? = null
    /** Where each page was being read, for coming back to it. */
    private val readingPositions = HashMap<String, Int>()
    /** How the next page comes in; null when only its data changes. */
    private var pageEntrance: Motion.Enter? = null
    private var restoreImeVisible = false
    private var restoreFocusedInput: String? = null
    private var restoreFocusedSelection = -1
    private var windowLayoutListening = false
    private lateinit var scaffold: HostScaffold
    /** One dial pad for the activity's lifetime: a page's update must not swallow a key being pressed. */
    private lateinit var dialPad: DialPadView
    /** Holds the dial pad where a thumb reaches it, on screens too wide for one hand. */
    private var padLayer: FloatingPadLayer? = null
    private val pairingOperationObserver = Observer<PairingOperationState> { state ->
        pairingButton?.isEnabled = !pairingForm.hasPendingOrRunningPairing
        state.outcome?.let(::handlePairingOutcome)
    }
    private val windowInfoTracker by lazy { WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(this)) }
    private val windowLayoutConsumer = Consumer<WindowLayoutInfo> { info ->
        if (!windowLayoutListening || isDestroyed || isFinishing) return@Consumer
        scaffold.fold = info.foldGeometry()
    }
    private val backgroundReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_BACKGROUND_SYNCED -> refreshVisibleCache()
                ACTION_BACKGROUND_STATUS_CHANGED -> refreshBackgroundStatus()
                CallRuntime.ACTION_STATE_CHANGED -> renderCurrentScreen()
                NodeMonitor.ACTION_NODE_CHANGED -> if (sessionStore.read()?.sameSessionInstance(session ?: return) != true) {
                    showCurrentSession("")
                } else if (navigation.tab == HostTab.SETTINGS) {
                    renderCurrentScreen()
                }
            }
        }
    }

    companion object {
        private const val REFRESHING_STATUS = "正在刷新服务器状态…"
        private const val OFFLINE_STATUS_PREFIX = "无法连接服务器"
        private const val ACTION_BACKGROUND_SYNCED = "com.callagent.host.BACKGROUND_SYNCED"
        private const val ACTION_BACKGROUND_STATUS_CHANGED = "com.callagent.host.background.STATUS_CHANGED"
        private const val REQUEST_CALL_MICROPHONE = 7311
        private const val REQUEST_CALL_NOTIFICATIONS = 7312
        private const val REQUEST_CONTACTS = 7313
        private const val STATE_SELECTED_SIM = "adaptive.selectedSim"
        private const val STATE_SEARCH_QUERY = "adaptive.searchQuery"
        private const val STATE_CALL_DESTINATION = "adaptive.callDestination"
        private const val STATE_IME_VISIBLE = "adaptive.imeVisible"
        private const val STATE_FOCUSED_INPUT = "adaptive.focusedInput"
        private const val STATE_FOCUSED_SELECTION = "adaptive.focusedSelection"
        private const val STATE_PAIRING_SERVER = "pairing.server"
        private const val STATE_PAIRING_DEVICE_NAME = "pairing.deviceName"
        private const val SYNC_KEY_PAIRED_HOSTS = "paired_hosts_snapshot"
        private const val SYNC_KEY_CALL_HISTORY = "call_history_snapshot_v1"
        private const val PAIRED_HOSTS_UNSUPPORTED = "unsupported"
        const val ACTION_SHOW_SMS = "com.callagent.host.SHOW_SMS"
        private const val STATE_NAV_TAB = "host.navigation.tab"
        private const val STATE_NAV_DESTINATION = "host.navigation.destination"
        private const val STATE_NAV_SIM = "host.navigation.sim"
        private const val STATE_NAV_PEER = "host.navigation.peer"
        private const val STATE_NAV_NEW = "host.navigation.new"
        private const val STATE_NAV_SECTION = "host.navigation.section"
        private const val STATE_NAV_TWO_PANES = "host.navigation.twoPanes"
        private const val UNPAIRED = ":unpaired"
        private const val STATE_READING = "host.readingPositions"
        private const val STATE_DIALER_SEARCH = "host.navigation.dialerSearch"
        private const val STATE_CALL_SEARCH = "host.navigation.callSearch"
    }

    private val periodicSync = object : Runnable {
        override fun run() {
            if (!resumed || session == null) return
            probeNodes(force = false)
            syncFromServer(showProgress = false)
            mainHandler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedRestoreSimId = savedInstanceState?.getString(STATE_SELECTED_SIM)
        searchQuery = savedInstanceState?.getString(STATE_SEARCH_QUERY).orEmpty()
        callDestination = savedInstanceState?.getString(STATE_CALL_DESTINATION).orEmpty()
        savedInstanceState?.getBundle(STATE_READING)?.let { saved -> saved.keySet().forEach { readingPositions[it] = saved.getInt(it) } }
        restoreImeVisible = savedInstanceState?.getBoolean(STATE_IME_VISIBLE) ?: false
        restoreFocusedInput = savedInstanceState?.getString(STATE_FOCUSED_INPUT)
        restoreFocusedSelection = savedInstanceState?.getInt(STATE_FOCUSED_SELECTION, -1) ?: -1
        callSearchQuery = savedInstanceState?.getString(STATE_CALL_SEARCH).orEmpty()
        dialerSearchQuery = savedInstanceState?.getString(STATE_DIALER_SEARCH).orEmpty()
        setUpWindow()
        navigation = restoreNavigation(savedInstanceState)
        if (savedInstanceState != null) moveSearch(fromTwoPanes = savedInstanceState.getBoolean(STATE_NAV_TWO_PANES))
        sessionStore = SessionStore(this)
        preferences = ClientPreferences(this)
        pairingForm = ViewModelProvider(this)[PairingFormViewModel::class.java]
        pairingForm.initialize(
            defaultServerUrl = preferences.apiBaseUrl,
            defaultDeviceName = Build.MODEL.orEmpty().take(100),
            restoredServerUrl = savedInstanceState?.getString(STATE_PAIRING_SERVER),
            restoredDeviceName = savedInstanceState?.getString(STATE_PAIRING_DEVICE_NAME),
        )
        session = sessionStore.read() ?: runCatching { HostNodes.recoverActive(this) }.getOrNull()
        CallRuntime.restoreForegroundPreference(this, session)
        switchDatabase(session)
        selectedSimId = selectedRestoreSimId
        if (savedInstanceState == null && intent?.action == ACTION_SHOW_SMS) {
            navigation = smsNotificationNavigation(intent)
        }
        if (savedInstanceState == null) dialIntentNumber(intent)?.let { number ->
            callDestination = number
            navigation = navigation.openDialer()
            padLayer?.expand()
        }
        showDashboard()
        if (session != null) syncFromServer(showProgress = false)
        if (savedInstanceState == null) handleJoinLink(intent)
    }

    override fun onStart() {
        super.onStart()
        pairingForm.pairingOperation.observe(this, pairingOperationObserver)
        if (!windowLayoutListening) {
            windowLayoutListening = true
            windowInfoTracker.addWindowLayoutInfoListener(this, ContextCompat.getMainExecutor(this), windowLayoutConsumer)
        }
    }

    override fun onStop() {
        if (windowLayoutListening) {
            windowInfoTracker.removeWindowLayoutInfoListener(windowLayoutConsumer)
            windowLayoutListening = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        registerBackgroundReceiver()
        refreshBackgroundStatus()
        scaffold.findViewById<View>(R.id.settings_turn_relay)?.let { replaceInParent(it, turnRelayTile()) }
        if (session != null && (backgroundStatus?.lastSyncAt ?: 0L) > lastRenderedBackgroundSyncAt) {
            refreshVisibleCache()
        }
        if (session != null) {
            mainHandler.removeCallbacks(periodicSync)
            mainHandler.post(periodicSync)
        }
        CallRuntime.setAppVisible(this, true)
        if (session != null) refreshCallAvailability()
        // A call may have begun or ended, or a permission been given, while nothing was listening.
        renderCurrentScreen()
        // Contacts may have changed while the app was away.
        loadContacts()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ensurePairedRuntimeStarted()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_SHOW_SMS) {
            navigate(smsNotificationNavigation(intent))
        }
        dialIntentNumber(intent)?.let { number ->
            callDestination = number
            navigate(navigation.openDialer())
            updateDialPad()
            updateContactQuery()
        }
        handleJoinLink(intent)
    }

    /**
     * A phone number another app asked to dial (a tapped tel: link offers
     * Madoka next to the system phone app). It only fills the dial pad: the
     * user still picks the SIM and presses call. Null when [source] is not a
     * dial request; empty when it names no number.
     */
    private fun dialIntentNumber(source: Intent?): String? {
        val action = source?.action ?: return null
        if (action != Intent.ACTION_DIAL && action != Intent.ACTION_VIEW) return null
        val data = source.data
        if (data == null) return if (action == Intent.ACTION_DIAL) "" else null
        if (!data.scheme.equals("tel", ignoreCase = true)) return null
        return normalizeDialNumber(data.schemeSpecificPart.orEmpty())
    }

    /** An SMS notification opens its conversation; the group summary opens the message list. */
    private fun smsNotificationNavigation(source: Intent): HostNavigationState {
        runCatching { InboundSmsNotifications.cancelAllInbound(this) }
        val peer = source.getStringExtra(InboundSmsNotifications.EXTRA_SMS_PEER)?.takeIf { it.isNotBlank() }
            ?: return navigation.selectTab(HostTab.MESSAGES)
        val simId = source.getStringExtra(InboundSmsNotifications.EXTRA_SMS_SIM)
        selectedSimId = simId
        return navigation.openConversation(simId, peer)
    }

    /**
     * A mahogsm://join link lists join codes for several server nodes; both
     * phones scan the same one. Unpaired, the first entry becomes the pairing and the rest are
     * added as nodes; paired, every entry is added as a node.
     */
    private fun handleJoinLink(source: Intent?) {
        val link = source?.dataString
        if (!JoinLink.isJoinLink(link)) return
        // The link carries one-time secrets: never keep it around for a recreate.
        source?.data = null
        val entries = JoinLink.parse(link!!)
        if (entries == null) {
            showToast("这个加入链接无效或已过时，请在服务器上重新生成。")
            return
        }
        val paired = session != null
        val hosts = entries.joinToString("\n") { "• ${HostNodes.hostLabel(it.serverUrl)}" }
        MaterialAlertDialogBuilder(this)
            .setTitle(if (paired) "添加 ${entries.size} 个服务器节点？" else "加入 ${entries.size} 个服务器？")
            .setMessage(if (paired) hosts else "先与第一个服务器配对，其余作为备用节点：\n$hosts")
            .setNegativeButton("取消", null)
            .setPositiveButton("加入") { _, _ ->
                if (session != null) {
                    addJoinNodes(entries)
                } else {
                    val first = entries.first()
                    pendingJoinNodes = entries.drop(1)
                    val deviceName = Build.MODEL.orEmpty().ifBlank { "Android host" }.take(100)
                    navigation = navigation.selectTab(HostTab.SETTINGS)
                    if (!pairingForm.startPairing(applicationContext, first.serverUrl, first.pairingCode, deviceName)) {
                        pendingJoinNodes = emptyList()
                        showToast("已有配对正在进行，请稍后再试。")
                    }
                    renderCurrentScreen()
                }
            }
            .show()
    }

    private fun addJoinNodes(entries: List<JoinEntry>) {
        if (entries.isEmpty()) return
        val app = applicationContext
        val deviceName = Build.MODEL.orEmpty().ifBlank { "Android host" }.take(100)
        val progress = nodeProgressDialog("正在加入 ${entries.size} 个节点…")
        nodeExecutor.execute {
            var failed = 0
            val lines = entries.map { entry ->
                val label = HostNodes.hostLabel(entry.serverUrl)
                mainHandler.post { progress.setMessage("正在连接 $label 并验证…") }
                // A listed node whose pairing was lost is paired again in place.
                val lost = HostNodes.nodeNeedingPairing(app, entry.serverUrl)
                runCatching {
                    val waiting = { mainHandler.post { progress.setMessage("正在等待 Homura 加入 $label（最多约 45 秒）…") }; Unit }
                    if (lost != null) HostNodes.repair(app, lost.key, entry.pairingCode, deviceName, onWaiting = waiting)
                    else HostNodes.add(app, entry.serverUrl, entry.pairingCode, deviceName, onWaiting = waiting)
                }
                    .fold(
                        onSuccess = { node -> HostNodes.catchUpSilently(app, node); if (lost != null) "$label：已重新配对" else "$label：已加入" },
                        onFailure = { failure -> failed++; "$label：未加入（${nodeFailureText(failure).trimEnd('。')}）" }
                    )
            }
            com.callagent.host.push.PushRegistration.sync(app, force = true)
            mainHandler.post {
                if (isDestroyed) return@post
                runCatching { progress.dismiss() }
                session = sessionStore.read() ?: session
                navigation = navigation.selectTab(HostTab.SETTINGS)
                renderCurrentScreen()
                probeNodes(force = true)
                showNodeResult(if (failed == 0) "节点已加入" else if (failed == entries.size) "未加入节点" else "部分节点未加入",
                    lines.joinToString("\n") + if (failed > 0) "\n\n未加入的节点不会留在列表里，可以检查后重试。" else "")
            }
        }
    }

    override fun onPause() {
        resumed = false
        mainHandler.removeCallbacks(periodicSync)
        CallRuntime.setAppVisible(this, false)
        unregisterBackgroundReceiver()
        super.onPause()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        nodeExecutor.shutdownNow()
        threadsExecutor.shutdownNow()
        // What is still waiting to run belongs to this window and would find the database closed.
        mainHandler.removeCallbacksAndMessages(null)
        database.close()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CALL_MICROPHONE) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            if (granted) {
                pendingDialAfterMicGrant?.invoke()
            } else {
                pendingDialAfterMicGrant = null
                showToast("麦克风权限未允许，无法拨出或接听远程通话。")
            }
            pendingDialAfterMicGrant = null
            renderCurrentScreen()
        } else if (requestCode == REQUEST_CALL_NOTIFICATIONS) {
            renderCurrentScreen()
        } else if (requestCode == REQUEST_CONTACTS) {
            if (grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
                contactPeople = emptyList()
                contactsLoaded = false
            } else {
                loadContacts()
            }
            renderCurrentScreen()
        }
    }


    private fun showPairing(message: String? = null) {
        session = null
        navigation = navigation.selectTab(HostTab.SETTINGS)
        settingsMessage = message
        showDashboard()
    }

    private var settingsMessage: String? = null

    private fun showDashboard() {
        if (!::database.isInitialized) return
        gateway = database.loadGateway() ?: gateway
        if (sims.isEmpty()) sims = database.loadSims()
        renderCurrentScreen()
    }

    private fun ensurePairedRuntimeStarted() {
        val expected = session ?: return
        if (!hasWindowFocus() || sessionStore.read()?.sameSessionInstance(expected) != true) return
        runCatching { HostBackgroundRuntime.ensureStartedForPairedSession(this) }
        runCatching { CallRuntime.ensureIncomingCallSignalingForPairedSession(this, availabilityOverride = callServerAvailable) }
    }

    private fun setUpWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val screen = resources.configuration
        scaffold = HostScaffold(this, WindowRoom.of(screen.screenWidthDp, screen.screenHeightDp))
        dialPad = DialPadView(this, floating = scaffold.room.floatsDialPad).apply {
            onNumber = { typed ->
                callDestination = typed
                showMatchedContact()
                updateContactQuery()
            }
            onSim = { simId ->
                selectedSimId = simId
                updateDialPad()
            }
            onCall = { beginDial(sims.firstOrNull { it.isCurrent && it.simId == selectedSimId }, callDestination) }
        }
        padLayer = if (scaffold.room.floatsDialPad) FloatingPadLayer(this, dialPad) else null
        setContentView(scaffold)
    }

    /** List and detail stand side by side, as on an unfolded phone. */
    private val twoPanes: Boolean get() = scaffold.detail != null

    private fun navigate(next: HostNavigationState) {
        if (next.destination == HostDestination.Dialer) padLayer?.expand()
        if (navigation == next) return
        saveVisibleDraft()
        if (navigation.destination != next.destination) smsConversationVisibleCount = 100
        pageEntrance = when {
            twoPanes || next.tab != navigation.tab -> Motion.Enter.FADE
            next.destination == HostDestination.Home -> Motion.Enter.BACKWARD
            else -> Motion.Enter.FORWARD
        }
        if (next.destination != HostDestination.Dialer) dialerSearchQuery = ""
        // What was typed moves to another line of the same conversation, never to another conversation.
        val leaving = navigation.destination as? HostDestination.Conversation
        val entering = next.destination as? HostDestination.Conversation
        if (entering == null || entering.peer != leaving?.peer || entering.isNew != leaving.isNew) composerTransfer = null
        navigation = next
        settingsMessage = null
        restoreFocusedInput = null
        restoreFocusedSelection = -1
        restoreImeVisible = false
        if (scaffold.keyboardVisible) hideKeyboard()
        if (next.destination is HostDestination.Conversation) selectedSimId = next.destination.simId
        renderCurrentScreen()
    }

    private fun hideKeyboard() {
        WindowCompat.getInsetsController(window, scaffold).hide(WindowInsetsCompat.Type.ime())
        currentFocus?.clearFocus()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        navigation.back(twoPanes)?.let(::navigate) ?: super.onBackPressed()
    }

    /**
     * Brings the window up to date with [navigation] and the data. A page that
     * is already showing updates itself in place, so a sync never disturbs the
     * reading position or what is being typed; [preserveInput] false starts it
     * over, e.g. once a message has been handed over for sending.
     */
    private fun renderCurrentScreen(preserveInput: Boolean = true) {
        val entrance = pageEntrance
        pageEntrance = null
        val focusKey = if (preserveInput) focusedInputKey() ?: restoreFocusedInput else null
        val focusSelection = if (preserveInput) (currentFocus as? EditText)?.selectionStart ?: restoreFocusedSelection else -1
        val keyboard = preserveInput && (scaffold.keyboardVisible || restoreImeVisible)
        if (preserveInput) saveVisibleDraft()
        val home = navigation.destination == HostDestination.Home
        val detail = scaffold.detail
        val rebuilt = if (detail == null) {
            showPage(scaffold.list, navigation.destination, preserveInput, entrance)
        } else {
            // On the phone and settings tabs the second pane is never empty.
            val side = when {
                navigation.tab == HostTab.PHONE -> HostDestination.Dialer
                home && navigation.tab == HostTab.SETTINGS -> HostDestination.Settings(defaultSettingsSection())
                home -> null
                else -> navigation.destination
            }
            val list = showPage(scaffold.list, HostDestination.Home, preserveInput, entrance)
            showPage(detail, side, preserveInput, entrance) || list
        }
        updateNavigationBar(shown = home)
        val dialing = if (twoPanes) navigation.tab == HostTab.PHONE else navigation.destination == HostDestination.Dialer
        scaffold.padLayer = padLayer?.takeIf { dialing }
        updateDialPad()
        if (rebuilt && focusKey != null) {
            restoreFocusedInput = focusKey
            restoreFocusedSelection = focusSelection
            restoreImeVisible = keyboard
            scaffold.post { restoreInputFocusIfNeeded() }
        }
        prepareSmsThreads()
    }

    /** Returns whether [pane] got a new page, rather than its page's new data. */
    private fun showPage(pane: PaneView, destination: HostDestination?, keepPage: Boolean, entrance: Motion.Enter?): Boolean {
        val key = pageKey(destination)
        val current = pane.page
        val same = current?.key == key
        if (same && keepPage && current?.refresh() == true) return false
        val position = pane.scrollPosition
        if (current != null) readingPositions[current.key] = position
        pane.putAway(forGood = same)
        // Pages from before the phone was paired, or unpaired, say something else.
        pane.drop { it.endsWith(UNPAIRED) != (session == null) }
        // The other tab is as it was left, but for what is new.
        val stayed = pane.hidden(key)?.takeIf { keepPage && it.refresh() }
        if (stayed == null) pane.drop { it == key }
        val page = stayed ?: when (destination) {
            null -> conversationPlaceholder(key)
            HostDestination.Home -> when (navigation.tab) {
                HostTab.PHONE -> phoneHome(key)
                HostTab.MESSAGES -> messagesHome(key)
                HostTab.SETTINGS -> settingsHome(key)
            }
            HostDestination.Dialer -> dialerPage(key)
            is HostDestination.Conversation -> conversationPage(key, destination)
            is HostDestination.Settings -> settingsPage(key, destination.section)
        }
        pane.show(
            page,
            position = when {
                same -> position
                // Back where one was reading; a page opened anew starts at its beginning, a conversation at its end.
                entrance == Motion.Enter.FORWARD || page.startAtEnd && current != null -> null
                else -> readingPositions[key]
            },
            enter = entrance?.takeUnless { same || current == null },
        )
        return true
    }

    private fun pageKey(destination: HostDestination?): String = when (destination) {
        null -> "placeholder"
        HostDestination.Home -> navigation.tab.name
        HostDestination.Dialer -> "dialer"
        is HostDestination.Conversation -> "conversation:${destination.simId}:${destination.peer}:${destination.isNew}"
        is HostDestination.Settings -> "settings:${destination.section}"
    } + if (session == null) UNPAIRED else ""

    private fun updateNavigationBar(shown: Boolean) {
        val nav = scaffold.navigation
        val itemId = when (navigation.tab) {
            HostTab.PHONE -> R.id.tab_phone
            HostTab.MESSAGES -> R.id.tab_messages
            HostTab.SETTINGS -> R.id.tab_settings
        }
        nav.setOnItemSelectedListener(null)
        if (nav.selectedItemId != itemId) nav.selectedItemId = itemId
        nav.setOnItemSelectedListener { item ->
            val tab = when (item.itemId) {
                R.id.tab_phone -> HostTab.PHONE
                R.id.tab_messages -> HostTab.MESSAGES
                R.id.tab_settings -> HostTab.SETTINGS
                else -> return@setOnItemSelectedListener false
            }
            // The rail stays beside a conversation; its own tab should not close it.
            if (tab != navigation.tab) navigate(navigation.selectTab(tab))
            true
        }
        scaffold.navigationShown = shown
    }

    override fun onSaveInstanceState(outState: Bundle) {
        saveVisibleDraft()
        saveNavigation(outState)
        outState.putString(STATE_CALL_SEARCH, callSearchQuery)
        outState.putString(STATE_DIALER_SEARCH, dialerSearchQuery)
        selectedSimId?.let { outState.putString(STATE_SELECTED_SIM, it) }
        outState.putString(STATE_SEARCH_QUERY, searchQuery)
        outState.putString(STATE_CALL_DESTINATION, callDestination)
        listOfNotNull(scaffold.list, scaffold.detail).forEach { pane -> pane.page?.let { readingPositions[it.key] = pane.scrollPosition } }
        outState.putBundle(STATE_READING, Bundle().apply { readingPositions.forEach { (key, position) -> putInt(key, position) } })
        outState.putBoolean(STATE_IME_VISIBLE, scaffold.keyboardVisible)
        outState.putString(STATE_FOCUSED_INPUT, focusedInputKey())
        outState.putInt(STATE_FOCUSED_SELECTION, (currentFocus as? EditText)?.selectionStart ?: restoreFocusedSelection)
        if (session == null) {
            outState.putString(STATE_PAIRING_SERVER, pairingForm.serverUrl)
            outState.putString(STATE_PAIRING_DEVICE_NAME, pairingForm.deviceName)
        }
        super.onSaveInstanceState(outState)
    }

    private fun saveNavigation(outState: Bundle) {
        outState.putString(STATE_NAV_TAB, navigation.tab.name)
        outState.putBoolean(STATE_NAV_TWO_PANES, twoPanes)
        when (val destination = navigation.destination) {
            HostDestination.Home -> outState.putString(STATE_NAV_DESTINATION, "home")
            HostDestination.Dialer -> outState.putString(STATE_NAV_DESTINATION, "dialer")
            is HostDestination.Settings -> {
                outState.putString(STATE_NAV_DESTINATION, "settings")
                outState.putString(STATE_NAV_SECTION, destination.section.name)
            }
            is HostDestination.Conversation -> {
                outState.putString(STATE_NAV_DESTINATION, "conversation")
                outState.putString(STATE_NAV_SIM, destination.simId)
                outState.putString(STATE_NAV_PEER, destination.peer)
                outState.putBoolean(STATE_NAV_NEW, destination.isNew)
            }
        }
    }

    private fun restoreNavigation(state: Bundle?): HostNavigationState {
        if (state == null) return HostNavigationState()
        val tab = runCatching { HostTab.valueOf(state.getString(STATE_NAV_TAB).orEmpty()) }.getOrDefault(HostTab.PHONE)
        val restored = when (state.getString(STATE_NAV_DESTINATION)) {
            "dialer" -> HostNavigationState(tab, HostDestination.Dialer)
            "conversation" -> HostNavigationState(
                HostTab.MESSAGES,
                HostDestination.Conversation(state.getString(STATE_NAV_SIM), state.getString(STATE_NAV_PEER).orEmpty(), state.getBoolean(STATE_NAV_NEW))
            )
            "settings" -> runCatching { SettingsSection.valueOf(state.getString(STATE_NAV_SECTION).orEmpty()) }.getOrNull()
                ?.let { HostNavigationState(tab, HostDestination.Settings(it)) } ?: HostNavigationState(tab)
            else -> HostNavigationState(tab, HostDestination.Home)
        }
        return restored.resized(state.getBoolean(STATE_NAV_TWO_PANES), twoPanes, callDestination)
    }

    /** A search typed on one of the phone's screens is still there on the other. */
    private fun moveSearch(fromTwoPanes: Boolean) {
        if (fromTwoPanes == twoPanes || navigation.destination != HostDestination.Dialer) return
        if (twoPanes) {
            if (dialerSearchQuery.isNotBlank()) callSearchQuery = dialerSearchQuery
            dialerSearchQuery = ""
        } else {
            dialerSearchQuery = callSearchQuery
            callSearchQuery = ""
        }
    }

    private fun focusedInputKey(): String? {
        val focused = currentFocus ?: return null
        return when {
            focused === composeRecipient -> "composeRecipient"
            focused === composeBody -> "composeBody"
            focused === dialPad.destination -> "callDestination"
            focused === searchEdit -> "search"
            focused === callSearchEdit -> "callSearch"
            focused === dialerSearchEdit -> "dialerSearch"
            else -> null
        }
    }

    private fun restoreInputFocusIfNeeded() {
        val key = restoreFocusedInput ?: return
        restoreFocusedInput = null
        val target = when (key) {
            "composeRecipient" -> composeRecipient
            "composeBody" -> composeBody
            "callDestination" -> dialPad.destination.takeIf { it.isAttachedToWindow }
            "search" -> searchEdit
            // Folding turns the search beside the dial pad into the one above it, and back.
            "callSearch" -> callSearchEdit ?: dialerSearchEdit
            "dialerSearch" -> dialerSearchEdit ?: callSearchEdit
            else -> null
        } ?: return
        target.requestFocus()
        if (restoreFocusedSelection in 0..target.length()) target.setSelection(restoreFocusedSelection)
        if (restoreImeVisible) {
            restoreImeVisible = false
            target.post { WindowCompat.getInsetsController(window, target).show(WindowInsetsCompat.Type.ime()) }
        }
    }

    private fun announceStatus(message: String) {
        if (!resumed || !::scaffold.isInitialized) return
        mainHandler.post {
            if (!resumed || statusMessage != message) return@post
            val snackbar = Snackbar.make(scaffold, message, Snackbar.LENGTH_LONG)
            // Above the docked pad's call button. The floating pad may be at the top, with no room above it.
            (dialPad.takeIf { it.isShown && !it.floating } ?: scaffold.navigation.takeIf { !twoPanes && it.isShown })?.let { snackbar.anchorView = it }
            snackbar.show()
        }
    }

    // ---- Pages ----

    private fun pageContent(top: Int = 4): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(top), dp(16), dp(24))
    }

    private fun column(id: Int = View.NO_ID): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        this.id = id
    }

    /** Keeps a bar at the top of its page, over the rows that scroll under it. */
    private fun pageHeader(bar: View): View = FrameLayout(this).apply {
        setPadding(dp(16), dp(8), dp(16), dp(8))
        setBackgroundColor(materialColor(com.google.android.material.R.attr.colorSurface))
        addView(bar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** Top app bar: the page title, after a back arrow where there is a page to go back to. */
    private fun topBar(titleText: String, subtitle: String? = null, extra: View? = null, titleId: Int = View.NO_ID): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(if (twoPanes) dp(4) else 0, 0, 0, 0)
        }
        if (!twoPanes) {
            bar.addView(MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
                id = R.id.screen_back
                setIconResource(R.drawable.call_ui_back)
                iconTint = android.content.res.ColorStateList.valueOf(materialColor(com.google.android.material.R.attr.colorOnSurface))
                iconSize = dp(24)
                iconPadding = 0
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                contentDescription = "返回"
                cornerRadius = dp(24)
                insetTop = 0
                insetBottom = 0
                minWidth = 0
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                setOnClickListener { navigate(navigation.goHome()) }
            }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = -dp(8); marginEnd = dp(4) })
        }
        extra?.let { bar.addView(it) }
        val titles = column()
        titles.addView(MaterialTextView(this).apply {
            id = titleId
            text = titleText
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge)
            setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurface))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            ViewCompat.setAccessibilityHeading(this, true)
        })
        subtitle?.let { titles.addView(HostUi.subtitle(this, it)) }
        bar.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = if (extra == null) 0 else dp(12)
            marginEnd = dp(8)
        })
        return pageHeader(bar)
    }

    private fun emptyState(message: String, icon: Int): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(16), dp(48), dp(16), dp(32))
        layoutParams = fullWidthParams()
        addView(HostUi.iconBadge(this@MainActivity, icon, 56).apply { val inset = dp(14); setPadding(inset, inset, inset, inset) },
            LinearLayout.LayoutParams(dp(56), dp(56)))
        addView(body(message, selectable = false).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) }, fullWidthParams())
    }

    private fun floatingButton(button: View, width: Int): View = FrameLayout(this).apply {
        addView(button, FrameLayout.LayoutParams(width, dp(56), Gravity.END).apply { marginEnd = dp(16); topMargin = dp(8); bottomMargin = dp(16) })
        clipChildren = false
        clipToPadding = false
    }

    // Phone

    /** Recent calls under one search for calls and people. Unfolded, the people are in the second pane. */
    private fun phoneHome(key: String): PanePage {
        val content = pageContent()
        val search = SearchBarView(this, "搜索姓名、拼音或号码", R.id.call_history_search, callSearchQuery) { typed ->
            callSearchQuery = typed
            callHistoryVisibleCount = 100
            renderPhoneContacts()
            renderCallHistoryRows()
            updateContactQuery()
        }
        callSearchEdit = search.input
        phoneStatusSlot = column().also(content::addView)
        phoneContactsList = column().also(content::addView)
        callHistoryRows = RowList(column(R.id.call_history_list).also(content::addView))
        shownPhoneStatus = null
        shownPhoneContacts = null
        renderPhoneStatus()
        renderPhoneContacts()
        renderCallHistoryRows(whole = opensFurtherDown(key))
        if (session == null) content.addView(pairingPrompt("完成配对后，通话记录会显示在这里。"))
        val open = if (twoPanes) null else floatingButton(FloatingActionButton(this).apply {
            id = R.id.dialer_open
            setImageResource(R.drawable.host_action_dial)
            contentDescription = "拨号"
            backgroundTintList = android.content.res.ColorStateList.valueOf(materialColor(com.google.android.material.R.attr.colorPrimaryContainer))
            imageTintList = android.content.res.ColorStateList.valueOf(materialColor(com.google.android.material.R.attr.colorOnPrimaryContainer))
            setOnClickListener { navigate(navigation.openDialer()) }
        }, dp(56))
        return PanePage(key, content, header = pageHeader(search), footer = open, stays = true,
            refresh = {
                renderPhoneStatus()
                renderPhoneContacts()
                renderCallHistoryRows()
                true
            },
            onGone = {
                callSearchEdit = null
                phoneStatusSlot = null
                phoneContactsList = null
                callHistoryRows = null
            })
    }

    /** A page that opens where it was being read needs its rows down to there. */
    private fun opensFurtherDown(key: String): Boolean = (readingPositions[key] ?: 0) > 0

    /** What the user should know before calling: a call in progress, the old phone's state, settings still on their way. */
    private fun renderPhoneStatus() {
        val slot = phoneStatusSlot ?: return
        val call = CallRuntime.currentSession?.takeIf { isLiveCallPhase(it.phase) }
        val caller = call?.remoteNumber?.takeIf(String::isNotBlank)?.let { contactName(it) ?: it }
        val gatewayStatus = if (session == null) null else presentGateway()
        val reception = ReceptionV2.describe(ReceptionV2.status(this))
        val shown = listOf(call?.callId, caller, gatewayStatus, reception)
        if (shown == shownPhoneStatus) return
        shownPhoneStatus = shown
        slot.removeAllViews()
        if (call != null) {
            slot.addView(HostUi.tile(this, HostUi.Position.SINGLE, "返回通话",
                summary = caller,
                icon = R.drawable.call_ui_phone, trailing = HostUi.chevron(this),
                fillAttr = com.google.android.material.R.attr.colorPrimaryContainer,
                onClick = { showCall(call.callId) }), fullWidthParams(top = 4, bottom = 8))
        }
        if (gatewayStatus != null) slot.addView(gatewayStatusCard(compact = true, gatewayStatus))
        if (reception != null) slot.addView(caption(reception))
    }

    /** Matching people above the calls; with a second pane they are found there instead. */
    private fun renderPhoneContacts() {
        val list = phoneContactsList ?: return
        val query = callSearchQuery.trim()
        val matches = if (twoPanes || query.isEmpty()) emptyList()
        else ContactDirectory.filter(contactPeople, query).flatMap { it.numbers }.take(6)
        if (matches == shownPhoneContacts) return
        shownPhoneContacts = matches
        list.removeAllViews()
        if (matches.isEmpty()) return
        list.addView(HostUi.groupHeader(this, "联系人"))
        matches.forEachIndexed { index, entry ->
            list.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(64)
                setPadding(dp(16), dp(10), dp(16), dp(10))
                val position = HostUi.position(index, matches.size)
                background = HostUi.tileBackground(this@MainActivity, position)
                layoutParams = HostUi.tileParams(this@MainActivity, position)
                isClickable = true
                isFocusable = true
                setOnClickListener { pickNumber(entry) }
                addView(HostUi.avatar(this@MainActivity, entry.name, entry.normalizedNumber ?: entry.number),
                    LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(16) })
                val texts = column()
                texts.addView(HostUi.title(this@MainActivity, entry.name))
                texts.addView(HostUi.subtitle(this@MainActivity, entry.number))
                addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            })
        }
    }

    /** Puts a found number on the dial pad: the search has done its work. */
    private fun pickNumber(entry: ContactEntry) {
        callDestination = normalizeDialNumber(entry.normalizedNumber?.takeIf(String::isNotBlank) ?: entry.number)
        if (scaffold.keyboardVisible) hideKeyboard()
        dialerSearchEdit?.text?.clear()
        if (twoPanes) callSearchEdit?.text?.clear()
        padLayer?.expand()
        if (twoPanes) updateDialPad() else {
            navigate(navigation.openDialer())
            updateDialPad()
        }
        updateContactQuery()
    }

    /** [whole]: every row at once, rather than a screenful now and the rest right after. */
    private fun renderCallHistoryRows(whole: Boolean = false) {
        val list = callHistoryRows ?: return
        val query = callSearchQuery.trim()
        if (callHistoryOnce.first !== callHistory) callHistoryOnce = callHistory to CallHistoryCache.collapseForks(callHistory)
        val calls = callHistoryOnce.second.filter { call ->
            query.isEmpty() || listOfNotNull(call.from, call.to, call.reason).any { it.contains(query, ignoreCase = true) } ||
                contactName(remoteNumber(call))?.let { ContactDirectory.nameMatches(it, query) } == true
        }
        val today = java.time.LocalDate.now()
        val rows = ArrayList<RowList.Row>()
        if (calls.isEmpty()) {
            val message = if (query.isEmpty()) "暂无通话记录" else "没有匹配的通话记录"
            rows += RowList.Row(message) { emptyState(message, R.drawable.host_nav_phone) }
        }
        // Google Phone groups recents by day: 今天 / 昨天 / 更早.
        calls.take(callHistoryVisibleCount).groupBy { dayGroup(it.createdAt) }.forEach { (header, day) ->
            rows += RowList.Row(header) { HostUi.groupHeader(this, header) }
            day.forEachIndexed { index, call ->
                val position = HostUi.position(index, day.size)
                rows += RowList.Row(listOf(call, contactName(remoteNumber(call)), slotOf(call), position, today)) { callHistoryRow(call, position) }
            }
        }
        val furtherHere = calls.size > callHistoryVisibleCount
        if (furtherHere || callHistoryCursor != null) {
            val label = if (callHistoryLoading) "正在载入…" else "更早通话"
            rows += RowList.Row(label to furtherHere) {
                smallButton(label).apply {
                    isEnabled = !callHistoryLoading
                    layoutParams = fullWidthParams(top = 12)
                    setOnClickListener {
                        callHistoryVisibleCount += 100
                        if (furtherHere) renderCallHistoryRows() else loadMoreCallHistory()
                    }
                }
            }
        }
        list.show(rows, whole)
    }

    private fun slotOf(call: RemoteCall): Int? = sims.firstOrNull { it.simId == call.simId }?.slotIndex

    private fun remoteNumber(call: RemoteCall): String =
        (if (call.direction in setOf("incoming", "inbound")) call.from else call.to).orEmpty()

    private fun callHistoryRow(call: RemoteCall, position: HostUi.Position): View {
        val incoming = call.direction in setOf("incoming", "inbound")
        val number = remoteNumber(call)
        val missed = call.state == "ended" && incoming && call.answeredAt == null && call.reason != "answered_elsewhere"
        val note = when {
            call.reason == "answered_elsewhere" -> "其他设备已接听"
            missed -> "未接来电"
            call.state != "ended" -> "进行中"
            else -> null
        }
        val name = contactName(number)
        return PhoneRowView(
            context = this,
            name = name ?: number.ifBlank { "未知号码" },
            detail = listOfNotNull(
                note,
                slotOf(call)?.let { "SIM ${it + 1}" },
                formatCallTime(call.createdAt),
            ).joinToString(" · "),
            missed = missed,
            direction = when {
                missed -> PhoneRowView.Direction.MISSED
                incoming -> PhoneRowView.Direction.INCOMING
                else -> PhoneRowView.Direction.OUTGOING
            },
            avatarName = name,
            avatarKey = number,
            position = position,
            onOpen = { openCall(call) },
            onCall = { quickDial(call) },
        ).apply { id = R.id.call_history_item }
    }

    /**
     * Everyone in the phone book, narrowed by the search or, without one, by
     * what is on the dial pad. Folded, the pad is docked under the list and
     * gives its place to the keyboard while a name is typed; unfolded it floats.
     */
    private fun dialerPage(key: String): PanePage {
        val content = pageContent()
        val granted = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val list = column(R.id.dialer_contact_list)
        dialerContactsList = list
        if (granted) {
            attachContactPicker(list, contactQuery()) { _, entry -> pickNumber(entry) }
        } else {
            list.addView(emptyState("允许访问联系人以查找姓名和号码。", R.drawable.ic_ui_contacts))
            list.addView(smallButton("允许访问联系人").apply {
                setOnClickListener { requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQUEST_CONTACTS) }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL })
        }
        content.addView(list)
        val header = if (twoPanes) topBar("联系人") else {
            val search = SearchBarView(this, "搜索姓名、拼音或号码", R.id.dialer_search, dialerSearchQuery,
                onBack = { navigate(navigation.goHome()) }) { typed ->
                dialerSearchQuery = typed
                updateContactQuery()
            }
            dialerSearchEdit = search.input
            pageHeader(search)
        }
        return PanePage(key, content, header = header,
            footer = dialPad.takeUnless { it.floating },
            footerYieldsToKeyboard = true,
            // Beside the calls it is part of the phone tab.
            stays = twoPanes,
            refresh = {
                // A new message borrows the picker for its recipient.
                val whole = granted == (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) &&
                    (!granted || contactPicker?.parent === list)
                if (whole) updateContactQuery()
                whole
            },
            onGone = {
                dialerSearchEdit = null
                dialerContactsList = null
            })
    }

    private fun contactQuery(): String = (if (twoPanes) callSearchQuery else dialerSearchQuery).ifBlank { callDestination }

    private fun updateContactQuery() {
        contactPicker?.takeIf { it.parent != null && it.parent === dialerContactsList }?.setQuery(contactQuery())
    }

    /** SIM choice, readiness and number of the dial pad, wherever it is. */
    private fun updateDialPad() {
        if (scaffold.padLayer == null && dialPad.parent == null) return
        // Removed SIMs remain in the cache for history, but are no longer
        // choices for a new call, even when a replacement uses the same slot.
        val lines = sims.filter { it.isCurrent }.sortedBy { it.slotIndex }
        selectedSimId = DialerSimChoice.choose(selectedSimId, CallPreferences(this).lastDialSim, lines)
        dialPad.setSims(lines, selectedSimId)
        val readiness = callReadiness()
        dialPad.setReadiness(readiness.ready, readiness.blocker ?: readiness.hint)
        dialPad.number = callDestination
        showMatchedContact()
        if (session != null && callServerAvailable == null) refreshCallAvailability()
    }

    private fun showMatchedContact() = dialPad.setMatchedName(contactName(callDestination))

    // Messages

    private fun messagesHome(key: String): PanePage {
        val content = pageContent()
        val search = SearchBarView(this, "搜索短信", R.id.sms_search, searchQuery) { typed ->
            searchQuery = typed
            smsThreadVisibleCount = 100
            renderSmsThreads()
        }
        searchEdit = search.input
        messagesStatusSlot = column().also(content::addView)
        smsThreadRows = RowList(column(R.id.sms_thread_list).also(content::addView))
        shownMessagesStatus = null
        renderMessagesStatus()
        renderSmsThreads(whole = opensFurtherDown(key))
        // Google Messages: an extended "start chat" button that makes itself small while one reads on.
        val compose = ExtendedFloatingActionButton(this).apply {
            id = R.id.sms_compose_fab
            text = "写短信"
            setIconResource(R.drawable.host_action_compose)
            contentDescription = "写短信"
            backgroundTintList = android.content.res.ColorStateList.valueOf(materialColor(com.google.android.material.R.attr.colorPrimaryContainer))
            val onContainer = android.content.res.ColorStateList.valueOf(materialColor(com.google.android.material.R.attr.colorOnPrimaryContainer))
            iconTint = onContainer
            setTextColor(onContainer)
            setOnClickListener { openNewConversation() }
        }
        return PanePage(key, content, header = pageHeader(search), footer = floatingButton(compose, ViewGroup.LayoutParams.WRAP_CONTENT),
            stays = true,
            refresh = {
                renderMessagesStatus()
                renderSmsThreads()
                true
            },
            onGone = {
                searchEdit = null
                smsThreadRows = null
                messagesStatusSlot = null
            },
            onScroll = { by -> if (by > 0) compose.shrink() else if (by < 0) compose.extend() })
    }

    private fun renderMessagesStatus() {
        val slot = messagesStatusSlot ?: return
        val status = if (session == null) null else presentGateway()
        if (status != null && status == shownMessagesStatus) return
        shownMessagesStatus = status
        slot.removeAllViews()
        if (status != null) slot.addView(gatewayStatusCard(compact = true, status))
    }

    /** What the conversations are made of; equal sources give equal conversations. */
    private data class SmsThreadSource(
        val database: ClientDatabase,
        val revision: Long,
        val simIds: List<String>,
        val simCountries: Map<String, String>,
        val fallbackCountry: String?,
    ) {
        fun build(): List<SmsThread> = SmsThreadIndex.build(simIds.flatMap(database::loadMessages) + database.loadMessages(null)) { simId ->
            SmsPeerKey.countryFor(simId, simCountries, fallbackCountry)
        }
    }

    private fun smsThreadSource() =
        SmsThreadSource(database, database.messagesRevision, sims.map { it.simId }, SmsPeerKey.simCountries(sims), hostCountryIso())

    /** Every conversation, read again only when a message changed; searching only filters them in memory. */
    private fun smsThreads(): List<SmsThread> {
        val source = smsThreadSource()
        smsThreadCache?.takeIf { it.first == source }?.let { return it.second }
        return source.build().also { smsThreadCache = source to it }
    }

    /** Has the conversations ready before their tab is opened: reading some thousand messages takes longer than a tap should. */
    private fun prepareSmsThreads() {
        if (session == null) return
        val source = smsThreadSource()
        if (smsThreadCache?.first == source) return
        runCatching {
            threadsExecutor.execute {
                val threads = runCatching(source::build).getOrNull() ?: return@execute
                mainHandler.post { if (!isDestroyed && source == smsThreadSource()) smsThreadCache = source to threads }
            }
        }
    }

    private fun renderSmsThreads(whole: Boolean = false) {
        val list = smsThreadRows ?: return
        if (session == null) {
            list.show(listOf(RowList.Row("unpaired") { pairingPrompt("完成配对后可在这里收发短信。") }))
            return
        }
        val allThreads = smsThreads()
        val query = searchQuery.trim()
        val threads = if (query.isEmpty()) allThreads else SmsThreadIndex.filter(allThreads, query).toSet().let { found ->
            allThreads.filter { thread -> thread in found || contactName(thread.peer)?.let { ContactDirectory.nameMatches(it, query) } == true }
        }
        val open = (navigation.destination as? HostDestination.Conversation)?.takeIf { twoPanes }
        val openKey = open?.let { SmsThreadIndex.key(it.peer, smsCountryLookup()(it.simId)) }
        val visible = threads.take(smsThreadVisibleCount)
        val today = java.time.LocalDate.now()
        val rows = ArrayList<RowList.Row>()
        if (threads.isEmpty()) {
            val message = if (query.isEmpty()) "暂无短信对话" else "没有匹配的短信"
            rows += RowList.Row(message) { emptyState(message, R.drawable.host_nav_sms) }
        }
        visible.forEachIndexed { index, thread ->
            val position = HostUi.position(index, visible.size)
            val selected = open != null && thread.simId == open.simId && thread.key == openKey
            rows += RowList.Row(listOf(thread.simId, thread.key, thread.peer, thread.latest, contactName(thread.peer),
                simBadgeLabel(thread.simId), position, selected, today)) { smsThreadRow(thread, position, selected) }
        }
        if (threads.size > visible.size) {
            rows += RowList.Row("更多会话") {
                smallButton("更多会话").apply {
                    layoutParams = fullWidthParams(top = 12)
                    setOnClickListener { smsThreadVisibleCount += 100; renderSmsThreads() }
                }
            }
        }
        list.show(rows, whole)
    }

    private fun smsThreadRow(thread: SmsThread, position: HostUi.Position, selected: Boolean): View {
        val row = LinearLayout(this).apply {
            id = R.id.sms_thread_item
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(76)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = HostUi.tileBackground(this@MainActivity, position, if (selected) com.google.android.material.R.attr.colorSecondaryContainer
                else com.google.android.material.R.attr.colorSurfaceContainer)
            layoutParams = HostUi.tileParams(this@MainActivity, position)
            isClickable = true
            isFocusable = true
            isSelected = selected
            setOnClickListener {
                selectedSimId = thread.simId
                navigate(navigation.openConversation(thread.simId, thread.key))
            }
        }
        val name = contactName(thread.peer)
        row.addView(HostUi.avatar(this, name, thread.key, 48), LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(16) })
        val textColumn = column()
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(MaterialTextView(this).apply {
            text = name ?: thread.peer
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
            setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurface))
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(MaterialTextView(this).apply {
            id = R.id.sms_thread_sim_badge
            text = simBadgeLabel(thread.simId)
            contentDescription = text.toString()
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelSmall)
            setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(materialColor(com.google.android.material.R.attr.colorSurfaceContainerHighest))
            }
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8); marginEnd = dp(8) })
        top.addView(MaterialTextView(this).apply {
            text = formatHistoryTime(thread.latest.createdAt)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium)
            setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        })
        textColumn.addView(top)
        val summary = thread.latest.text.replace('\n', ' ').trim().ifBlank { SmsStatus.display(thread.latest.status) }
        val prefix = if (thread.latest.direction == "inbound") "" else "你："
        textColumn.addView(HostUi.subtitle(this, prefix + summary.take(90)).apply { setPadding(0, dp(2), 0, 0) })
        row.addView(textColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return row
    }

    /** The second pane before a conversation is chosen. */
    private fun conversationPlaceholder(key: String): PanePage {
        val content = pageContent().apply { gravity = Gravity.CENTER }
        content.addView(emptyState(if (session == null) "配对后，选中的会话会显示在这里。" else "选择一个会话，或写一条新短信。", R.drawable.ic_ui_chat)
            .apply { id = R.id.detail_placeholder })
        return PanePage(key, content, refresh = { true })
    }

    private fun conversationPage(key: String, route: HostDestination.Conversation): PanePage {
        if (route.simId != null && selectedSimId != route.simId) selectedSimId = route.simId
        // route.peer is a thread key or a typed recipient; both compare by key.
        val countryIso = smsCountryLookup()(route.simId)
        val routeKey = if (route.peer.isBlank()) "" else SmsThreadIndex.key(route.peer, countryIso)
        val headerText = if (routeKey.isBlank()) "新短信" else SmsPeerKey.display(routeKey, countryIso)
        val name = if (routeKey.isBlank()) null else contactName(headerText)
        val header = topBar(name ?: headerText, subtitle = headerText.takeIf { name != null }, titleId = R.id.sms_thread_header,
            extra = if (routeKey.isBlank()) null else
                HostUi.avatar(this, name, routeKey, 40).apply { layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)) })
        val content = pageContent()

        val recipient = if (route.isNew) {
            // A name finds the contact, a number is used as typed, as in the dialer.
            val recipientField = inputField("收件人姓名或号码",
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME)
            (recipientField.editText as TextInputEditText).apply {
                id = R.id.sms_recipient
                setSingleLine(true)
            }.also { content.addView(recipientField) }
        } else null
        val recipientContacts = if (route.isNew) column(R.id.sms_recipient_contacts).also { content.addView(it) } else null
        val line = sims.firstOrNull { it.simId == selectedSimId }
        val savedDraft = line?.let { database.loadDraft(it.simId) }
        val transferred = composerTransfer
        val draftMatches = savedDraft != null && (savedDraft.recipient == route.peer ||
            (routeKey.isNotBlank() && SmsThreadIndex.key(savedDraft.recipient, countryIso) == routeKey))
        val savedBody = transferred?.second ?: if (route.isNew || draftMatches) savedDraft?.text.orEmpty() else ""
        bindingDraft = true
        recipient?.setText(transferred?.first ?: savedDraft?.recipient.orEmpty())

        val messages = column(R.id.sms_conversation_list)
        smsConversationList = messages
        content.addView(messages)
        shownConversation = null
        renderConversationMessages(route, routeKey, countryIso)
        if (recipient != null && recipientContacts != null) bindRecipientContacts(recipient, recipientContacts)

        // Google Messages: SIM switch, a pill-shaped text box and a round send button in one row.
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            setPadding(dp(12), dp(8), dp(12), dp(12))
            setBackgroundColor(materialColor(com.google.android.material.R.attr.colorSurface))
        }
        val simButton = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonTonalStyle).apply {
            id = R.id.sms_thread_sim_selector
            text = line?.let { "SIM ${it.slotIndex + 1}" } ?: "SIM"
            contentDescription = line?.let { "发送线路 SIM ${it.slotIndex + 1} · ${it.label}，点按切换" } ?: "选择 SIM 卡"
            isAllCaps = false
            setIconResource(R.drawable.ic_ui_sim)
            iconSize = dp(18)
            iconPadding = dp(4)
            cornerRadius = dp(24)
            minWidth = 0
            minimumWidth = 0
            insetTop = 0
            insetBottom = 0
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener { chooseConversationSim(route) }
        }
        simButton.isEnabled = sims.isNotEmpty()
        composer.addView(simButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52)).apply { marginEnd = dp(8) })
        val bodyInput = TextInputEditText(this).apply {
            id = R.id.sms_body
            hint = "短信"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = HostUi.pill(this@MainActivity)
            minHeight = dp(52)
            minLines = 1
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(20), dp(12), dp(20), dp(12))
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
            setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurface))
            setHintTextColor(materialColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
            setText(savedBody)
        }
        composerTransfer = null
        composeRecipient = recipient
        composeBody = bodyInput
        draftSimId = selectedSimId
        draftPeer = route.peer
        bindingDraft = false
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateSendButtonState()
                saveVisibleDraft()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        }
        recipient?.addTextChangedListener(watcher)
        bodyInput.addTextChangedListener(watcher)
        composer.addView(bodyInput, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val send = MaterialButton(this).apply {
            id = R.id.sms_thread_send
            contentDescription = "发送"
            setIconResource(R.drawable.ic_ui_send)
            iconSize = dp(22)
            iconPadding = 0
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            cornerRadius = dp(26)
            insetTop = 0
            insetBottom = 0
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            Motion.press(this)
            setOnClickListener {
                val selected = sims.firstOrNull { it.simId == selectedSimId }
                if (selected == null) {
                    showToast("请选择 SIM 卡。")
                    return@setOnClickListener
                }
                if (recipient != null) {
                    val typed = recipient.text?.toString().orEmpty()
                    val number = resolveRecipient(typed)
                    if (number == null) {
                        showToast("请从联系人中选择收件人，或输入号码。")
                        return@setOnClickListener
                    }
                    if (number != typed) recipient.setText(number)
                }
                confirmSend(selected, recipient?.text?.toString() ?: route.peer, bodyInput.text?.toString().orEmpty())
            }
        }
        smsThreadSendButton = send
        composer.addView(send, LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginStart = dp(8) })
        updateSendButtonState()
        val shownLine = line
        return PanePage(key, content, header = header, footer = composer, startAtEnd = !route.isNew,
            refresh = {
                // Another line, name or number format changes more than the messages.
                val current = sims.firstOrNull { it.simId == selectedSimId }
                val same = composerTransfer == null && draftSimId == selectedSimId && current?.simId == shownLine?.simId &&
                    current?.slotIndex == shownLine?.slotIndex && current?.label == shownLine?.label &&
                    smsCountryLookup()(route.simId) == countryIso && (routeKey.isBlank() || contactName(headerText) == name) &&
                    (recipientContacts == null || (contactPicker?.parent === recipientContacts) ==
                        (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED))
                if (same) {
                    simButton.isEnabled = sims.isNotEmpty()
                    renderConversationMessages(route, routeKey, countryIso)
                    updateSendButtonState()
                }
                same
            },
            onGone = {
                composeRecipient = null
                composeBody = null
                smsConversationList = null
                smsThreadSendButton = null
                recipientContactsUpdate = null
            })
    }

    private fun renderConversationMessages(route: HostDestination.Conversation, routeKey: String, countryIso: String?) {
        val list = smsConversationList ?: return
        val records = if (routeKey.isBlank()) emptyList() else {
            val peerKeys = HashMap<String, String>()
            (if (route.simId == null) database.loadMessages(null) else database.loadMessages(route.simId))
                .filter { peerKeys.getOrPut(it.peerAddress()) { SmsThreadIndex.key(it.peerAddress(), countryIso) } == routeKey }
                .sortedBy { timestampMillis(it.createdAt) }
        }
        val before = shownConversation
        val shown = records to smsConversationVisibleCount
        if (shown == before) return
        shownConversation = shown
        list.removeAllViews()
        if (records.isEmpty()) {
            if (!route.isNew) list.addView(emptyState(if (route.simId == null) "此对话的 SIM 卡未知。选择线路后才能发送。" else "开始对话", R.drawable.ic_ui_chat))
            return
        }
        val visibleRecords = records.takeLast(smsConversationVisibleCount)
        if (records.size > visibleRecords.size) {
            val earlier = smallButton("较早短信")
            earlier.setOnClickListener { smsConversationVisibleCount += 100; renderCurrentScreen() }
            list.addView(earlier)
        }
        var previousDay: String? = null
        visibleRecords.forEach { message ->
            val day = conversationDay(message.createdAt)
            if (day != previousDay) {
                list.addView(MaterialTextView(this).apply {
                    text = day
                    gravity = Gravity.CENTER
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium)
                    setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
                    setPadding(0, dp(16), 0, dp(8))
                }, fullWidthParams())
                previousDay = day
            }
            list.addView(conversationMessage(message))
        }
        if (before != null && records.size > before.first.size && records.last() !in before.first) {
            list.getChildAt(list.childCount - 1)?.let { Motion.rise(it, 24f) }
        }
    }

    // Settings

    private fun defaultSettingsSection(): SettingsSection = SettingsSection.SERVER

    /** The old phone's state, then where everything else is; details are one tap further. */
    private fun settingsHome(key: String): PanePage {
        val content = pageContent(top = 0)
        content.addView(MaterialTextView(this).apply {
            text = "设置"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_HeadlineMedium)
            setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurface))
            setPadding(dp(4), dp(20), dp(8), dp(12))
            ViewCompat.setAccessibilityHeading(this, true)
        })
        val shownMessage = settingsMessage
        if (session == null && !twoPanes) addPairing(content)
        val rest = column().also(content::addView)
        fillSettingsHome(rest)
        return PanePage(key, content, refresh = {
            // A new message belongs above the pairing form, whose text must otherwise stay as typed.
            if (session == null && !twoPanes && shownMessage != settingsMessage) false else {
                rest.removeAllViews()
                fillSettingsHome(rest)
                true
            }
        })
    }

    private fun fillSettingsHome(content: LinearLayout) {
        if (session != null) content.addView(gatewayStatusCard(compact = false))
        val open = when (val destination = navigation.destination) {
            is HostDestination.Settings -> destination.section
            else -> defaultSettingsSection()
        }.takeIf { twoPanes }
        val sections = SettingsSection.values().filter { section ->
            when (section) {
                SettingsSection.SERVER -> session != null || twoPanes
                SettingsSection.DEVICES -> session != null
                else -> true
            }
        }
        if (session == null) content.addView(HostUi.groupHeader(this, "本机"))
        sections.forEachIndexed { index, section ->
            content.addView(HostUi.tile(this, HostUi.position(index, sections.size), settingsTitle(section),
                summary = settingsSummary(section), icon = settingsIcon(section),
                trailing = if (twoPanes) null else HostUi.chevron(this),
                fillAttr = if (section == open) com.google.android.material.R.attr.colorSecondaryContainer
                    else com.google.android.material.R.attr.colorSurfaceContainer,
                onClick = { navigate(navigation.openSettings(section)) }).apply {
                id = settingsTileId(section)
                isSelected = section == open
            })
        }
        content.addView(HostUi.groupHeader(this, "备份"))
        content.addView(HostUi.tile(this, HostUi.Position.FIRST, "全量备份与恢复",
            icon = R.drawable.ic_ui_archive,
            trailing = HostUi.chevron(this),
            onClick = { startActivity(Intent(this, com.callagent.host.backup.HostFullBackupActivity::class.java)) }
        ).apply { id = R.id.full_backup_entry })
        content.addView(HostUi.tile(this, HostUi.Position.LAST, "短信备份与归档",
            icon = R.drawable.ic_ui_archive,
            trailing = HostUi.chevron(this),
            onClick = { startActivity(Intent(this, com.callagent.host.backup.HostSmsBackupActivity::class.java)) }
        ).apply {
            id = R.id.sms_backup_archive_entry
            contentDescription = "短信备份与归档"
        })
    }

    private fun settingsTileId(section: SettingsSection): Int = when (section) {
        SettingsSection.SERVER -> R.id.settings_section_server
        SettingsSection.DEVICES -> R.id.settings_section_devices
        SettingsSection.RECEPTION -> R.id.settings_section_reception
        SettingsSection.PERMISSIONS -> R.id.settings_section_permissions
        SettingsSection.DIAGNOSTICS -> R.id.settings_section_diagnostics
    }

    private fun settingsTitle(section: SettingsSection): String = when (section) {
        SettingsSection.SERVER -> if (session == null) "服务器与配对" else "服务器与节点"
        SettingsSection.DEVICES -> "已配对设备"
        SettingsSection.RECEPTION -> "接收与省电"
        SettingsSection.PERMISSIONS -> "通知与权限"
        SettingsSection.DIAGNOSTICS -> "诊断"
    }

    private fun settingsIcon(section: SettingsSection): Int = when (section) {
        SettingsSection.SERVER -> R.drawable.ic_ui_server
        SettingsSection.DEVICES -> R.drawable.ic_ui_device
        SettingsSection.RECEPTION -> R.drawable.ic_ui_reception
        SettingsSection.PERMISSIONS -> R.drawable.ic_ui_notifications
        SettingsSection.DIAGNOSTICS -> R.drawable.ic_ui_diagnostics
    }

    /** The one thing about a section worth knowing without opening it. */
    private fun settingsSummary(section: SettingsSection): String = when (section) {
        SettingsSection.SERVER -> session?.let { paired ->
            val nodes = HostNodes.nodes(this).size
            HostNodes.hostLabel(paired.apiBaseUrl) + if (nodes >= 2) " · 共 $nodes 个节点" else ""
        } ?: "尚未配对"
        SettingsSection.DEVICES -> pairedHosts.count { it.inUse(System.currentTimeMillis()) }
            .takeIf { pairedHostsAvailable == true && it > 0 }?.let { "$it 台设备" } ?: "查看与解除配对"
        SettingsSection.RECEPTION -> session?.let { paired ->
            val calls = CallPreferences(this).enabledFor(paired)
            val sms = runCatching { HostBackgroundRuntime.snapshot(this) }.getOrNull()?.enabled == true
            when {
                calls && sms -> "后台接收来电和短信"
                calls -> "后台只接收来电"
                sms -> "后台只接收短信"
                else -> "后台不接收"
            }
        } ?: if (com.callagent.host.calls.StandbyPowerPolicy.sleepyListening(this)) "省电接听已开启" else "省电接听已关闭"
        SettingsSection.PERMISSIONS -> missingPermissions().let { missing ->
            if (missing.isEmpty()) "全部已允许" else "${missing.joinToString("、")}未允许"
        }
        SettingsSection.DIAGNOSTICS -> if (session == null) "待机统计、运行日志" else "测试通话、待机统计、运行日志"
    }

    private fun missingPermissions(): List<String> {
        val status = runCatching { HostBackgroundRuntime.snapshot(this) }.getOrNull()
        return listOfNotNull(
            "通知".takeIf { status?.notificationsEnabled != true },
            "全屏来电".takeIf { Build.VERSION.SDK_INT >= 34 && !CallNotificationManager.fullScreenAllowed(this) },
            "电池豁免".takeIf { status?.batteryExempt != true },
            "联系人".takeIf { checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED },
        )
    }

    private fun settingsPage(key: String, section: SettingsSection): PanePage {
        val content = pageContent()
        val shownMessage = settingsMessage
        if (session == null && section == SettingsSection.SERVER) {
            addPairing(content)
            return PanePage(key, content, header = topBar(settingsTitle(section)), refresh = { shownMessage == settingsMessage })
        }
        settingsMessage?.let { content.addView(messageCard(it, error = true)) }
        val refresh: () -> Boolean = when (section) {
            SettingsSection.SERVER -> addServerSettings(content)
            SettingsSection.DEVICES -> addDeviceSettings(content)
            SettingsSection.RECEPTION -> addReceptionSettings(content)
            SettingsSection.PERMISSIONS -> {
                val tiles = column().also(content::addView)
                addPermissionSettings(tiles)
                ({ tiles.removeAllViews(); addPermissionSettings(tiles); true })
            }
            SettingsSection.DIAGNOSTICS -> { addDiagnosticSettings(content); { true } }
        }
        return PanePage(key, content, header = topBar(settingsTitle(section)),
            refresh = { shownMessage == settingsMessage && refresh() },
            onGone = {
                backgroundSwitch = null
                backgroundSummary = null
                backgroundRestartButton = null
            })
    }

    private fun addPairing(content: LinearLayout) {
        settingsMessage?.let { content.addView(messageCard(it, error = true)) }
        content.addView(HostUi.groupHeader(this, "服务器与配对").apply { id = R.id.settings_pairing_section })
        val form = column().apply {
            setPadding(dp(16), dp(16), dp(16), dp(12))
            background = HostUi.tileBackground(this@MainActivity, HostUi.Position.SINGLE)
            layoutParams = HostUi.tileParams(this@MainActivity, HostUi.Position.SINGLE)
        }
        form.addView(body("连接服务器以使用远程电话和短信。", selectable = false))
        addPairingForm(form)
        content.addView(form)
    }

    /** Returns how to bring the page up to date; false from it asks for a rebuild. */
    private fun addServerSettings(content: LinearLayout): () -> Boolean {
        content.addView(HostUi.tile(this, HostUi.Position.SINGLE,
            title = session?.apiBaseUrl.orEmpty(),
            summary = "账号 ${shortId(session?.ownerId.orEmpty())}",
            icon = R.drawable.ic_ui_server))
        addServerNodes(content)
        val shownUrl = session?.apiBaseUrl
        return update@{
            if (session?.apiBaseUrl != shownUrl) return@update false
            val nodes = HostNodes.nodes(this)
            val nodeList = content.findViewById<NodeListView>(R.id.settings_node_list)
            val pushTile = content.findViewById<View>(R.id.settings_node_push)
            if (nodes.size >= 2) {
                nodeList != null && nodeList.submit(serverNodeRows(nodes))
            } else {
                val instance = session?.sessionInstanceId
                if (nodeList != null || (pushTile == null) != (instance == null)) return@update false
                if (pushTile != null && instance != null) replaceInParent(pushTile, singleNodePushTile(instance))
                true
            }
        }
    }

    private fun addDeviceSettings(content: LinearLayout): () -> Boolean {
        val devices = column(R.id.settings_device_list).also(content::addView)
        fillPairedDevices(devices)
        content.addView(HostUi.groupHeader(this, "此手机"))
        content.addView(HostUi.tile(this, HostUi.Position.SINGLE, "解除此手机配对",
            icon = R.drawable.ic_ui_link_off,
            onClick = { confirmUnpair() }).apply {
            id = R.id.settings_unpair
            (getChildAt(1) as? LinearLayout)?.getChildAt(0)?.let { (it as? TextView)?.setTextColor(materialColor(androidx.appcompat.R.attr.colorError)) }
        })
        return {
            devices.removeAllViews()
            fillPairedDevices(devices)
            true
        }
    }

    private fun addReceptionSettings(content: LinearLayout): () -> Boolean {
        val pairedSession = session
        val incomingToggle = if (pairedSession == null) null else {
            content.addView(HostUi.groupHeader(this, "后台接收"))
            addBackgroundReceptionSettings(content, pairedSession)
        }
        content.addView(HostUi.groupHeader(this, "省电"))
        val power = column().also(content::addView)
        addPowerSettings(power)
        return {
            power.removeAllViews()
            addPowerSettings(power)
            if (pairedSession != null && incomingToggle != null) {
                // Moving the switch to what is already saved asks for nothing.
                incomingToggle.isChecked = CallPreferences(this).enabledFor(pairedSession)
                refreshBackgroundStatus()
            }
            true
        }
    }

    private fun addBackgroundReceptionSettings(content: LinearLayout, pairedSession: HostSession): MaterialSwitch {
        val incomingToggle = MaterialSwitch(this).apply {
            id = R.id.settings_incoming_calls
            contentDescription = "后台来电接收"
            isSaveEnabled = false
            isChecked = CallPreferences(this@MainActivity).enabledFor(pairedSession)
        }
        incomingToggle.setOnCheckedChangeListener { _, checked ->
            if (checked == CallPreferences(this).enabledFor(pairedSession)) return@setOnCheckedChangeListener
            val accepted = if (checked) {
                CallRuntime.enableForegroundListening(this@MainActivity)
            } else {
                CallRuntime.disableForegroundListening(this@MainActivity, byUser = true)
                true
            }
            if (!accepted && checked) showToast("无法启动后台来电接收。")
        }
        content.addView(HostUi.tile(this, HostUi.Position.FIRST, "后台来电接收",
            summary = "关闭后仍可主动拨号和收发短信",
            icon = R.drawable.host_nav_phone,
            trailing = incomingToggle,
            onClick = { incomingToggle.isChecked = !incomingToggle.isChecked }))

        val syncStatus = runCatching { HostBackgroundRuntime.snapshot(this) }.getOrNull()
        val syncToggle = MaterialSwitch(this).apply {
            id = R.id.settings_background_sync
            contentDescription = "后台短信同步"
            isSaveEnabled = false
            isChecked = syncStatus?.enabled == true
        }
        syncToggle.setOnCheckedChangeListener { _, checked ->
            val accepted = runCatching { HostBackgroundRuntime.setEnabled(this@MainActivity, checked) }.getOrDefault(false)
            if (!accepted) showToast(if (checked) "后台同步无法启动，请检查通知权限。" else "无法停止后台同步。")
            refreshBackgroundStatus()
        }
        content.addView(HostUi.tile(this, HostUi.Position.LAST, "后台短信同步",
            summary = "在后台同步消息并提醒新短信",
            icon = R.drawable.host_nav_sms,
            trailing = syncToggle,
            onClick = { syncToggle.isChecked = !syncToggle.isChecked }))

        backgroundSwitch = syncToggle
        backgroundSummary = caption("")
        content.addView(backgroundSummary)
        backgroundRestartButton = smallButton("重新启动后台同步").apply {
            setOnClickListener {
                val accepted = runCatching { HostBackgroundRuntime.setEnabled(this@MainActivity, true) }.getOrDefault(false)
                if (!accepted) showToast("后台同步无法启动，请检查通知权限。")
                refreshBackgroundStatus()
            }
        }
        content.addView(backgroundRestartButton)
        updateBackgroundCard(syncStatus)
        return incomingToggle
    }

    private fun updateBackgroundCard(status: BackgroundStatus?) {
        if (status == null) {
            backgroundSummary?.text = "后台服务状态暂不可用。"
            return
        }
        backgroundSwitch?.let { toggle ->
            if (toggle.isChecked != status.enabled) {
                toggle.setOnCheckedChangeListener(null)
                toggle.isChecked = status.enabled
                toggle.setOnCheckedChangeListener { _, checked ->
                    val accepted = runCatching { HostBackgroundRuntime.setEnabled(this, checked) }.getOrDefault(false)
                    if (!accepted) showToast(if (checked) "后台服务无法启动，请检查通知权限。" else "无法停止后台接收。")
                    refreshBackgroundStatus()
                }
            }
        }
        backgroundRestartButton?.visibility = if (status.enabled && !status.running) View.VISIBLE else View.GONE
        val lastSync = if (status.lastSyncAt > 0L) {
            java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(status.lastSyncAt))
        } else "尚未同步"
        backgroundSummary?.text = listOfNotNull(
            if (status.enabled) (if (status.running) "正在运行" else "未运行") + " · " + localizedConnectionLabel(status.connectionLabel) else null,
            "上次同步：$lastSync",
            status.issue?.takeIf(String::isNotBlank),
        ).joinToString("\n")
    }

    private fun addPowerSettings(content: LinearLayout) {
        val sleepy = com.callagent.host.calls.StandbyPowerPolicy.sleepyListening(this)
        content.addView(HostUi.tile(this, HostUi.Position.FIRST, "省电接听",
            summary = if (sleepy) "已开启" else "已关闭 · 兼容接听",
            icon = R.drawable.ic_ui_battery,
            onClick = {
                MaterialAlertDialogBuilder(this).setTitle("省电接听")
                    .setMessage("开启后，空闲监听不再一直持有唤醒锁：手机每分钟由系统闹钟短暂唤醒一次，向节点续期接听资格并检查来电；" +
                        "来电提示通过 WebSocket 或 FCM 推送到达时会立即唤醒手机。\n\n" +
                        "若所有节点都支持推送休眠（SoulGem 新版）且最近确实收到过它们的推送，唤醒间隔放宽到 10 分钟，来电完全靠推送唤醒。\n\n" +
                        "只有 WebSocket 已连接或推送已登记时才生效，否则自动使用兼容接听。若系统推迟闹钟导致资格可能过期，" +
                        "会自动改回兼容接听 30 分钟。WebSocket 断开且推送也没送达时，个别来电可能比兼容模式更容易漏接。")
                    .setPositiveButton(if (sleepy) "改用兼容接听" else "开启省电接听") { _, _ ->
                        com.callagent.host.calls.StandbyPowerPolicy.setSleepyListening(this, !sleepy)
                        renderCurrentScreen()
                    }.setNegativeButton("取消", null).show()
            }).apply { id = R.id.settings_sleepy_listening })
        content.addView(HostUi.tile(this, HostUi.Position.LAST, "故障退避省电",
            summary = if (com.callagent.host.calls.StandbyPowerPolicy.releaseDuringFailure(this)) "已开启" else "已关闭",
            icon = R.drawable.ic_ui_refresh,
            onClick = {
                val enabled = com.callagent.host.calls.StandbyPowerPolicy.releaseDuringFailure(this)
                MaterialAlertDialogBuilder(this).setTitle("故障退避省电")
                    .setMessage("连续连接失败且无通话时释放空闲信令锁。失败期间按 1、2、4、8 分钟、之后每 15 分钟在深睡中也会重试一次，并请系统重新检测网络；网络重新可用（例如出隧道后信号恢复）时立即重连。服务器本身恢复而网络无变化时，最迟约 15 分钟后重连，其间可能漏接来电。正常在线接听仍保留兼容锁。")
                    .setPositiveButton(if (enabled) "关闭" else "开启") { _, _ ->
                        com.callagent.host.calls.StandbyPowerPolicy.setReleaseDuringFailure(this, !enabled)
                        renderCurrentScreen()
                    }.setNegativeButton("取消", null).show()
            }))
    }

    private fun addDiagnosticSettings(content: LinearLayout) {
        if (session != null) {
            content.addView(HostUi.tile(this, HostUi.Position.FIRST, "测试通话",
                summary = "Homura 打来一通播放音乐的虚拟来电，用来检查接通速度和音质；不占用 SIM 卡",
                icon = R.drawable.call_ui_phone,
                onClick = { requestTestCall() }).apply { id = R.id.settings_test_call })
        }
        content.addView(HostUi.tile(this, if (session != null) HostUi.Position.MIDDLE else HostUi.Position.FIRST, "待机统计",
            summary = "唤醒锁、请求次数和推送到达情况",
            icon = R.drawable.ic_ui_diagnostics,
            onClick = {
                val report = com.callagent.host.data.StandbyDiagnostics.export(this)
                MaterialAlertDialogBuilder(this).setTitle("待机统计")
                    .setMessage(com.callagent.host.data.StandbyDiagnostics.summary(this)).setPositiveButton("关闭", null)
                    .setNeutralButton("分享统计") { _, _ ->
                        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, report)
                        }, "导出待机统计"))
                    }.show()
            }))
        content.addView(HostUi.tile(this, HostUi.Position.LAST, "运行日志",
            summary = "来电、拨号、推送与呼叫控制的经过；不含号码和短信内容",
            icon = R.drawable.ic_ui_archive,
            onClick = { showRunLog() }).apply { id = R.id.settings_run_log })
    }

    /** Updates only the visible status card, e.g. so "last seen" ages without rebuilding lists. */
    private fun refreshGatewayStatusCard() {
        when (navigation.tab) {
            HostTab.PHONE -> renderPhoneStatus()
            HostTab.MESSAGES -> renderMessagesStatus()
            HostTab.SETTINGS -> scaffold.list.page?.content?.findViewById<View>(R.id.gateway_status_card)
                ?.let { replaceInParent(it, gatewayStatusCard(compact = false)) }
        }
    }

    private fun presentGateway() = GatewayStatusPresenter.present(gateway, sims, System.currentTimeMillis(), server = serverLink)

    /** Remote old-phone status: compact strip on home tabs, full card in settings. */
    private fun gatewayStatusCard(compact: Boolean, status: GatewayStatusPresenter.GatewayStatus = presentGateway()): View =
        GatewayStatusView(this, status, compact,
            onClick = if (compact) ({ navigate(navigation.selectTab(HostTab.SETTINGS)) }) else null).apply {
            id = R.id.gateway_status_card
            layoutParams = fullWidthParams(bottom = 12)
        }

    /** Empty-state card pointing an unpaired phone at Settings. */
    private fun pairingPrompt(message: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(24), dp(24), dp(24), dp(24))
        background = HostUi.tileBackground(this@MainActivity, HostUi.Position.SINGLE)
        layoutParams = fullWidthParams(top = 16)
        addView(HostUi.iconBadge(this@MainActivity, R.drawable.ic_ui_server, 48))
        addView(body(message, selectable = false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }, fullWidthParams())
        val settings = button("前往设置完成配对").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        settings.setOnClickListener { navigate(navigation.selectTab(HostTab.SETTINGS)) }
        addView(settings)
    }

    /** The trailing call button dials the same number on the same SIM at once, like Google Phone. */
    private fun quickDial(call: RemoteCall) {
        val number = (if (call.direction in setOf("incoming", "inbound")) call.from else call.to)?.let(::normalizeDialNumber)
        val line = sims.firstOrNull { it.simId == call.simId }
        if (number.isNullOrBlank() || line == null || !callReadiness(line).ready || !validDialAddress(number)) {
            openCall(call)
            return
        }
        selectedSimId = line.simId
        beginDial(line, number)
    }

    private fun dayGroup(value: String): String {
        val millis = timestampMillis(value)
        return when {
            millis <= 0L -> "更早"
            android.text.format.DateUtils.isToday(millis) -> "今天"
            android.text.format.DateUtils.isToday(millis + android.text.format.DateUtils.DAY_IN_MILLIS) -> "昨天"
            else -> "更早"
        }
    }

    private fun formatCallTime(value: String): String = runCatching {
        val millis = timestampMillis(value)
        val today = android.text.format.DateUtils.isToday(millis) ||
            android.text.format.DateUtils.isToday(millis + android.text.format.DateUtils.DAY_IN_MILLIS)
        java.text.SimpleDateFormat(if (today) "HH:mm" else "M月d日", java.util.Locale.getDefault()).format(java.util.Date(millis))
    }.getOrDefault(value.take(16))

    private fun showCall(callId: String) {
        startActivity(Intent(this, CallActionActivity::class.java)
            .setAction(CallActionActivity.ACTION_SHOW_CALL)
            .putExtra(CallActionActivity.EXTRA_CALL_ID, callId))
    }

    private fun openCall(call: RemoteCall) {
        val active = CallRuntime.currentSession?.takeIf { it.callId == call.callId && isLiveCallPhase(it.phase) }
        if (active != null) {
            showCall(call.callId)
            return
        }
        val number = if (call.direction in setOf("incoming", "inbound")) call.from else call.to
        if (number.isNullOrBlank()) return
        selectedSimId = sims.firstOrNull { it.simId == call.simId }?.simId
        callDestination = normalizeDialNumber(number)
        navigate(navigation.openDialer())
        updateDialPad()
        updateContactQuery()
    }

    private fun savedNumbers(): SavedNumbers =
        savedNumbers.takeIf { it.people === contactPeople } ?: SavedNumbers(contactPeople).also { savedNumbers = it }

    private fun contactName(number: String): String? {
        return savedNumbers().nameFor(number)
    }

    /** Reads the phone book in the background; the page updates only if it changed. */
    private fun loadContacts() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return
        val generation = ++contactsLoadGeneration
        contactsRepository.directoryAsync { result ->
            if (isDestroyed || generation != contactsLoadGeneration) return@directoryAsync
            val loaded = result.getOrNull() ?: return@directoryAsync
            val changed = !contactsLoaded || loaded != contactPeople
            contactsLoaded = true
            contactPeople = loaded
            contactPicker?.setPeople(loaded)
            recipientContactsUpdate?.invoke()
            // Names now resolve in history, threads, headers and on the dial pad; the pickers update themselves.
            if (changed) renderCurrentScreen()
        }
    }

    /**
     * The shared phone book, moved into [container]. [onPick] receives the
     * chosen number; the query starts at [query].
     */
    private fun attachContactPicker(container: LinearLayout, query: String, onPick: (ContactPerson, ContactEntry) -> Unit): ContactPickerView {
        val picker = contactPicker ?: ContactPickerView(this).also { contactPicker = it }
        (picker.parent as? ViewGroup)?.removeView(picker)
        if (contactsLoaded) picker.setPeople(contactPeople)
        picker.setQuery(query)
        picker.onPick = onPick
        container.addView(picker, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        if (!contactsLoaded) loadContacts()
        return picker
    }

    /**
     * Country used to key SMS peers on each SIM: the gateway SIM's reported
     * country, else this phone's own. Threads, conversation detail and search
     * must all key peers through this one lookup.
     */
    private fun smsCountryLookup(): (String?) -> String? {
        val simCountries = SmsPeerKey.simCountries(sims)
        val fallback = hostCountryIso()
        return { simId -> SmsPeerKey.countryFor(simId, simCountries, fallback) }
    }

    private fun hostCountryIso(): String? {
        val telephony = getSystemService(TelephonyManager::class.java)
        return SmsPeerKey.hostCountryIso(
            runCatching { telephony?.simCountryIso }.getOrNull(),
            runCatching { telephony?.networkCountryIso }.getOrNull(),
            java.util.Locale.getDefault().country,
        )
    }

    private fun simBadgeLabel(simId: String?): String {
        val line = sims.firstOrNull { it.simId == simId } ?: return "SIM ?"
        return "SIM ${line.slotIndex + 1}"
    }

    private fun timestampMillis(value: String): Long = runCatching { Instant.parse(value).toEpochMilli() }.getOrDefault(0L)

    private fun formatHistoryTime(value: String): String = runCatching {
        val date = java.util.Date(timestampMillis(value))
        val pattern = if (android.text.format.DateUtils.isToday(date.time)) "HH:mm" else "M月d日"
        java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(date)
    }.getOrDefault(value.take(16))

    private fun replaceInParent(current: View, replacement: View) {
        val parent = current.parent as? ViewGroup ?: return
        val index = parent.indexOfChild(current)
        parent.removeViewAt(index)
        parent.addView(replacement, index)
    }

    private fun fillPairedDevices(devices: LinearLayout) {
        when {
            pairedHostsAvailable == false -> devices.addView(HostUi.tile(this, HostUi.Position.SINGLE, "当前服务器不提供设备列表。", icon = R.drawable.ic_ui_device))
            pairedHosts.isEmpty() -> devices.addView(HostUi.tile(this, HostUi.Position.SINGLE, pairedHostsRefreshIssue ?: "暂无设备记录。", icon = R.drawable.ic_ui_device))
            else -> {
                // A re-paired phone leaves its old pairing behind on the node:
                // list only pairings that still sign in, this phone first.
                val now = System.currentTimeMillis()
                val shown = pairedHosts.filter { it.inUse(now) }.sortedByDescending { it.isSelf }
                shown.forEachIndexed { index, host ->
                    devices.addView(HostUi.tile(this, HostUi.position(index, shown.size),
                        title = host.name,
                        summary = if (host.isSelf) "此手机" else host.pairingStateLabel(),
                        icon = R.drawable.ic_ui_device))
                }
                (pairedHosts.size - shown.size).takeIf { it > 0 }?.let { hidden ->
                    devices.addView(caption("另有 $hidden 条不再使用的配对未显示"))
                }
            }
        }
    }

    private fun probeNodes(force: Boolean) {
        if (!HostNodes.isMultiNode(this)) return
        val app = applicationContext
        // A switch is announced by broadcast and handled by the receiver.
        runCatching { nodeExecutor.execute { runCatching { NodeMonitor.evaluate(app, force) } } }
    }

    /** Server nodes in priority order; the phone uses the first healthy one. */
    private fun addServerNodes(content: LinearLayout) {
        content.addView(HostUi.groupHeader(this, "服务器节点").apply { id = R.id.settings_nodes_section })
        com.callagent.host.push.PushProbe.refreshIfStale(this)
        val nodes = HostNodes.nodes(this)
        if (nodes.size < 2) {
            session?.sessionInstanceId?.let { instance -> content.addView(singleNodePushTile(instance)) }
        } else {
            content.addView(NodeListView(this, serverNodeRows(nodes),
                onReorder = { order ->
                    if (HostNodes.reorder(this, order)) probeNodes(force = true)
                    // Re-render after the drag gesture has fully finished.
                    mainHandler.post { if (!isDestroyed) renderCurrentScreen() }
                },
                onRemove = { row -> confirmRemoveNode(row.key, row.title) },
                onSelect = { row -> showNodeDetails(row.key) }
            ).apply { id = R.id.settings_node_list; layoutParams = fullWidthParams(top = 4, bottom = 4) })
            content.addView(HostUi.tile(this, HostUi.Position.FIRST, "立即检测节点", icon = R.drawable.ic_ui_refresh,
                onClick = {
                    probeNodes(force = true)
                    com.callagent.host.push.PushRegistration.retryNow(this)
                    com.callagent.host.push.PushProbe.checkNow(this)
                    showToast("正在检测各节点…")
                }).apply { id = R.id.settings_nodes_probe })
        }
        val addPosition = when {
            nodes.size >= 2 || session?.sessionInstanceId != null -> HostUi.Position.LAST
            else -> HostUi.Position.SINGLE
        }
        content.addView(HostUi.tile(this, addPosition, "添加服务器节点",
            icon = R.drawable.ic_ui_add, onClick = { showAddNodeDialog() }).apply { id = R.id.settings_nodes_add })
        content.addView(HostUi.groupHeader(this, "TURN 中继"))
        content.addView(turnRelayTile())
    }

    /** The relay settings entry; [onResume] swaps in a fresh one after the page is left. */
    private fun turnRelayTile(): View = HostUi.tile(this, HostUi.Position.SINGLE, "TURN 中继",
        summary = com.callagent.rtcmedia.RelaySettingsActivity.summary(this),
        icon = com.callagent.rtcmedia.R.drawable.rtc_relay_ic_relay,
        trailing = HostUi.chevron(this),
        onClick = {
            runCatching { com.callagent.host.data.RelayNodeSources.configure(this) }
            startActivity(Intent(this, com.callagent.rtcmedia.RelaySettingsActivity::class.java))
        }).apply { id = R.id.settings_turn_relay }

    private fun serverNodeRows(nodes: List<com.callagent.host.mesh.HostNode>): List<com.callagent.host.ui.NodeRow> {
        val push = nodes.associate { it.key to com.callagent.host.push.PushRegistration.status(this, it.sessionInstanceId) }
        val probes = nodes.mapNotNull { node -> com.callagent.host.push.PushProbe.probe(node.sessionInstanceId)?.let { node.key to it } }.toMap()
        return NodeRowPresenter.rows(nodes, HostNodes.health(this), HostNodes.activeNode(this)?.key, push, probes)
    }

    /** The single-node push tile; the page swaps in a fresh one. */
    private fun singleNodePushTile(instance: String): View {
        val push = com.callagent.host.push.PushRegistration.status(this, instance)
        val path = com.callagent.host.push.PushProbe.probe(instance)
            ?.let { NodeRowPresenter.pushPath(it, android.os.SystemClock.elapsedRealtime()) }
        return HostUi.tile(this, HostUi.Position.FIRST, "推送",
            summary = listOfNotNull(NodeRowPresenter.pushShort(push), path).joinToString(" · "),
            icon = R.drawable.ic_ui_refresh,
            onClick = { retryPush() }).apply { id = R.id.settings_node_push }
    }

    private fun showNodeDetails(key: String) {
        val node = HostNodes.nodes(this).firstOrNull { it.key == key } ?: return
        val details = NodeRowPresenter.details(node, HostNodes.health(this)[key],
            HostNodes.activeNode(this)?.key == key, System.currentTimeMillis(),
            com.callagent.host.push.PushRegistration.status(this, node.sessionInstanceId),
            com.callagent.host.push.PushProbe.probe(node.sessionInstanceId))
        val lost = HostNodes.pairingState(this, node) != HostNodes.PairingState.PRESENT
        MaterialAlertDialogBuilder(this)
            .setTitle(node.label)
            .setMessage(details.joinToString("\n") { (label, value) -> "$label：$value" })
            .setPositiveButton("关闭", null)
            .setNeutralButton("立即检测") { _, _ ->
                probeNodes(force = true)
                com.callagent.host.push.PushRegistration.retryNow(this)
                com.callagent.host.push.PushProbe.checkNow(this)
            }
            .apply { if (lost) setNegativeButton("重新配对") { _, _ -> chooseRepairNode(node.key) } }
            .show()
    }

    /** Homura can mint the code remotely; a code from the server stays the fallback. */
    private fun chooseRepairNode(key: String) {
        val node = HostNodes.nodes(this).firstOrNull { it.key == key } ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("重新配对 ${node.label}")
            .setMessage("可以让 Homura 通过其他可用节点，自动在 ${node.label} 上生成配对码并完成配对，不需要接触 Homura 或登录服务器。" +
                "Homura 需要在线，并且仍在 ${node.label} 和另一个节点上。\n\n也可以输入在服务器上生成的配对码。")
            .setPositiveButton("自动重新配对") { _, _ -> remoteRepairNode(key) }
            .setNeutralButton("输入配对码") { _, _ -> showRepairNodeDialog(key) }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun remoteRepairNode(key: String) {
        val node = HostNodes.nodes(this).firstOrNull { it.key == key } ?: return
        val app = applicationContext
        val deviceName = Build.MODEL.orEmpty().ifBlank { "Android host" }.take(100)
        val progress = nodeProgressDialog("正在联系 Homura…", "重新配对 ${node.label}")
        nodeExecutor.execute {
            val result = runCatching {
                com.callagent.host.mesh.RemoteRepair.repair(app, key, deviceName,
                    onProgress = { message -> mainHandler.post { progress.setMessage(message) } })
            }
            result.getOrNull()?.let { repaired ->
                nodeExecutor.execute { HostNodes.catchUpSilently(app, repaired) }
                com.callagent.host.push.PushRegistration.sync(app, force = true)
            }
            mainHandler.post {
                if (isDestroyed) return@post
                runCatching { progress.dismiss() }
                result.onSuccess { showToast("${node.label} 已重新配对"); probeNodes(force = true) }
                    .onFailure { failure ->
                        MaterialAlertDialogBuilder(this).setTitle("未能自动重新配对")
                            .setMessage("${node.label}：${nodeFailureText(failure)}\n\n节点保持原样。")
                            .setPositiveButton("知道了", null)
                            .setNeutralButton("输入配对码") { _, _ -> showRepairNodeDialog(key) }
                            .show()
                    }
                renderCurrentScreen()
            }
        }
    }

    /** Pair a listed node again with a new code, without removing it. */
    private fun showRepairNodeDialog(key: String) {
        val node = HostNodes.nodes(this).firstOrNull { it.key == key } ?: return
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val codeField = inputField("${node.label} 的一次性配对码", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        form.addView(body("在该服务器上为此手机生成一个新的 client 配对码，或直接扫描包含它的加入链接。节点的位置和历史记录保持不变。", selectable = false))
        form.addView(codeField)
        MaterialAlertDialogBuilder(this)
            .setTitle("重新配对 ${node.label}")
            .setView(form)
            .setNegativeButton("取消", null)
            .setPositiveButton("配对") { _, _ ->
                val code = codeField.editText?.text?.toString()?.trim().orEmpty()
                if (code.isBlank()) {
                    showToast("请输入配对码。")
                    return@setPositiveButton
                }
                repairNode(key, code)
            }
            .show()
    }

    private fun repairNode(key: String, code: String) {
        val node = HostNodes.nodes(this).firstOrNull { it.key == key } ?: return
        val app = applicationContext
        val deviceName = Build.MODEL.orEmpty().ifBlank { "Android host" }.take(100)
        val progress = nodeProgressDialog("正在重新配对 ${node.label} 并验证…", "重新配对 ${node.label}")
        nodeExecutor.execute {
            val result = runCatching {
                HostNodes.repair(app, key, code, deviceName,
                    onWaiting = { mainHandler.post { progress.setMessage("正在等待 Homura 出现在 ${node.label}（最多约 45 秒）…") } })
            }
            result.getOrNull()?.let { repaired ->
                nodeExecutor.execute { HostNodes.catchUpSilently(app, repaired) }
                com.callagent.host.push.PushRegistration.sync(app, force = true)
            }
            mainHandler.post {
                if (isDestroyed) return@post
                runCatching { progress.dismiss() }
                result.onSuccess { showToast("${node.label} 已重新配对"); probeNodes(force = true) }
                    .onFailure { failure ->
                        showNodeResult("未能重新配对", "${node.label}：${nodeFailureText(failure)}\n\n节点保持原样，可以检查后重试。")
                    }
                renderCurrentScreen()
            }
        }
    }

    /** Asks nodes without a push registration again now; the list refreshes when they answer. */
    private fun retryPush() {
        com.callagent.host.push.PushRegistration.retryNow(this)
        com.callagent.host.push.PushProbe.checkNow(this)
        showToast("正在重新登记推送…")
    }

    /** Stays up while a node is verified; "后台继续" only hides it, the result still shows. */
    private fun nodeProgressDialog(message: String, title: String = "添加服务器节点"): androidx.appcompat.app.AlertDialog =
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(false)
            .setNegativeButton("后台继续", null)
            .show()

    private fun showNodeResult(title: String, message: String) {
        if (isDestroyed || isFinishing) return
        MaterialAlertDialogBuilder(this).setTitle(title).setMessage(message).setPositiveButton("知道了", null).show()
    }

    private fun nodeFailureText(failure: Throwable): String =
        (failure as? com.callagent.host.mesh.NodeSetupFailure)?.message?.takeIf { it.isNotBlank() }
            ?: apiFailureText(failure as? Exception ?: Exception(failure))

    private fun showAddNodeDialog() {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val serverField = inputField("节点服务器地址（http:// 或 https://）", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val codeField = inputField("该服务器的一次性配对码", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        form.addView(body("先在 Homura 的“其他节点”里添加同一台服务器，再在该服务器上为此手机生成配对码。", selectable = false))
        form.addView(serverField)
        form.addView(codeField)
        MaterialAlertDialogBuilder(this)
            .setTitle("添加服务器节点")
            .setView(form)
            .setNegativeButton("取消", null)
            .setPositiveButton("添加") { _, _ ->
                val url = serverField.editText?.text?.toString()?.trim().orEmpty()
                val code = codeField.editText?.text?.toString()?.trim().orEmpty()
                if (url.isBlank() || code.isBlank()) {
                    showToast("请输入服务器地址和配对码。")
                    return@setPositiveButton
                }
                val deviceName = Build.MODEL.orEmpty().ifBlank { "Android host" }.take(100)
                val app = applicationContext
                settingsMessage = null
                val progress = nodeProgressDialog("正在连接 ${HostNodes.hostLabel(url)} 并验证…")
                nodeExecutor.execute {
                    val result = runCatching {
                        val waiting = { mainHandler.post { progress.setMessage("正在等待 Homura 加入这个服务器（最多约 45 秒）…") }; Unit }
                        // The server is listed but its pairing was lost: pair it again in place.
                        val lost = HostNodes.nodeNeedingPairing(app, url)
                        if (lost != null) HostNodes.repair(app, lost.key, code, deviceName, onWaiting = waiting)
                        else HostNodes.add(app, url, code, deviceName, onWaiting = waiting)
                    }
                    // History catch-up runs after the result is shown; it is silent and best-effort.
                    result.getOrNull()?.let { node ->
                        nodeExecutor.execute { HostNodes.catchUpSilently(app, node) }
                        com.callagent.host.push.PushRegistration.sync(app, force = true)
                    }
                    mainHandler.post {
                        if (isDestroyed) return@post
                        runCatching { progress.dismiss() }
                        result.onSuccess { node ->
                            // The active pairing now belongs to a profile.
                            session = sessionStore.read() ?: session
                            showToast("已添加节点 ${node.label}")
                            probeNodes(force = true)
                        }.onFailure { failure ->
                            // A dialog, not the Settings message card: that card sits at
                            // the top of the page, out of view from the node list, and the
                            // next refresh cleared it before anyone scrolled up to it.
                            showNodeResult("未添加节点", "${HostNodes.hostLabel(url)}：${nodeFailureText(failure)}\n\n节点列表没有变化，可以检查后重试。")
                        }
                        renderCurrentScreen()
                    }
                }
            }
            .show()
    }

    private fun confirmRemoveNode(key: String, title: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("移除节点？")
            .setMessage("将撤销此手机在 $title 上的登录凭据，之后不会再切换到这个节点。")
            .setNegativeButton("取消", null)
            .setPositiveButton("移除") { _, _ ->
                val app = applicationContext
                nodeExecutor.execute {
                    val result = runCatching { HostNodes.remove(app, key) }
                    mainHandler.post {
                        if (isDestroyed) return@post
                        result.onFailure { settingsMessage = it.message ?: "未能移除节点。" }
                        renderCurrentScreen()
                    }
                }
            }
            .show()
    }

    private fun addPermissionSettings(content: LinearLayout) {
        val status = runCatching { HostBackgroundRuntime.snapshot(this) }.getOrNull()
        content.addView(HostUi.tile(this, HostUi.Position.FIRST, "通知",
            summary = if (status?.notificationsEnabled == true) "已允许" else "未允许 · 来电和短信无法提醒",
            icon = R.drawable.ic_ui_notifications,
            trailing = HostUi.chevron(this),
            onClick = {
                val latest = runCatching { HostBackgroundRuntime.snapshot(this@MainActivity) }.getOrNull()
                if (latest?.notificationsEnabled == true) {
                    HostBackgroundRuntime.openNotificationSettings(this@MainActivity)
                } else if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_CALL_NOTIFICATIONS)
                } else {
                    HostBackgroundRuntime.openNotificationSettings(this@MainActivity)
                }
            }).apply { id = R.id.settings_notifications })

        // Android 14+ can withhold full-screen intents: an incoming call on a
        // locked phone then shows only as a notification, not the call screen.
        if (Build.VERSION.SDK_INT >= 34) {
            val allowed = CallNotificationManager.fullScreenAllowed(this)
            content.addView(HostUi.tile(this, HostUi.Position.MIDDLE, "全屏来电",
                summary = if (allowed) "已允许" else "未允许 · 锁屏时来电只显示为通知",
                icon = R.drawable.ic_ui_notifications,
                trailing = HostUi.chevron(this),
                onClick = {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
                    }.onFailure { HostBackgroundRuntime.openNotificationSettings(this@MainActivity) }
                }).apply { id = R.id.settings_full_screen_calls })
        }

        val autoCopy = MaterialSwitch(this).apply {
            isChecked = InboundSmsNotifications.autoCopyCodes(this@MainActivity)
            isSaveEnabled = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            isClickable = false
            isFocusable = false
        }
        content.addView(HostUi.tile(this, HostUi.Position.MIDDLE, "自动复制验证码",
            icon = R.drawable.ic_ui_copy,
            trailing = autoCopy,
            onClick = {
                autoCopy.isChecked = !autoCopy.isChecked
                InboundSmsNotifications.setAutoCopyCodes(this@MainActivity, autoCopy.isChecked)
            }).apply {
            id = R.id.settings_auto_copy_codes
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = android.widget.Switch::class.java.name
                    info.isCheckable = true
                    info.isChecked = autoCopy.isChecked
                }
            }
        })

        val autoFill = com.callagent.host.notify.OtpAutoFillService.enabled(this)
        content.addView(HostUi.tile(this, HostUi.Position.MIDDLE, "自动填入验证码",
            summary = if (autoFill) "已开启" else "未开启 · 在无障碍设置中开启",
            icon = R.drawable.ic_ui_copy,
            trailing = HostUi.chevron(this),
            onClick = {
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }).apply { id = R.id.settings_otp_autofill })

        content.addView(HostUi.tile(this, HostUi.Position.MIDDLE, "电池优化",
            summary = if (status?.batteryExempt == true) "已豁免" else "建议豁免",
            icon = R.drawable.ic_ui_battery,
            trailing = HostUi.chevron(this),
            onClick = { HostBackgroundRuntime.openBatterySettings(this@MainActivity) }).apply { id = R.id.settings_battery })

        val contactsGranted = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        content.addView(HostUi.tile(this, HostUi.Position.LAST, if (contactsGranted) "联系人" else "允许访问联系人",
            summary = if (contactsGranted) "已允许" else "用于显示姓名",
            icon = R.drawable.ic_ui_contacts,
            trailing = HostUi.chevron(this),
            onClick = {
                if (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                } else {
                    requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQUEST_CONTACTS)
                }
            }).apply { id = R.id.settings_contacts })
    }

    private fun addPairingForm(content: LinearLayout) {
        val serverField = inputField("服务器地址（http:// 或 https://）", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val serverInput = serverField.editText as TextInputEditText
        serverInput.id = R.id.pairing_server
        serverInput.setText(pairingForm.serverUrl)
        serverInput.setSingleLine(true)
        serverInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { pairingForm.updateServerUrl(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        content.addView(serverField)
        val codeField = inputField("一次性配对码", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val code = codeField.editText as TextInputEditText
        code.id = R.id.pairing_code
        code.isSaveEnabled = false
        code.isSaveFromParentEnabled = false
        code.setText(pairingForm.pairingCode)
        code.maxLines = 1
        code.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { pairingForm.updatePairingCode(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        content.addView(codeField)
        val nameField = inputField("设备名称", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME)
        val name = nameField.editText as TextInputEditText
        name.id = R.id.pairing_device_name
        name.setText(pairingForm.deviceName)
        name.setSingleLine(true)
        name.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { pairingForm.updateDeviceName(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        content.addView(nameField)
        val pair = button("配对此手机")
        pairingButton = pair
        pair.isEnabled = !pairingForm.hasPendingOrRunningPairing
        pair.setOnClickListener {
            val base = serverInput.text.toString().trim()
            val pairingCode = code.text.toString().trim()
            val deviceName = name.text.toString().trim().ifBlank { "Android host" }.take(100)
            if (base.isBlank() || pairingCode.isBlank()) {
                showToast("请输入服务器地址和一次性配对码。")
                if (base.isBlank()) serverInput.requestFocus() else code.requestFocus()
                return@setOnClickListener
            }
            if (pairingForm.startPairing(applicationContext, base, pairingCode, deviceName)) pair.isEnabled = false
        }
        content.addView(pair)
    }

    private fun normalizeDialNumber(value: String): String = value.filter { it.isDigit() || it in "+*#" }

    private fun callReadiness(line: SimLine? = sims.firstOrNull { it.simId == selectedSimId }): CallReadiness.Result {
        val current = gateway
        return CallReadiness.evaluate(
            paired = session != null,
            gatewayOnline = current != null && GatewayStatusPresenter.isOnline(current,
                current.lastSeenAt?.let { runCatching { Instant.parse(it) }.getOrNull() }, System.currentTimeMillis()),
            gatewayVoiceReady = current?.voiceReady,
            gatewayRevision = current?.mappingRevision,
            line = line,
            callServerAvailable = callServerAvailable,
            callServerReason = callServerReason,
            localEngineAvailable = localCallEngineAvailable(),
            server = serverLink
        )
    }

    private fun beginDial(line: SimLine?, numberValue: String) {
        val number = normalizeDialNumber(numberValue)
        val readiness = callReadiness(line)
        if (line == null || !readiness.ready) {
            showToast(readiness.blocker ?: "请先选择在线且已确认的 SIM 卡。")
            return
        }
        if (!validDialAddress(number)) {
            showToast("请输入有效号码")
            return
        }
        val start = {
            val accepted = CallRuntime.startOutbound(
                this, gateway!!.gatewayId, line.simId, line.label, line.mappingRevision, number
            )
            if (accepted) {
                CallPreferences(this).lastDialSim = line.simId
                startActivity(Intent(this, CallActionActivity::class.java)
                    .setAction(CallActionActivity.ACTION_SHOW_CALL)
                    .putExtra(CallActionActivity.EXTRA_CALL_ID, CallRuntime.currentSession?.callId ?: "pending")
                    .putExtra(CallActionActivity.EXTRA_PENDING_SIM, line.simId)
                    .putExtra(CallActionActivity.EXTRA_PENDING_NUMBER, number))
            } else showToast(CallRuntime.lastDialRefusal)
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
        else {
            pendingDialAfterMicGrant = start
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_CALL_MICROPHONE)
        }
    }

    private fun openNewConversation() {
        if (session == null) {
            navigate(navigation.selectTab(HostTab.SETTINGS))
            showToast("请先在设置中完成配对。")
            return
        }
        val line = sims.firstOrNull { it.simId == selectedSimId }
            ?: sims.firstOrNull { it.canSend && gateway?.mappingRevision == it.mappingRevision }
        if (line == null) {
            showToast("当前没有可用的 SIM 卡线路。")
            return
        }
        selectedSimId = line.simId
        navigate(navigation.openConversation(line.simId, "", isNew = true))
    }

    /**
     * Contact suggestions under the new-message recipient, the same phone
     * book as the dialer. They follow what is typed and step aside once the
     * recipient is a saved number, leaving the conversation area.
     */
    private fun bindRecipientContacts(recipient: EditText, container: LinearLayout) {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            container.addView(smallButton("允许访问联系人以选择收件人").apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener { requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQUEST_CONTACTS) }
            })
            return
        }
        val picker = attachContactPicker(container, recipient.text?.toString().orEmpty()) { _, entry ->
            val number = entry.normalizedNumber?.takeIf(String::isNotBlank) ?: entry.number
            recipient.setText(number)
            recipient.setSelection(number.length)
            composeBody?.requestFocus()
        }
        val update = {
            val typed = recipient.text?.toString().orEmpty()
            // A saved number was chosen, or a number no contact has: nothing to suggest.
            val done = savedNumbers().has(typed) ||
                typed.count(Char::isDigit) >= 3 && ContactDirectory.filter(contactPeople, typed).isEmpty()
            picker.setQuery(typed)
            container.visibility = if (done) View.GONE else View.VISIBLE
            smsConversationList?.visibility = if (done) View.VISIBLE else View.GONE
        }
        recipientContactsUpdate = update
        recipient.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (contactPicker === picker && picker.parent === container) update()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        update()
    }

    /**
     * The number to send to: a typed number as is, or the one number of the
     * contact a typed name picks out. Null when a name is ambiguous or unknown.
     */
    private fun resolveRecipient(typed: String): String? {
        val value = typed.trim()
        if (value.isEmpty() || value.any(Char::isDigit)) return value
        val matches = ContactDirectory.filter(contactPeople, value)
        val person = matches.singleOrNull { it.name.equals(value, ignoreCase = true) } ?: matches.singleOrNull()
        val entry = person?.numbers?.singleOrNull() ?: return null
        return entry.normalizedNumber?.takeIf(String::isNotBlank) ?: entry.number
    }

    private fun conversationDay(value: String): String = runCatching {
        val millis = timestampMillis(value)
        if (android.text.format.DateUtils.isToday(millis)) "今天"
        else java.text.SimpleDateFormat("M月d日 EEEE", java.util.Locale.CHINA).format(java.util.Date(millis))
    }.getOrDefault(value.take(10))

    /** A chat bubble: incoming on the left in a neutral tone, sent on the right in the primary color. */
    private fun conversationMessage(message: SmsRecord): View {
        val inbound = message.direction == "inbound"
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (inbound) Gravity.START else Gravity.END
            layoutParams = fullWidthParams(top = 2, bottom = 2)
        }
        val large = dp(20).toFloat()
        val small = dp(6).toFloat()
        val radii = if (inbound) floatArrayOf(large, large, large, large, large, large, small, small)
        else floatArrayOf(large, large, large, large, small, small, large, large)
        val bubbleText = MaterialTextView(this).apply {
            text = message.text
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
            setTextColor(materialColor(if (inbound) com.google.android.material.R.attr.colorOnSurface else com.google.android.material.R.attr.colorOnPrimary))
            setLinkTextColor(materialColor(if (inbound) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorOnPrimary))
            setTextIsSelectable(true)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadii = radii
                setColor(materialColor(if (inbound) com.google.android.material.R.attr.colorSurfaceContainerHigh else androidx.appcompat.R.attr.colorPrimary))
            }
            maxWidth = (resources.displayMetrics.widthPixels * 0.75f).toInt().coerceAtMost(dp(520))
        }
        column.addView(bubbleText, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            if (inbound) marginEnd = dp(48) else marginStart = dp(48)
        })
        val time = runCatching {
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(timestampMillis(message.createdAt)))
        }.getOrDefault("")
        val state = if (inbound) time else "$time · ${SmsStatus.display(message.status)}"
        column.addView(MaterialTextView(this).apply {
            text = state
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelSmall)
            val lost = !inbound && (message.status == SmsStatus.FAILED || message.status == SmsStatus.EXPIRED)
            setTextColor(materialColor(if (lost) androidx.appcompat.R.attr.colorError else com.google.android.material.R.attr.colorOnSurfaceVariant))
            setPadding(dp(8), dp(2), dp(8), dp(4))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        if (message.taskKey != null && (message.status == SmsStatus.UNKNOWN || message.status == SmsStatus.SUBMITTING)) {
            val action = if (retryAction(message.taskKey, message.serverId) == RetryAction.RETRY_SAME_KEY) "重试发送" else "查询状态"
            val retry = smallButton(action).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            retry.setOnClickListener { retryOrCheck(message) }
            column.addView(retry)
        }
        return column
    }

    private fun chooseConversationSim(route: HostDestination.Conversation) {
        val lines = sims.filter { it.isCurrent }.sortedBy { it.slotIndex }
        if (lines.isEmpty()) return
        val labels = lines.map { "SIM ${it.slotIndex + 1} · ${it.label}" }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("选择发送线路")
            .setItems(labels) { _, which ->
                val line = lines.getOrNull(which) ?: return@setItems
                val next = navigation.openConversation(line.simId, route.peer, route.isNew)
                // Already on this line: what is typed stays where it is.
                if (next == navigation && selectedSimId == line.simId) return@setItems
                composerTransfer = (composeRecipient?.text?.toString() ?: route.peer) to composeBody?.text?.toString().orEmpty()
                saveVisibleDraft()
                selectedSimId = line.simId
                if (next == navigation) renderCurrentScreen() else navigate(next)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun updateSendButtonState() {
        val line = sims.firstOrNull { it.simId == selectedSimId }
        smsThreadSendButton?.isEnabled = line?.canSend == true && gateway?.mappingRevision == line.mappingRevision
    }

    private fun resetCallAvailability() {
        callAvailabilityGeneration += 1L
        callAvailabilityLoading = false
        callAvailabilityCheckedAt = 0L
        callServerAvailable = null
        callServerReason = null
    }

    private fun refreshCallAvailability(force: Boolean = false) {
        if (session == null || callAvailabilityLoading) return
        if (!force && System.currentTimeMillis() - callAvailabilityCheckedAt < 60_000L) return
        callAvailabilityLoading = true
        val generation = callAvailabilityGeneration
        renderCurrentScreen()
        val expected = session ?: return
        val expectedDatabase = database
        val expectedApi = ApiClient(expected.apiBaseUrl, sessionStore)
        executor.execute {
            val result = runCatching {
                if (sessionStore.read()?.sameSessionInstance(expected) != true || database !== expectedDatabase) throw SessionChanged()
                if (expectedApi.rtcControlAvailable()) true to null
                else false to "服务器版本过旧，不支持 WebRTC 通话。请升级服务端。"
            }
            mainHandler.post {
                if (generation != callAvailabilityGeneration) return@post
                callAvailabilityLoading = false
                val latest = sessionStore.read()
                val currentStillExpected = session?.sameSessionInstance(expected) == true && database === expectedDatabase &&
                    (latest == null || latest.sameSessionInstance(expected))
                val revoked = result.exceptionOrNull() is SessionNeedsPairing && latest == null && currentStillExpected
                if (!currentStillExpected && !revoked) return@post
                callAvailabilityCheckedAt = System.currentTimeMillis()
                result.onSuccess {
                    callServerAvailable = it.first
                    callServerReason = it.second
                }.onFailure { failure ->
                    callServerAvailable = false
                    callServerReason = when (failure) {
                        is SessionNeedsPairing -> "配对会话已失效，请重新配对。"
                        is SessionChanged -> "配对账户已变化，请刷新。"
                        is ApiFailure -> "服务器暂不可用（${failure.code}）。"
                        else -> "无法读取服务器语音可用状态。"
                    }
                }
                if (revoked) {
                    session = null
                    switchDatabase(null)
                    showPairing("配对已失效，请重新配对。")
                    return@post
                }
                ensurePairedRuntimeStarted()
                updateDialPad()
                renderCurrentScreen()
            }
        }
    }

    private fun validDialAddress(value: String): Boolean =
        value.length in 2..40 && value.firstOrNull()?.let { it.isDigit() || it == '+' || it == '*' || it == '#' } == true &&
            value.all { it.isDigit() || it in "+*#()-. " }

    private fun localCallEngineAvailable(): Boolean = runCatching { CallEngineFactory.isAvailable(this) }.getOrDefault(false)

    private fun isLiveCallPhase(phase: CallPhase): Boolean = phase !in setOf(CallPhase.IDLE, CallPhase.ENDED, CallPhase.FAILED)


    private fun refreshBackgroundStatus() {
        val current = runCatching { HostBackgroundRuntime.snapshot(this) }.getOrNull()
        backgroundStatus = current
        updateBackgroundCard(current)
    }

    private fun localizedConnectionLabel(label: String): String = when {
        label == "Stopped" -> "已停止"
        label == "Connecting" || label == "Connecting to server" -> "正在连接服务器"
        label == "Waiting for network" -> "等待网络连接"
        label == "Live updates connected" -> "实时更新已连接"
        label == "Periodic HTTPS sync" -> "通过 HTTPS 定期同步"
        label == "Waiting for service restart" -> "等待后台服务重启"
        else -> label
    }

    private fun registerBackgroundReceiver() {
        if (backgroundReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_BACKGROUND_SYNCED)
            addAction(ACTION_BACKGROUND_STATUS_CHANGED)
            addAction(CallRuntime.ACTION_STATE_CHANGED)
            addAction(NodeMonitor.ACTION_NODE_CHANGED)
        }
        ContextCompat.registerReceiver(this, backgroundReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        backgroundReceiverRegistered = true
    }

    private fun unregisterBackgroundReceiver() {
        if (!backgroundReceiverRegistered) return
        runCatching { unregisterReceiver(backgroundReceiver) }
        backgroundReceiverRegistered = false
    }

    private fun refreshVisibleCache() {
        val currentSession = session ?: return
        val latestSession = sessionStore.read()
        if (latestSession == null || !currentSession.sameSessionInstance(latestSession)) {
            showCurrentSession("配对账户已变化，已切换到该账户自己的缓存。")
            return
        }
        saveVisibleDraft()
        gateway = database.loadGateway() ?: gateway
        sims = database.loadSims()
        if (selectedSimId != null && sims.none { it.simId == selectedSimId }) selectedSimId = null
        lastRenderedBackgroundSyncAt = backgroundStatus?.lastSyncAt ?: lastRenderedBackgroundSyncAt
        showDashboard()
    }

    private fun confirmSend(line: SimLine, recipientValue: String, textValue: String) {
        val route = navigation.destination as? HostDestination.Conversation ?: return
        val currentRecipient = composeRecipient?.text?.toString() ?: route.peer
        val currentText = composeBody?.text?.toString() ?: return
        if (navigation.tab != HostTab.MESSAGES || route.simId != line.simId || selectedSimId != line.simId ||
            currentRecipient.trim() != recipientValue.trim() || currentText != textValue
        ) return
        val recipient = recipientValue.trim()
        val text = textValue
        val currentSession = session
        val currentGateway = gateway
        if (currentSession == null) {
            showToast("请先在设置中完成配对。")
            return
        }
        if (line.simId != selectedSimId || !line.canSend || currentGateway?.mappingRevision != line.mappingRevision) {
            showToast("所选 SIM 卡状态已变化，请重新选择线路。")
            return
        }
        if (recipient.isBlank() || text.isBlank()) { showToast("请输入收件人和短信内容。"); return }
        if (text.toByteArray(Charsets.UTF_8).size > 16_384) {
            showToast("短信内容不能超过 16 KiB。")
            return
        }
        if (currentGateway == null) {
            showToast("网关状态尚未载入。")
            return
        }
        submitNewTask(line, currentGateway, recipient, text)
    }

    private fun submitNewTask(line: SimLine, currentGateway: GatewaySnapshot, recipient: String, text: String) {
        val expectedSession = session ?: return showToast("请先完成配对。")
        val expectedDatabase = database
        val expectedApi = SmsSubmissionClients.capture(ApiClient(expectedSession.apiBaseUrl, sessionStore))
        if (sessionStore.read()?.sameSessionInstance(expectedSession) != true || database !== expectedDatabase) {
            showToast("配对账户已变化，请重试。")
            return
        }
        val previousDraft = runCatching { expectedDatabase.loadDraft(line.simId) }.getOrNull()
        val task = OutboundTask(
            localId = UUID.randomUUID().toString(),
            idempotencyKey = newTaskKey(),
            gatewayId = currentGateway.gatewayId,
            simId = line.simId,
            mappingRevision = line.mappingRevision,
            to = recipient,
            text = text,
            createdAt = Instant.now().toString(),
            // Every node of a profile supports the mesh extension (checked when
            // it was added), so this phone mints the global message ID.
            messageId = if (expectedSession.profileId != null) UUID.randomUUID().toString() else null
        )
        try {
            expectedDatabase.insertOutbound(task)
        } catch (_: Exception) {
            statusMessage = "无法保存短信任务，尚未提交。"
            showDashboard()
            return
        }
        val retryEnvelope = runCatching { expectedDatabase.loadTask(task.localId)?.toRetryEnvelope() }.getOrNull()
        if (retryEnvelope == null) {
            expectedDatabase.updateTask(task.localId, SmsStatus.FAILED)
            statusMessage = "无法恢复已保存的短信任务，尚未提交。"
            showDashboard()
            return
        }
        if (previousDraft?.recipient == recipient && previousDraft.text == text) {
            runCatching { expectedDatabase.clearDraft(line.simId) }
        }
        selectedSimId = line.simId
        navigation = navigation.openConversation(line.simId, SmsThreadIndex.key(recipient, smsCountryLookup()(line.simId)), isNew = false)
        composerTransfer = null
        statusMessage = "短信已加入发送队列。"
        renderCurrentScreen(preserveInput = false)
        executor.execute {
            try {
                if (sessionStore.read()?.sameSessionInstance(expectedSession) != true || database !== expectedDatabase) throw SessionChanged()
                val accepted = NodeMonitor.holdingNode { expectedApi.createMessage(retryEnvelope) }
                expectedDatabase.updateTask(task.localId, accepted.status, accepted)
                mainHandler.post {
                    if (isDestroyed || sessionStore.read()?.sameSessionInstance(expectedSession) != true || database !== expectedDatabase) return@post
                    statusMessage = "短信已提交。"
                    showDashboard()
                }
            } catch (failure: Exception) {
                val definitelyRejected = failure is SessionNeedsPairing ||
                    (failure is ApiFailure && failure.httpStatus in 400..499 && !failure.retryable)
                val state = if (definitelyRejected) SmsStatus.FAILED else SmsStatus.UNKNOWN
                runCatching { expectedDatabase.updateTask(task.localId, state) }
                mainHandler.post {
                    if (isDestroyed || handleRetrySessionFailure(expectedSession, expectedDatabase, failure)) return@post
                    if (!retryContextIsCurrent(expectedSession, expectedDatabase)) return@post
                    statusMessage = if (definitelyRejected) "短信未被服务器接受。" else "发送结果尚未确认；可在此条短信上查询状态或安全重试。"
                    showDashboard()
                }
            }
        }
    }

    private fun retryOrCheck(record: SmsRecord) {
        val expectedSession = session ?: return showToast("请先完成配对。")
        val expectedDatabase = database
        if (!retryContextIsCurrent(expectedSession, expectedDatabase)) {
            showToast("配对账户已变化，请重试。")
            return
        }
        val verified = loadVerifiedRetryTask(expectedDatabase, record)
        if (verified == null) {
            showToast("这条短信与当前账户保存的任务不一致，无法查询或重试。")
            return
        }
        val (storedRecord, originalEnvelope) = verified
        when (retryAction(storedRecord.taskKey, storedRecord.serverId)) {
            RetryAction.QUERY_EXISTING_MESSAGE -> {
                val serverId = storedRecord.serverId ?: return
                val expectedApi = SmsSubmissionClients.capture(ApiClient(expectedSession.apiBaseUrl, sessionStore))
                statusMessage = "正在查询短信状态…"
                showDashboard()
                executor.execute {
                    try {
                        if (!retryContextIsCurrent(expectedSession, expectedDatabase)) throw SessionChanged()
                        if (loadVerifiedRetryTask(expectedDatabase, record) == null) {
                            mainHandler.post { showToast("这条短信任务已变化，请刷新后重试。") }
                            return@execute
                        }
                        val detail = expectedApi.getMessage(serverId)
                        if (!retryContextIsCurrent(expectedSession, expectedDatabase)) throw SessionChanged()
                        if (loadVerifiedRetryTask(expectedDatabase, record) == null) {
                            mainHandler.post { showToast("这条短信任务已变化，请刷新后重试。") }
                            return@execute
                        }
                        if (detail != null) expectedDatabase.upsertRemoteMessage(detail)
                        mainHandler.post {
                            if (!retryContextIsCurrent(expectedSession, expectedDatabase)) {
                                refreshRetryAccountIfChanged(expectedSession, expectedDatabase)
                                return@post
                            }
                            statusMessage = if (detail == null) "服务器未返回这条短信。" else "短信状态：${SmsStatus.display(detail.status)}。"
                            showDashboard()
                        }
                    } catch (failure: Exception) {
                        mainHandler.post {
                            if (handleRetrySessionFailure(expectedSession, expectedDatabase, failure)) return@post
                            if (!retryContextIsCurrent(expectedSession, expectedDatabase)) return@post
                            statusMessage = apiFailureText(failure)
                            showDashboard()
                        }
                    }
                }
            }
            RetryAction.RETRY_SAME_KEY -> {
                MaterialAlertDialogBuilder(this)
                    .setTitle("重试同一条短信任务？")
                    .setMessage("将在原 SIM 卡线路上继续这条已保存的提交。如果首次请求已到达服务器，服务器会返回同一条任务，不会重复创建。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("重试同一任务") { _, _ ->
                        if (!retryContextIsCurrent(expectedSession, expectedDatabase)) {
                            refreshRetryAccountIfChanged(expectedSession, expectedDatabase)
                            showToast("配对账户已变化，未提交重试。")
                            return@setPositiveButton
                        }
                        val current = loadVerifiedRetryTask(expectedDatabase, record)
                        if (current == null || current.second != originalEnvelope ||
                            retryAction(current.first.taskKey, current.first.serverId) != RetryAction.RETRY_SAME_KEY
                        ) {
                            showToast("保存的任务已变化，未提交重试。")
                            return@setPositiveButton
                        }
                        submitExistingTaskForContext(record, current.second, expectedSession, expectedDatabase)
                    }
                    .show()
            }
            RetryAction.NONE -> showToast("这条短信没有可安全执行的重试操作。")
        }
    }

    private fun retryEnvelope(record: SmsRecord): RetryEnvelope = record.toRetryEnvelope()

    private fun loadVerifiedRetryTask(expectedDatabase: ClientDatabase, original: SmsRecord): Pair<SmsRecord, RetryEnvelope>? {
        val stored = runCatching { expectedDatabase.loadTask(original.localId) }.getOrNull() ?: return null
        val originalEnvelope = runCatching { retryEnvelope(original) }.getOrNull() ?: return null
        val storedEnvelope = runCatching { retryEnvelope(stored) }.getOrNull() ?: return null
        val sameBinding = original.localId == stored.localId &&
            original.serverId == stored.serverId && original.commandId == stored.commandId &&
            original.simId == stored.simId && original.mappingRevision == stored.mappingRevision &&
            original.direction == "outbound" && stored.direction == "outbound" &&
            original.to == stored.to && original.text == stored.text && original.createdAt == stored.createdAt &&
            original.taskKey == stored.taskKey && original.gatewayId == stored.gatewayId &&
            original.idempotencyBody == stored.idempotencyBody &&
            originalEnvelope.idempotencyKey == storedEnvelope.idempotencyKey &&
            originalEnvelope.requestBody() == storedEnvelope.requestBody()
        if (!sameBinding) return null
        return stored to storedEnvelope
    }

    private fun retryContextIsCurrent(expectedSession: HostSession, expectedDatabase: ClientDatabase): Boolean =
        !isDestroyed && sessionStore.read()?.sameSessionInstance(expectedSession) == true &&
            session?.sameSessionInstance(expectedSession) == true && database === expectedDatabase

    private fun refreshRetryAccountIfChanged(expectedSession: HostSession, expectedDatabase: ClientDatabase): Boolean {
        val latest = sessionStore.read()
        val activityStillOwnsOldAccount = !isDestroyed && session?.sameSessionInstance(expectedSession) == true && database === expectedDatabase
        if (activityStillOwnsOldAccount && latest?.sameSessionInstance(expectedSession) != true) {
            showCurrentSession("配对账户已变化。")
            return true
        }
        return !retryContextIsCurrent(expectedSession, expectedDatabase)
    }

    private fun handleRetrySessionFailure(
        expectedSession: HostSession,
        expectedDatabase: ClientDatabase,
        failure: Exception,
    ): Boolean {
        val latest = sessionStore.read()
        val activityStillOwnsOldAccount = !isDestroyed && session?.sameSessionInstance(expectedSession) == true && database === expectedDatabase
        if (failure is SessionNeedsPairing && latest == null && activityStillOwnsOldAccount) {
            session = null
            switchDatabase(null)
            showPairing("配对已失效，请重新配对。")
            return true
        }
        return refreshRetryAccountIfChanged(expectedSession, expectedDatabase)
    }

    private fun submitExistingTask(record: SmsRecord, envelope: RetryEnvelope) {
        val expectedSession = session ?: return showToast("请先完成配对。")
        submitExistingTaskForContext(record, envelope, expectedSession, database)
    }

    private fun submitExistingTaskForContext(
        record: SmsRecord,
        envelope: RetryEnvelope,
        expectedSession: HostSession,
        expectedDatabase: ClientDatabase,
    ) {
        if (!retryContextIsCurrent(expectedSession, expectedDatabase)) {
            refreshRetryAccountIfChanged(expectedSession, expectedDatabase)
            showToast("配对账户已变化，请重试。")
            return
        }
        val verified = loadVerifiedRetryTask(expectedDatabase, record)
        if (verified == null || verified.second != envelope ||
            retryAction(verified.first.taskKey, verified.first.serverId) != RetryAction.RETRY_SAME_KEY
        ) {
            showToast("保存的任务与原提交不一致，无法安全重试。")
            return
        }
        val (task, taskEnvelope) = moveTaskToActiveNode(expectedDatabase, verified.first, verified.second) ?: run {
            showToast("当前节点上这张 SIM 卡不可用，暂时无法重试。")
            return
        }
        submitVerifiedTask(task, taskEnvelope, expectedSession, expectedDatabase)
    }

    /**
     * A mesh task saved for another node's gateway is re-addressed to the
     * active node before retrying: same global message ID and SIM, this
     * node's gateway and revision, a new idempotency key. The old phone runs
     * the message ID at most once, whichever node delivers it.
     */
    private fun moveTaskToActiveNode(
        expectedDatabase: ClientDatabase,
        record: SmsRecord,
        envelope: RetryEnvelope
    ): Pair<SmsRecord, RetryEnvelope>? {
        val activeGateway = gateway ?: return null
        if (envelope.gatewayId == activeGateway.gatewayId || envelope.messageId == null) return record to envelope
        val line = sims.firstOrNull {
            it.simId == envelope.simId && it.canSend && it.mappingRevision == activeGateway.mappingRevision
        } ?: return null
        val moved = envelope.forNode(activeGateway.gatewayId, line.mappingRevision)
        if (!expectedDatabase.moveTask(record.localId, envelope.idempotencyKey, moved)) return null
        val stored = runCatching { expectedDatabase.loadTask(record.localId) }.getOrNull() ?: return null
        val storedEnvelope = runCatching { stored.toRetryEnvelope() }.getOrNull() ?: return null
        return stored to storedEnvelope
    }

    private fun submitVerifiedTask(
        record: SmsRecord,
        envelope: RetryEnvelope,
        expectedSession: HostSession,
        expectedDatabase: ClientDatabase,
    ) {
        val expectedApi = SmsSubmissionClients.capture(ApiClient(expectedSession.apiBaseUrl, sessionStore))
        expectedDatabase.updateTask(record.localId, SmsStatus.SUBMITTING)
        statusMessage = "正在安全重试原短信任务…"
        showDashboard()
        executor.execute {
            try {
                if (!retryContextIsCurrent(expectedSession, expectedDatabase)) throw SessionChanged()
                val current = loadVerifiedRetryTask(expectedDatabase, record)
                if (current == null || current.second != envelope ||
                    retryAction(current.first.taskKey, current.first.serverId) != RetryAction.RETRY_SAME_KEY
                ) {
                    mainHandler.post { showToast("保存的任务已变化，未提交重试。") }
                    return@execute
                }
                val accepted = NodeMonitor.holdingNode { expectedApi.createMessage(current.second) }
                if (!retryContextIsCurrent(expectedSession, expectedDatabase)) throw SessionChanged()
                val afterResponse = loadVerifiedRetryTask(expectedDatabase, record)
                if (afterResponse == null || afterResponse.second != envelope) return@execute
                expectedDatabase.updateTask(record.localId, accepted.status, accepted)
                mainHandler.post {
                    if (!retryContextIsCurrent(expectedSession, expectedDatabase)) {
                        refreshRetryAccountIfChanged(expectedSession, expectedDatabase)
                        return@post
                    }
                    statusMessage = "已确认原短信任务。"
                    showDashboard()
                }
            } catch (failure: Exception) {
                if (runCatching { loadVerifiedRetryTask(expectedDatabase, record) }.getOrNull()?.second == envelope) {
                    runCatching { expectedDatabase.updateTask(record.localId, SmsStatus.UNKNOWN) }
                }
                mainHandler.post {
                    if (handleRetrySessionFailure(expectedSession, expectedDatabase, failure)) return@post
                    if (!retryContextIsCurrent(expectedSession, expectedDatabase)) return@post
                    statusMessage = "发送结果仍未确认。任务和原SIM已保留，可稍后安全重试。"
                    showDashboard()
                }
            }
        }
    }

    /** Asks the old phone to call this phone and play a recording. The call
     * then rings like any incoming call; its media logs `test_call=true`. */
    private fun requestTestCall() {
        val expectedSession = session ?: return
        showToast("正在请求测试通话…")
        executor.execute {
            val message = try {
                val reply = ApiClient(expectedSession.apiBaseUrl, sessionStore).requestTestCall()
                com.callagent.host.data.HostRunLog.add("RTC", "test_call requested request=${reply.optString("request_id").take(8)} gateway=${reply.optString("gateway_id").take(8)}")
                "已请求测试通话，Homura 将在几秒内来电"
            } catch (failure: ApiFailure) {
                com.callagent.host.data.HostRunLog.add("RTC", "test_call request_failed status=${failure.httpStatus} code=${failure.code}")
                when (failure.code) {
                    "TEST_CALL_UNSUPPORTED" -> "当前服务器节点不支持测试通话，请先升级服务器"
                    "GATEWAY_BUSY" -> "Homura 正在通话，或已有一次测试通话在进行"
                    "GATEWAY_UNAVAILABLE" -> "Homura 离线或通话功能未就绪"
                    else -> "测试通话请求失败（${failure.code.ifBlank { failure.httpStatus.toString() }}）"
                }
            } catch (failure: Exception) {
                com.callagent.host.data.HostRunLog.add("RTC", "test_call request_failed error=${failure.javaClass.simpleName}")
                "测试通话请求失败，请检查网络"
            }
            mainHandler.post { showToast(message) }
        }
    }

    private fun syncFromServer(showProgress: Boolean) {
        if (session == null || syncing) return
        val expectedSession = session ?: return
        val expectedDatabase = database
        syncing = true
        if (showProgress) {
            statusMessage = REFRESHING_STATUS
            showDashboard()
        }
        executor.execute {
            // Set once the old phone's status and SIMs came back: a later failure
            // (SMS, call history, hosts) does not make the server unreachable.
            var fetchedGateway: Pair<GatewaySnapshot, List<SimLine>>? = null
            try {
                if (sessionStore.read()?.sameSessionInstance(expectedSession) != true) throw SessionChanged()
                val api = ApiClient(expectedSession.apiBaseUrl, sessionStore)
                val oldRevision = expectedDatabase.loadGateway()?.mappingRevision
                val remoteGateways = api.listGateways()
                val current = remoteGateways.firstOrNull()
                    ?: throw NoPairedGateway()
                val (_, remoteSims) = api.listSims(current.gatewayId)
                fetchedGateway = current to remoteSims
                val mappingChanged = oldRevision != null && oldRevision != current.mappingRevision
                expectedDatabase.saveGateway(current)
                expectedDatabase.replaceSims(remoteSims)
                syncSms(api)
                val remoteCallPage = runCatching { api.listCallHistoryPage(cursor = null, limit = 100) }.getOrNull()
                val mergedCallSnapshot = remoteCallPage?.let { page ->
                    val prior = expectedDatabase.syncStateValue(SYNC_KEY_CALL_HISTORY)?.let(CallHistoryCache::parse)
                    val merged = CallHistoryCache.merge(prior?.first.orEmpty(), page.first)
                    val stale = CallHistoryCache.staleLiveCalls(merged, page.first.map { it.callId }.toSet(), System.currentTimeMillis())
                    val refreshed = if (stale.isEmpty()) emptyList() else CallHistoryCache.refreshStale(stale, callLookups(api))
                    CallHistoryCache.merge(merged, refreshed) to page.second
                }
                if (mergedCallSnapshot != null && sessionStore.read()?.sameSessionInstance(expectedSession) == true) {
                    expectedDatabase.saveSyncStateValue(SYNC_KEY_CALL_HISTORY, CallHistoryCache.encode(mergedCallSnapshot.first, mergedCallSnapshot.second))
                }
                val pairedHostsRefresh = refreshPairedHosts(api)
                if (sessionStore.read()?.sameSessionInstance(expectedSession) != true) throw SessionChanged()
                when (pairedHostsRefresh) {
                    is PairedHostsRefresh.Loaded -> expectedDatabase.saveSyncStateValue(
                        SYNC_KEY_PAIRED_HOSTS,
                        encodePairedHosts(pairedHostsRefresh.items)
                    )
                    PairedHostsRefresh.Unsupported -> expectedDatabase.saveSyncStateValue(
                        SYNC_KEY_PAIRED_HOSTS,
                        PAIRED_HOSTS_UNSUPPORTED
                    )
                    PairedHostsRefresh.TemporarilyUnavailable -> Unit
                }
                mainHandler.post {
                    syncing = false
                    if (isDestroyed) return@post
                    if (sessionStore.read()?.sameSessionInstance(expectedSession) != true || database !== expectedDatabase) {
                        showCurrentSession("配对账户已变化，已切换到该账户自己的缓存。")
                        return@post
                    }
                    session = sessionStore.read()
                    serverLink = ServerLink.Connected
                    gateway = current
                    sims = remoteSims
                    if (remoteCallPage != null) {
                        callHistory = CallHistoryCache.merge(callHistory, mergedCallSnapshot?.first ?: remoteCallPage.first)
                        callHistoryCursor = mergedCallSnapshot?.second ?: remoteCallPage.second
                    }
                    when (val hostRefresh = pairedHostsRefresh) {
                        is PairedHostsRefresh.Loaded -> {
                            pairedHosts = hostRefresh.items
                            pairedHostsAvailable = true
                            pairedHostsRefreshIssue = null
                        }
                        PairedHostsRefresh.Unsupported -> {
                            pairedHosts = emptyList()
                            pairedHostsAvailable = false
                            pairedHostsRefreshIssue = null
                        }
                        PairedHostsRefresh.TemporarilyUnavailable -> {
                            pairedHostsRefreshIssue = if (pairedHostsAvailable == true) {
                                "主机列表暂时无法更新，当前显示上次结果。点击刷新重试。"
                            } else {
                                "主机列表暂时无法载入。点击刷新重试。"
                            }
                        }
                    }
                    if (mappingChanged) {
                        selectedSimId = null
                        statusMessage = "Homura 的 SIM 绑定已变化，发送前请重新选择 SIM。"
                    }
                    if (statusMessage == REFRESHING_STATUS || statusMessage.startsWith(OFFLINE_STATUS_PREFIX)) statusMessage = ""
                    gateway = database.loadGateway() ?: gateway
                    showDashboard()
                }
            } catch (failure: Exception) {
                mainHandler.post {
                    syncing = false
                    if (isDestroyed) return@post
                    if (failure is SessionChanged) {
                        showCurrentSession("配对账户已变化，已切换到该账户自己的缓存。")
                    } else if (failure is SessionNeedsPairing || sessionStore.read() == null) {
                        session = null
                        switchDatabase(null)
                        showPairing("配对会话已过期或被撤销，请重新配对此手机。")
                    } else if (failure is NoPairedGateway) {
                        serverLink = ServerLink.Connected
                        statusMessage = failure.message.orEmpty()
                        refreshGatewayStatusCard()
                        updateDialPad()
                    } else if (fetchedGateway != null && database === expectedDatabase &&
                        sessionStore.read()?.sameSessionInstance(expectedSession) == true
                    ) {
                        // The server answered for the old phone; only a later part of the sync failed.
                        serverLink = ServerLink.Connected
                        gateway = fetchedGateway?.first
                        sims = fetchedGateway?.second.orEmpty()
                        statusMessage = "部分数据同步失败，稍后会自动重试。${apiFailureText(failure)}"
                        refreshGatewayStatusCard()
                        updateDialPad()
                    } else {
                        serverLink = ServerLink.Unreachable(serverUnreachableReason(failure))
                        statusMessage = "$OFFLINE_STATUS_PREFIX，当前显示缓存的 SIM 网关、SIM 和短信。${apiFailureText(failure)}"
                        // Cached data did not change; rebuilding the whole screen every
                        // failed 30 s sync would flicker and drop taps. Only re-age the status card.
                        refreshGatewayStatusCard()
                        updateDialPad()
                    }
                }
            }
        }
    }

    private fun syncSms(api: ApiClient) {
        val expectedSession = sessionStore.read() ?: throw SessionChanged()
        val syncDatabase = database
        val sessionIsCurrent = {
            val latest = sessionStore.read()
            latest != null && expectedSession.sameSessionInstance(latest) && syncDatabase === database
        }
        if (!sessionIsCurrent()) throw SessionChanged()
        val historicalBaseline = syncDatabase.isHistoricalBaseline()
        if (historicalBaseline) syncDatabase.beginHistoricalBaseline()
        val existingCursor = syncDatabase.eventCursor()
        if (existingCursor == null) {
            var snapshotCursor: String? = null
            var pages = 0
            do {
                val page = api.listMessages(cursor = snapshotCursor)
                syncDatabase.applyRemoteSnapshotPage(page.items, sessionIsCurrent,
                    forceHistoricalBaseline = historicalBaseline)
                snapshotCursor = page.nextCursor
                pages++
            } while (snapshotCursor != null && pages < 10)
        }

        var cursor = existingCursor
        var pageCount = 0
        do {
            val page = api.listEvents(cursor)
            if (page.resyncRequired) {
                var snapshotCursor: String? = null
                var snapshots = 0
                val snapshotBaseline = syncDatabase.isHistoricalBaseline()
                do {
                    val snapshot = api.listMessages(cursor = snapshotCursor)
                    syncDatabase.applyRemoteSnapshotPage(snapshot.items, sessionIsCurrent,
                        forceHistoricalBaseline = snapshotBaseline)
                    snapshotCursor = snapshot.nextCursor
                    snapshots++
                } while (snapshotCursor != null && snapshots < 10)
            }
            val advance = page.nextCursor ?: page.lastItemCursor
            val result = syncDatabase.applyRemoteEventPage(
                page.messages, cursor, advance, sessionIsCurrent
            )
            if (!sessionIsCurrent()) throw SessionChanged()
            if (!result.committed) {
                cursor = syncDatabase.eventCursor()
            } else {
                cursor = if (page.nextCursor != null && page.nextCursor != cursor) page.nextCursor else null
            }
            pageCount++
        } while (cursor != null && pageCount < 10)

        if (cursor == null && historicalBaseline && sessionIsCurrent()) syncDatabase.finishHistoricalBaseline()
        syncDatabase.loadOutboundTasks()
            .filter { it.serverId != null && it.status !in setOf(SmsStatus.DELIVERED, SmsStatus.FAILED, SmsStatus.EXPIRED) }
            .takeLast(50)
            .forEach { task ->
                val detail = api.getMessage(task.serverId!!)
                if (!sessionIsCurrent()) throw SessionChanged()
                if (detail != null) syncDatabase.upsertRemoteMessage(detail)
            }
        if (sessionIsCurrent()) {
            syncDatabase.eventCursor()?.let { committedCursor ->
                runCatching { api.acknowledgeEventCursor(committedCursor) }
            }
        }
    }

    private fun refreshPairedHosts(api: ApiClient): PairedHostsRefresh = try {
        PairedHostsRefresh.Loaded(api.listPairedHosts())
    } catch (failure: ApiFailure) {
        when (failure.httpStatus) {
            404 -> PairedHostsRefresh.Unsupported
            401 -> throw failure
            else -> PairedHostsRefresh.TemporarilyUnavailable
        }
    } catch (failure: SessionChanged) {
        throw failure
    } catch (failure: SessionNeedsPairing) {
        throw failure
    } catch (_: Exception) {
        PairedHostsRefresh.TemporarilyUnavailable
    }

    private fun confirmUnpair() {
        MaterialAlertDialogBuilder(this)
            .setTitle("解除此手机配对？")
            .setMessage("服务器将撤销此客户端的登录凭据。确认后会关闭后台接收，并清除此手机同步的短信和网关缓存。请先导出需要保留的短信；已导入本机归档和外部备份会保留。")
            .setNegativeButton("取消", null)
            .setPositiveButton("解除配对") { _, _ ->
                executor.execute {
                    try {
                        // Other nodes first, so none can take over after this one is revoked.
                        runCatching { HostNodes.forgetAll(applicationContext) }
                        client().revoke()
                        runCatching { HostBackgroundRuntime.setEnabled(applicationContext, false) }
                        database.clearAll()
                        mainHandler.post {
                            session = null
                            switchDatabase(null)
                            pairingForm.clear()
                            gateway = null
                            sims = emptyList()
                            pairedHosts = emptyList()
                            pairedHostsAvailable = null
                            pairedHostsRefreshIssue = null
                            selectedSimId = null
                            statusMessage = ""
                            showPairing()
                        }
                    } catch (failure: Exception) {
                        mainHandler.post {
                            if (failure is SessionChanged) {
                                showCurrentSession("解除配对期间账户已变化。")
                            } else {
                                statusMessage = "未能确认服务器已撤销此手机，凭据和缓存已保留，可稍后重试。${apiFailureText(failure)}"
                                showDashboard()
                            }
                        }
                    }
                }
            }
            .show()
    }

    private fun saveVisibleDraft() {
        if (bindingDraft || composeBody == null) return
        val simId = draftSimId ?: return
        val recipient = composeRecipient?.text?.toString() ?: draftPeer ?: return
        val text = composeBody?.text?.toString().orEmpty()
        runCatching {
            // A line keeps one draft: only looking at a conversation must not empty the one for another.
            if (composeRecipient == null && text.isEmpty()) {
                val country = smsCountryLookup()(simId)
                val other = database.loadDraft(simId)?.recipient?.let { SmsThreadIndex.key(it, country) != SmsThreadIndex.key(recipient, country) }
                if (other == true) return
            }
            database.saveDraft(SmsDraft(simId, recipient, text))
        }
    }

    private fun client(): ApiClient = ApiClient(sessionStore.read()?.apiBaseUrl ?: preferences.apiBaseUrl, sessionStore)

    private fun showCurrentSession(message: String) {
        val previous = session
        val latest = sessionStore.read() ?: runCatching { HostNodes.recoverActive(this) }.getOrNull()
        if (previous != null && latest != null && previous.sameProfile(latest)) {
            // Another server node of the same profile: same local data, so
            // keep the screen and only rebind to the new node.
            session = latest
            switchDatabase(latest)
            statusMessage = "已切换到节点 ${HostNodes.hostLabel(latest.apiBaseUrl)}。"
            showDashboard()
            ensurePairedRuntimeStarted()
            refreshCallAvailability(force = true)
            syncFromServer(showProgress = false)
            return
        }
        session = latest
        navigation = HostNavigationState()
        composerTransfer = null
        selectedSimId = null
        switchDatabase(session)
        statusMessage = message
        if (session == null) showPairing(message) else {
            showDashboard()
            refreshCallAvailability(force = true)
        }
    }

    private fun switchDatabase(ownerSession: HostSession?) {
        val nextName = ownerSession?.databaseName() ?: "host-unpaired.db"
        val nextScope = ownerSession?.nodeScope.orEmpty()
        if (databaseName == nextName && databaseScope == nextScope && ::database.isInitialized) return
        // Availability belongs to this node and account. A failed retired
        // node's late response must not disable the healthy replacement.
        resetCallAvailability()
        if (databaseName.isNotBlank() && databaseName != nextName) {
            CallRuntime.disableForegroundListening(this)
        }
        CallRuntime.restoreForegroundPreference(this, ownerSession)
        if (::database.isInitialized) database.close()
        databaseName = nextName
        databaseScope = nextScope
        database = ClientDatabase(this, nextName, nextScope)
        database.markInterruptedSubmissionsUnknown()
        serverLink = ServerLink.Checking
        gateway = database.loadGateway()
        sims = database.loadSims()
        loadPairedHostsFromCache()
        loadCallHistoryFromCache()
        if (selectedSimId != null && sims.none { it.simId == selectedSimId }) selectedSimId = null
    }

    private fun loadPairedHostsFromCache() {
        val saved = database.syncStateValue(SYNC_KEY_PAIRED_HOSTS)
        when {
            saved == null -> {
                pairedHosts = emptyList()
                pairedHostsAvailable = null
                pairedHostsRefreshIssue = null
            }
            saved == PAIRED_HOSTS_UNSUPPORTED -> {
                pairedHosts = emptyList()
                pairedHostsAvailable = false
                pairedHostsRefreshIssue = null
            }
            else -> runCatching {
                parsePairedHosts(JSONObject().put("items", JSONArray(saved)))
            }.onSuccess { hosts ->
                pairedHosts = hosts
                pairedHostsAvailable = true
                pairedHostsRefreshIssue = "显示上次读取的主机列表；刷新后更新。"
            }.onFailure {
                pairedHosts = emptyList()
                pairedHostsAvailable = null
                pairedHostsRefreshIssue = null
            }
        }
    }

    private fun encodePairedHosts(hosts: List<PairedHost>): String = JSONArray().apply {
        hosts.forEach { host ->
            put(JSONObject()
                .put("id", host.id)
                .put("name", host.name)
                .put("platform", host.platform)
                .put("state", host.state)
                .put("is_self", host.isSelf)
                .apply {
                    host.live?.let { put("live", it) }
                    host.lastActiveAt?.let { put("last_active_at", java.time.Instant.ofEpochMilli(it).toString()) }
                })
        }
    }.toString()

    /** Reads one call from the active node, then from every other paired node. */
    private fun callLookups(active: ApiClient): List<(String) -> RemoteCall?> {
        val app = applicationContext
        val activeSession = sessionStore.read()?.sessionInstanceId
        val others = HostNodes.nodes(app).filter { it.sessionInstanceId != activeSession }.mapNotNull { node ->
            HostNodes.sessionFor(app, node)?.let { session -> ApiClient(session.apiBaseUrl, HostNodes.storeFor(app, node)) }
        }
        return (listOf(active) + others).map { client -> { callId: String -> client.getCall(callId) } }
    }

    private fun loadCallHistoryFromCache() {
        val raw = database.syncStateValue(SYNC_KEY_CALL_HISTORY) ?: run {
            callHistory = emptyList()
            callHistoryCursor = null
            return
        }
        runCatching {
            val parsed = CallHistoryCache.parse(raw)
            callHistory = CallHistoryCache.merge(emptyList(), parsed.first)
            callHistoryCursor = parsed.second
        }.onFailure {
            callHistory = emptyList()
            callHistoryCursor = null
        }
    }

    private fun loadMoreCallHistory() {
        val expectedSession = session ?: return
        val expectedDatabase = database
        val cursor = callHistoryCursor ?: return
        if (callHistoryLoading) return
        callHistoryLoading = true
        renderCallHistoryRows()
        executor.execute {
            val result = runCatching { ApiClient(expectedSession.apiBaseUrl, sessionStore).listCallHistoryPage(cursor, 100) }
            mainHandler.post {
                callHistoryLoading = false
                if (isDestroyed || sessionStore.read()?.sameSessionInstance(expectedSession) != true || database !== expectedDatabase) return@post
                result.onSuccess { (items, nextCursor) ->
                    callHistory = CallHistoryCache.merge(callHistory, items)
                    callHistoryCursor = nextCursor
                    expectedDatabase.saveSyncStateValue(SYNC_KEY_CALL_HISTORY, CallHistoryCache.encode(callHistory, nextCursor))
                }.onFailure { failure -> statusMessage = apiFailureText(failure as? Exception ?: IOException("通话记录暂不可用")) }
                renderCallHistoryRows()
            }
        }
    }

    private fun pairingFailureText(failure: Exception): String = when (failure) {
        is ApiFailure -> "配对失败（${failure.code.ifBlank { "HTTP ${failure.httpStatus}" }}）。请检查服务器地址和一次性配对码。"
        is IOException -> failure.message?.takeIf { it.startsWith("Server URL") || it.startsWith("Enter") || it.startsWith("Pairing code") }
            ?: "无法连接服务器，或配对码被拒绝。"
        else -> "配对失败，请检查服务器地址和配对码。"
    }

    private fun handlePairingOutcome(outcome: com.callagent.host.ui.PairingOperationOutcome) {
        pairingForm.consumeOutcome(outcome.requestId)
        val failure = outcome.failure
        if (failure == null) {
            pairingForm.clear()
            val paired = outcome.session ?: sessionStore.read()
            if (paired == null) {
                statusMessage = "配对已完成但未保存会话，请重新配对。"
                showPairing(statusMessage)
                return
            }
            if (session?.sameSessionInstance(paired) != true) {
                switchDatabase(paired)
                session = paired
                CallRuntime.restoreForegroundPreference(this, paired)
                selectedSimId = null
                navigation = HostNavigationState()
                composerTransfer = null
                statusMessage = "已配对，正在载入 Homura 状态…"
                showDashboard()
                scaffold.post { if (hasWindowFocus()) ensurePairedRuntimeStarted() }
                if (sessionStore.read()?.sameSessionInstance(paired) == true) {
                    syncFromServer(showProgress = true)
                }
                com.callagent.host.push.PushRegistration.sync(this, force = true)
            }
            pendingJoinNodes.takeIf { it.isNotEmpty() }?.let { rest ->
                pendingJoinNodes = emptyList()
                addJoinNodes(rest)
            }
            return
        }
        pendingJoinNodes = emptyList()

        if (failure is SessionChanged) {
            showCurrentSession("其他界面更改了配对账户。")
            return
        }
        if (failure is ApiFailure && failure.code == "INVALID_PAIRING_CODE") {
            pairingForm.clearPairingCode()
        }
        val safe = pairingFailureText(failure)
        statusMessage = safe
        showPairing(safe)
    }

    /** Short cause for the status card: the server answered with an error, or could not be reached at all. */
    private fun serverUnreachableReason(failure: Exception): String = when (failure) {
        is ApiFailure -> "服务器返回错误 ${failure.httpStatus}"
        else -> "无法连接服务器"
    }

    private fun apiFailureText(failure: Exception): String = when (failure) {
        is SessionNeedsPairing -> "会话已撤销，请重新配对此手机。"
        is SessionChanged -> "当前账户已变化。"
        is ApiFailure -> "服务器返回 ${failure.httpStatus}${failure.code.takeIf { it.isNotBlank() }?.let { "（$it）" }.orEmpty()}。"
        else -> networkFailureText(failure)
    }

    /** What a transport failure means for the address the user typed. */
    private fun networkFailureText(failure: Throwable): String {
        val causes = generateSequence(failure) { it.cause }.take(5).toList()
        return when {
            causes.any { it is java.net.UnknownHostException } -> "找不到这个服务器地址（域名无法解析），请检查地址或网络。"
            causes.any { it is java.net.SocketTimeoutException } -> "连接服务器超时，请检查地址、端口和网络。"
            causes.any { it is java.net.ConnectException } -> "无法连接服务器（连接被拒绝或不可达），请检查地址和端口。"
            causes.any { it is javax.net.ssl.SSLException } -> "HTTPS 握手失败，请检查证书或改用正确的 http/https 地址。"
            causes.any { it is java.net.MalformedURLException || it is IllegalArgumentException } -> "服务器地址格式不正确。"
            else -> "连接失败（${failure.javaClass.simpleName}）。"
        }
    }

    private fun shortId(value: String): String = value.take(8)

    /** Body text; [selectable] must be false inside clickable rows, where selection would swallow the tap. */
    private fun body(text: String, selectable: Boolean = true): TextView = MaterialTextView(this).apply {
        this.text = text
        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
        setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        setPadding(0, dp(4), 0, dp(6))
        setTextIsSelectable(selectable)
    }

    /** One short muted line under a group, aligned with the tiles' text. */
    private fun caption(text: String): TextView = MaterialTextView(this).apply {
        this.text = text
        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
        setTextColor(materialColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
        setPadding(dp(16), dp(6), dp(16), dp(2))
    }

    private fun messageCard(text: String, error: Boolean = false): View = MaterialCardView(this).apply {
        radius = dp(20).toFloat()
        cardElevation = dp(1).toFloat()
        strokeWidth = dp(1)
        strokeColor = materialColor(com.google.android.material.R.attr.colorOutlineVariant)
        setCardBackgroundColor(
            materialColor(
                if (error) com.google.android.material.R.attr.colorErrorContainer
                else com.google.android.material.R.attr.colorSurfaceVariant
            )
        )
        layoutParams = fullWidthParams(top = 4, bottom = 8)
        addView(MaterialTextView(this@MainActivity).apply {
            this.text = text
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(
                materialColor(
                    if (error) com.google.android.material.R.attr.colorOnErrorContainer
                    else com.google.android.material.R.attr.colorOnSurfaceVariant
                )
            )
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setTextIsSelectable(true)
        })
    }

    private fun inputField(hint: String, inputTypeValue: Int): TextInputLayout = TextInputLayout(this).apply {
        this.hint = hint
        boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        setBoxCornerRadii(dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat())
        layoutParams = fullWidthParams(top = 4, bottom = 8)
        val input = TextInputEditText(this@MainActivity).apply {
            inputType = inputTypeValue
            textSize = 16f
            minHeight = dp(56)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun button(text: String): MaterialButton = MaterialButton(this).apply {
        this.text = text
        isAllCaps = false
        minHeight = dp(48)
        cornerRadius = dp(24)
        layoutParams = fullWidthParams(top = 6, bottom = 6)
    }

    private fun smallButton(text: String): MaterialButton = button(text).apply {
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f)
        backgroundTintList = android.content.res.ColorStateList.valueOf(materialColor(com.google.android.material.R.attr.colorSecondaryContainer))
        setTextColor(materialColor(com.google.android.material.R.attr.colorOnSecondaryContainer))
        iconTint = android.content.res.ColorStateList.valueOf(materialColor(com.google.android.material.R.attr.colorOnSecondaryContainer))
    }

    private fun showRunLog() {
        val log = com.callagent.host.data.HostRunLog
        val recent = log.tail(this, 80).ifBlank { "暂无记录。" }
        val text = TextView(this).apply {
            this.text = recent
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
        }
        val scroll = android.widget.ScrollView(this).apply { addView(text) }
        scroll.post { scroll.fullScroll(android.view.View.FOCUS_DOWN) }
        MaterialAlertDialogBuilder(this).setTitle("运行日志（最近 80 行）")
            .setView(scroll)
            .setPositiveButton("分享全部") { _, _ ->
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Madoka 运行日志")
                    putExtra(Intent.EXTRA_TEXT, log.export(this@MainActivity))
                }, "导出运行日志"))
            }
            .setNeutralButton("清空") { _, _ -> log.clear(this) }
            .setNegativeButton("关闭", null)
            .show()
    }

    private fun fullWidthParams(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun materialColor(attribute: Int): Int =
        com.google.android.material.color.MaterialColors.getColor(this, attribute, "AppTheme")

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun showToast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}

/** The server answered, but this account has no paired old phone yet. */
private class NoPairedGateway : IOException("此账户还没有配对 SIM 网关")
