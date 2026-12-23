package com.callagent.host

import android.Manifest
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import com.callagent.host.contacts.ContactDirectory
import com.callagent.host.contacts.ContactEntry
import com.callagent.host.data.CallHistoryCache
import com.callagent.host.data.ClientDatabase
import com.callagent.host.data.GatewaySnapshot
import com.callagent.host.data.HostSession
import com.callagent.host.data.RemoteCall
import com.callagent.host.data.SessionStore
import com.callagent.host.data.SimLine
import com.callagent.host.data.SmsRecord
import com.callagent.host.data.SmsStatus
import com.callagent.host.data.clientDatabaseName
import com.callagent.host.ui.ContactPickerView
import com.google.android.material.navigation.NavigationBarView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.security.Provider
import java.security.Security
import java.time.Instant

/** Going back and forth between the tabs of a paired phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTabsTest {
    private companion object {
        const val COVER = "w416dp-h657dp-port-xhdpi"
        const val INNER = "w932dp-h704dp-land-xhdpi"
    }

    private val app get() = RuntimeEnvironment.getApplication()
    private val now = Instant.now()
    private val session = HostSession("tabs", "https://127.0.0.1:1/v1", "owner-tabs", "device-tabs", "client",
        "a", "2099-01-01T00:00:00Z", "r", "2099-01-01T00:00:00Z")
    private val databaseName = clientDatabaseName(session.apiBaseUrl, session.ownerId, session.deviceId)
    private var keyStore: Provider? = null

    @Before
    fun setup() {
        listOf("host-session", "host-settings", "host-dial-pad").forEach { app.getSharedPreferences(it, 0).edit().clear().commit() }
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION", Manifest.permission.READ_CONTACTS)
        keyStore = Security.getProvider("AndroidKeyStore")
        Security.removeProvider("AndroidKeyStore")
        TestAndroidKeyStoreBacking.keys.clear()
        Security.insertProviderAt(RobolectricAndroidKeyStoreProvider(), 1)
        app.deleteDatabase(databaseName)
        assertTrue(SessionStore(app).writeIfCurrent(null, session))
        database { db ->
            db.saveGateway(GatewaySnapshot("gw", "Old phone", true, now.toString(), 1, false, true, 80, false))
            db.replaceSims(listOf(SimLine("sim", 0, "Test SIM", null, null, "active", 1, true, "in_service")))
            repeat(150) { db.upsertRemoteMessage(sms("m$it", peer(it), "text $it", now.minusSeconds(60L * it))) }
            db.saveSyncStateValue("call_history_snapshot_v1", CallHistoryCache.encode((0 until 150).map { call(it) }, null))
        }
    }

    @After
    fun cleanUp() {
        runCatching { SessionStore(app).clearIfCurrent(session) }
        app.deleteDatabase(databaseName)
        TestAndroidKeyStoreBacking.keys.clear()
        Security.removeProvider("AndroidKeyStore")
        keyStore?.let { Security.insertProviderAt(it, 1) }
    }

    @Test
    @Config(qualifiers = COVER)
    fun aTabIsAsItWasLeft() = launch { activity ->
        val calls = activity.view<ViewGroup>(R.id.call_history_list)
        val first = calls.getChildAt(1)
        val scroll = activity.view<ScrollView>(R.id.main_content_scroll)
        scroll.scrollTo(0, 2_000)
        select(activity, R.id.tab_messages)
        assertFalse("one page at a time", calls.isShown || activity.view<View>(R.id.call_history_search).isShown || activity.view<View>(R.id.dialer_open).isShown)
        assertTrue(activity.view<View>(R.id.sms_thread_list).isShown && activity.view<View>(R.id.sms_compose_fab).isShown)
        assertEquals("a new page starts at its beginning", 0, scroll.scrollY)
        val threads = activity.view<ViewGroup>(R.id.sms_thread_list)
        val firstThread = threads.getChildAt(0)
        scroll.scrollTo(0, 1_000)

        select(activity, R.id.tab_phone)
        assertSame(calls, activity.view(R.id.call_history_list))
        assertSame("nothing new, nothing rebuilt", first, calls.getChildAt(1))
        assertTrue(calls.isShown && activity.view<View>(R.id.dialer_open).isShown)
        assertFalse(threads.isShown || activity.view<View>(R.id.sms_compose_fab).isShown)
        assertEquals(2_000, scroll.scrollY)
        select(activity, R.id.tab_messages)
        assertSame(firstThread, threads.getChildAt(0))
        assertEquals(1_000, scroll.scrollY)
    }

    @Test
    @Config(qualifiers = COVER)
    fun whatArrivedMeanwhileIsThereAtOnce() = launch { activity ->
        select(activity, R.id.tab_messages)
        val threads = activity.view<ViewGroup>(R.id.sms_thread_list)
        val kept = threads.getChildAt(1)
        select(activity, R.id.tab_phone)
        // Another connection, like the background service has.
        database { it.upsertRemoteMessage(sms("late", peer(0), "just in", now.plusSeconds(5))) }
        activity.view<NavigationBarView>(R.id.main_bottom_navigation).selectedItemId = R.id.tab_messages
        assertTrue("in the frame that shows the page", "just in" in texts(threads.getChildAt(0)))
        assertSame("only that conversation changed", kept, threads.getChildAt(1))

        val calls = activity.view<ViewGroup>(R.id.call_history_list)
        ReflectionHelpers.setField(activity, "callHistory", listOf(call(-1).copy(from = "+15559990000")) + (0 until 150).map(::call))
        activity.view<NavigationBarView>(R.id.main_bottom_navigation).selectedItemId = R.id.tab_phone
        assertTrue("+15559990000" in texts(calls.getChildAt(1)))
    }

    @Test
    @Config(qualifiers = COVER)
    fun aLongCallHistoryIsShownAHundredAtATime() = launch { activity ->
        val calls = activity.view<ViewGroup>(R.id.call_history_list)
        fun rows() = descendants(calls).count { it.id == R.id.call_history_item }
        assertEquals(100, rows())
        texts(calls).let { assertTrue("the rest is one tap away: ${it.last()}", it.last() == "更早通话") }
        descendants(calls).last { it is TextView && it.text.toString() == "更早通话" }.performClick()
        idle()
        assertEquals(150, rows())
        assertFalse("nothing older to ask for", "更早通话" in texts(calls))
        activity.view<EditText>(R.id.call_history_search).setText("+15550000149")
        idle()
        assertEquals("a search looks through all of them", 1, rows())
    }

    @Test
    @Config(qualifiers = INNER)
    fun unfoldedTheContactsStayBesideTheCalls() = launch { activity ->
        val people = ContactDirectory.people(listOf("张三丰", "陈晓东").mapIndexed { index, name ->
            ContactEntry(index.toLong(), index.toLong(), name, "138 0013 800$index", "+861380013800$index")
        })
        ReflectionHelpers.setField(activity, "contactPeople", people)
        ReflectionHelpers.setField(activity, "contactsLoaded", true)
        ReflectionHelpers.getField<ContactPickerView>(activity, "contactPicker").setPeople(people)
        idle()
        val contacts = activity.view<ViewGroup>(R.id.dialer_contact_list)
        assertTrue("张三丰" in texts(contacts))
        select(activity, R.id.tab_messages)
        assertFalse(contacts.isShown)
        assertTrue(activity.view<View>(R.id.detail_placeholder).isShown)
        select(activity, R.id.tab_phone)
        assertSame(contacts, activity.view(R.id.dialer_contact_list))
        assertTrue(contacts.isShown && activity.view<View>(R.id.dialer_panel).isShown)

        // A new message borrows the contacts to choose its recipient; the phone tab takes them back.
        select(activity, R.id.tab_messages)
        activity.view<View>(R.id.sms_compose_fab).performClick()
        idle()
        assertTrue("张三丰" in texts(activity.view(R.id.sms_recipient_contacts)))
        select(activity, R.id.tab_phone)
        val again = activity.view<ViewGroup>(R.id.dialer_contact_list)
        assertTrue(again.isShown && "张三丰" in texts(again))
    }

    @Test
    @Config(qualifiers = COVER)
    fun nothingOfTheOldPairingStaysBehind() = launch { activity ->
        select(activity, R.id.tab_messages)
        select(activity, R.id.tab_phone)
        ReflectionHelpers.callInstanceMethod<Unit>(activity, "showPairing", ReflectionHelpers.ClassParameter.from(String::class.java, "已取消配对"))
        idle()
        assertNull(activity.findViewById<View>(R.id.sms_thread_list))
        assertNull(activity.findViewById<View>(R.id.call_history_list))
        select(activity, R.id.tab_messages)
        assertTrue("完成配对后可在这里收发短信。" in texts(activity.view(R.id.sms_thread_list)))
    }

    private fun launch(block: (MainActivity) -> Unit) {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            idle()
            block(controller.get())
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun select(activity: MainActivity, tab: Int) {
        val navigation: NavigationBarView = activity.findViewById(R.id.main_bottom_navigation) ?: activity.view(R.id.main_navigation_rail)
        navigation.selectedItemId = tab
        idle()
    }

    private fun database(block: (ClientDatabase) -> Unit) = ClientDatabase(app, databaseName).use(block)

    private fun peer(index: Int) = "+1555%07d".format(index)

    private fun sms(id: String, peer: String, text: String, at: Instant) = SmsRecord(
        localId = "local-$id", serverId = id, commandId = null, simId = "sim", mappingRevision = 1, direction = "inbound",
        from = peer, to = null, text = text, status = SmsStatus.DELIVERED, createdAt = at.toString(), expiresAt = null,
        partCount = 1, parts = emptyList(), taskKey = null, gatewayId = "gw", idempotencyBody = null)

    private fun call(index: Int) = RemoteCall(callId = "call-$index", gatewayId = "gw", clientId = null, simId = "sim", mappingRevision = 1,
        direction = "incoming", state = "ended", stateRevision = 1, from = peer(index), to = null,
        createdAt = now.minusSeconds(600L * index).toString(), expiresAt = null)

    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2))

    private fun texts(view: View): List<String> = descendants(view).filterIsInstance<TextView>().map { it.text.toString() }.toList()

    private fun <T : View> MainActivity.view(id: Int): T = findViewById<T>(id)
        ?: throw AssertionError("missing view " + resources.getResourceEntryName(id))

    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(descendants(view.getChildAt(index)))
    }
}
