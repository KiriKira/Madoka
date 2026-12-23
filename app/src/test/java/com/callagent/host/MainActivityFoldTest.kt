package com.callagent.host

import android.Manifest
import android.os.Bundle
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.callagent.host.contacts.ContactDirectory
import com.callagent.host.contacts.ContactEntry
import com.callagent.host.ui.ContactPickerView
import com.callagent.host.ui.DialPadPlacement
import com.callagent.host.ui.HostDestination
import com.callagent.host.ui.HostNavigationState
import com.callagent.host.ui.HostTab
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Finding a contact, and the dial pad, on the screens of a folding phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityFoldTest {
    private companion object {
        const val COVER = "w416dp-h657dp-port-xhdpi"
        const val INNER = "w932dp-h704dp-land-xhdpi"
        const val INNER_UPRIGHT = "w704dp-h932dp-port-xhdpi"
        const val COVER_ON_ITS_SIDE = "w657dp-h416dp-land-xhdpi"
        const val LOW_AND_WIDE = "w900dp-h480dp-land-xhdpi"
    }

    private val app get() = RuntimeEnvironment.getApplication()

    @Before
    fun setup() {
        listOf("host-session", "host-settings", "host-dial-pad").forEach { app.getSharedPreferences(it, 0).edit().clear().commit() }
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION", Manifest.permission.READ_CONTACTS)
    }

    /** The emulator checks look for this list before anything is paired, too. */
    @Test
    @Config(qualifiers = INNER_UPRIGHT)
    fun messagesSayWhatIsMissingInPlaceOfTheListUntilPaired() = launch { controller ->
        val activity = controller.get()
        activity.view<View>(R.id.tab_messages).performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val list = activity.view<ViewGroup>(R.id.sms_thread_list)
        assertEquals(1, list.childCount)
        assertTrue("the prompt takes the list's place", list.isShown && list.height > 0)
    }

    @Test
    @Config(qualifiers = COVER)
    fun contactsCanBeSearchedByNameWithTheSystemKeyboard() = launch { controller ->
        val activity = controller.get()
        activity.view<View>(R.id.dialer_open).performClick()
        val search = activity.view<EditText>(R.id.dialer_search)
        assertEquals("letters, not only digits", InputType.TYPE_CLASS_TEXT, search.inputType and InputType.TYPE_MASK_CLASS)
        assertTrue("tapping it must bring up the keyboard", search.showSoftInputOnFocus)
        withContacts(activity)

        search.setText("zsf")
        assertEquals(listOf("张三丰"), foundNames(activity))
        search.setText("晓东")
        assertEquals(listOf("陈晓东"), foundNames(activity))
        search.setText("")
        activity.view<View>(R.id.keypad_9).performClick()
        activity.view<View>(R.id.keypad_7).performClick()
        assertEquals("the dial pad finds names too", listOf("张三丰"), foundNames(activity))
    }

    @Test
    @Config(qualifiers = COVER)
    fun pickingAContactPutsTheNumberOnTheDialPad() = launch { controller ->
        val activity = controller.get()
        withContacts(activity)
        val search = activity.view<EditText>(R.id.call_history_search)
        search.setText("chen")
        clickText(activity, "陈晓东")
        assertEquals("+8613800138001", activity.view<EditText>(R.id.dialer_destination).text.toString())
        assertTrue("the search has done its work", activity.view<EditText>(R.id.dialer_search).text.isEmpty())
    }

    @Test
    @Config(qualifiers = INNER)
    fun unfoldedTheCallListAndTheDialPadShareTheScreen() = launch { controller ->
        val activity = controller.get()
        assertNotNull(activity.findViewById<View>(R.id.main_navigation_rail))
        assertNull(activity.findViewById<View>(R.id.main_bottom_navigation))
        val list = activity.view<View>(R.id.main_content_scroll).bounds()
        val detail = activity.view<View>(R.id.detail_content_scroll).bounds()
        assertTrue("side by side: $list and $detail", list[2] <= detail[0])
        assertTrue(activity.view<View>(R.id.call_history_search).isShown)
        val pad = activity.view<View>(R.id.dialer_panel)
        assertTrue("no tap needed to reach the pad", pad.isShown)
        assertTrue("a pad for one thumb, not one across the screen", pad.width <= 300 * activity.resources.displayMetrics.density)

        val rail = activity.view<NavigationBarView>(R.id.main_navigation_rail)
        rail.selectedItemId = R.id.tab_messages
        idle()
        assertTrue(activity.view<View>(R.id.detail_placeholder).isShown)
        assertNull("the pad belongs to the phone tab", activity.findViewById<View>(R.id.dialer_panel))
        rail.selectedItemId = R.id.tab_settings
        idle()
        activity.view<View>(R.id.settings_section_diagnostics).performClick()
        idle()
        assertTrue("the list stays beside its page", activity.view<View>(R.id.settings_section_server).isShown)
        assertTrue(activity.view<View>(R.id.settings_run_log).isShown)
    }

    @Test
    @Config(qualifiers = INNER)
    fun theDialPadChangesSidesFoldsAwayAndRemembersIt() = launch { controller ->
        val activity = controller.get()
        val right = activity.view<View>(R.id.dialer_panel).bounds()
        activity.view<View>(R.id.dialer_switch_side).performClick()
        idle()
        val left = activity.view<View>(R.id.dialer_panel).bounds()
        assertTrue("$right then $left", left[2] < right[0])
        assertEquals(DialPadPlacement.Side.LEFT, DialPadPlacement.load(app).side)

        activity.view<View>(R.id.dialer_collapse).performClick()
        idle()
        assertTrue(!activity.view<View>(R.id.dialer_panel).isShown && activity.view<View>(R.id.dialer_open).isShown)
        controller.recreate()
        idle()
        val again = controller.get()
        assertTrue("still folded away", again.view<View>(R.id.dialer_open).isShown)
        again.view<View>(R.id.dialer_open).performClick()
        idle()
        assertEquals("and back on the side it was left", left.toList(), again.view<View>(R.id.dialer_panel).bounds().toList())
    }

    @Test
    @Config(qualifiers = INNER)
    fun foldingThePhoneKeepsTheNumberBeingDialed() = launch { controller ->
        controller.get().view<View>(R.id.keypad_1).performClick()
        controller.get().view<View>(R.id.keypad_3).performClick()
        resize(controller, COVER)
        val folded = controller.get()
        assertEquals("13", folded.view<EditText>(R.id.dialer_destination).text.toString())
        assertTrue("on the dial pad, not back at the call list", folded.view<View>(R.id.dialer_panel).isShown)
        resize(controller, INNER)
        assertEquals("13", controller.get().view<EditText>(R.id.dialer_destination).text.toString())
        assertTrue(controller.get().view<View>(R.id.call_history_search).isShown)
    }

    @Test
    @Config(qualifiers = INNER)
    fun foldingThePhoneKeepsTheSearch() = launch { controller ->
        controller.get().view<EditText>(R.id.call_history_search).setText("zhang")
        controller.get().view<View>(R.id.keypad_1).performClick()
        resize(controller, COVER)
        assertEquals("zhang", controller.get().view<EditText>(R.id.dialer_search).text.toString())
        resize(controller, INNER)
        assertEquals("zhang", controller.get().view<EditText>(R.id.call_history_search).text.toString())
    }

    @Test
    @Config(qualifiers = INNER)
    fun aTappedNumberOpensThePadEvenIfItWasFoldedAway() {
        DialPadPlacement(collapsed = true).save(app)
        launch(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:10086"))) { controller ->
            assertTrue(controller.get().view<View>(R.id.dialer_panel).isShown)
            assertEquals("10086", controller.get().view<EditText>(R.id.dialer_destination).text.toString())
        }
    }

    @Test
    @Config(qualifiers = COVER)
    fun comingBackShowsTheCallThatBeganMeanwhile() = launch { controller ->
        controller.pause()
        val calls = com.callagent.host.calls.CallRuntime.coordinator
        assertTrue(calls.beginOutbound("sim-1", "+12025550108"))
        assertTrue(calls.outboundAuthorized("fixture-return", System.currentTimeMillis() + 60_000, System.currentTimeMillis()))
        try {
            controller.resume()
            idle()
            assertTrue(texts(controller.get()).contains("返回通话"))
            controller.pause()
        } finally {
            calls.failed("fixture-return", "fixture complete")
            calls.clearTerminal("fixture-return")
        }
        controller.resume()
        idle()
        assertTrue("and no longer once it is over", !texts(controller.get()).contains("返回通话"))
    }

    @Test
    @Config(qualifiers = INNER)
    fun aMessageStaysOnTheScreenWithThePadAtTheTop() {
        DialPadPlacement(vertical = 0f).save(app)
        launch { controller ->
            val activity = controller.get()
            ReflectionHelpers.setField(activity, "statusMessage", "测试消息")
            ReflectionHelpers.callInstanceMethod<Unit>(activity, "announceStatus", ReflectionHelpers.ClassParameter.from(String::class.java, "测试消息"))
            idle()
            val message = descendants(activity.window.decorView).filterIsInstance<TextView>().first { it.text.toString() == "测试消息" && it.isShown }
            val bounds = message.bounds()
            assertTrue("${bounds.toList()}", bounds[1] >= activity.view<View>(R.id.dialer_panel).bounds()[3])
        }
    }

    /** What is typed goes along to another line, but never into another conversation. */
    @Test
    @Config(qualifiers = COVER)
    fun choosingALineCarriesTheTextOnlyWithinTheConversation() = launch { controller ->
        val activity = controller.get()
        ReflectionHelpers.setField(activity, "sims", listOf(sim("sim-1", 0), sim("sim-2", 1)))
        val route = HostDestination.Conversation("sim-1", "10086", false)
        navigate(activity, HostNavigationState(HostTab.MESSAGES, route))
        val body = activity.view<EditText>(R.id.sms_body)
        body.setText("first")
        chooseLine(activity, route, 0)
        assertSame("the same line changes nothing", body, activity.view<EditText>(R.id.sms_body))
        body.setText("second")
        ReflectionHelpers.callInstanceMethod<Unit>(activity, "showDashboard")
        idle()
        assertEquals("a sync leaves it alone", "second", activity.view<EditText>(R.id.sms_body).text.toString())

        chooseLine(activity, route, 1)
        assertEquals("second", activity.view<EditText>(R.id.sms_body).text.toString())
        navigate(activity, HostNavigationState(HostTab.MESSAGES, HostDestination.Conversation("sim-2", "10010", false)))
        assertEquals("", activity.view<EditText>(R.id.sms_body).text.toString())
        navigate(activity, HostNavigationState(HostTab.MESSAGES, HostDestination.Conversation("sim-2", "10086", false)))
        assertEquals("and is still there on coming back", "second", activity.view<EditText>(R.id.sms_body).text.toString())
    }

    /** Unfolded, the next conversation is one tap away from the one being written in. */
    @Test
    @Config(qualifiers = INNER)
    fun openingAnotherConversationLeavesTheTextBehind() = launch { controller ->
        val activity = controller.get()
        ReflectionHelpers.setField(activity, "sims", listOf(sim("sim-1", 0), sim("sim-2", 1)))
        navigate(activity, HostNavigationState(HostTab.MESSAGES, HostDestination.Conversation("sim-1", "10086", false)))
        activity.view<EditText>(R.id.sms_body).setText("for 10086 only")
        navigate(activity, HostNavigationState(HostTab.MESSAGES, HostDestination.Conversation("sim-1", "10010", false)))
        assertEquals("", activity.view<EditText>(R.id.sms_body).text.toString())
        navigate(activity, HostNavigationState(HostTab.MESSAGES, HostDestination.Conversation("sim-1", "10086", false)))
        assertEquals("for 10086 only", activity.view<EditText>(R.id.sms_body).text.toString())
    }

    @Test
    @Config(qualifiers = LOW_AND_WIDE)
    fun onALowWideWindowThePadCoversNeitherSearchNorList() = launch { controller ->
        val activity = controller.get()
        activity.view<View>(R.id.dialer_open).performClick()
        idle()
        val search = activity.view<View>(R.id.dialer_search).bounds()
        val page = activity.view<View>(R.id.main_content_scroll).bounds()
        val pad = activity.view<View>(R.id.dialer_panel).bounds()
        assertTrue("${search.toList()}, ${page.toList()} and ${pad.toList()}", search[2] <= pad[0] && page[2] <= pad[0] && page[3] > page[1])
    }

    @Test
    @Config(qualifiers = INNER_UPRIGHT)
    fun heldUprightThePadFloatsOverTheContacts() = launch { controller ->
        val activity = controller.get()
        assertNotNull(activity.findViewById<BottomNavigationView>(R.id.main_bottom_navigation))
        activity.view<View>(R.id.dialer_open).performClick()
        idle()
        assertTrue(activity.view<View>(R.id.dialer_grip).isShown)
        val pad = activity.view<View>(R.id.dialer_panel).bounds()
        val page = activity.view<View>(R.id.main_content_scroll)
        assertTrue("the page can be scrolled clear of the pad", page.paddingBottom >= page.bounds()[3] - pad[1])
    }

    @Test
    @Config(qualifiers = COVER_ON_ITS_SIDE)
    fun onALowWindowThePadStandsBesideTheSearch() = launch { controller ->
        val activity = controller.get()
        activity.view<View>(R.id.dialer_open).performClick()
        idle()
        val search = activity.view<View>(R.id.dialer_search).bounds()
        val pad = activity.view<View>(R.id.dialer_panel).bounds()
        assertTrue("${search.toList()} and ${pad.toList()}", search[2] <= pad[0])
        assertTrue("the whole pad is on the screen", pad[3] <= activity.window.decorView.height)
    }

    @Test
    @Config(qualifiers = COVER)
    fun aSyncDoesNotReplaceTheFieldBeingTypedIn() = launch { controller ->
        val activity = controller.get()
        val search = activity.view<EditText>(R.id.call_history_search)
        search.setText("张")
        ReflectionHelpers.callInstanceMethod<Unit>(activity, "showDashboard")
        idle()
        assertSame(search, activity.view<EditText>(R.id.call_history_search))
        assertEquals("张", search.text.toString())
    }

    private fun sim(id: String, slot: Int) = com.callagent.host.data.SimLine(id, slot, "Line $slot", null, null, "active", 1L, true, null)

    private fun navigate(activity: MainActivity, to: HostNavigationState) {
        ReflectionHelpers.callInstanceMethod<Unit>(activity, "navigate", ReflectionHelpers.ClassParameter.from(HostNavigationState::class.java, to))
        idle()
    }

    private fun chooseLine(activity: MainActivity, route: HostDestination.Conversation, index: Int) {
        ReflectionHelpers.callInstanceMethod<Unit>(activity, "chooseConversationSim", ReflectionHelpers.ClassParameter.from(HostDestination.Conversation::class.java, route))
        idle()
        val list = (org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog).listView
        list.performItemClick(list.getChildAt(index), index, index.toLong())
        idle()
    }

    private fun texts(activity: MainActivity): List<String> =
        descendants(activity.window.decorView).filterIsInstance<TextView>().filter { it.isShown }.map { it.text.toString() }.toList()

    private fun launch(intent: android.content.Intent? = null, block: (ActivityController<MainActivity>) -> Unit) {
        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
        try {
            idle()
            block(controller)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    /** Android recreates the activity when the phone is folded or unfolded. */
    private fun resize(controller: ActivityController<MainActivity>, qualifiers: String) {
        val state = Bundle()
        controller.saveInstanceState(state)
        RuntimeEnvironment.setQualifiers(qualifiers)
        controller.recreate()
        idle()
    }

    private fun withContacts(activity: MainActivity) {
        val people = ContactDirectory.people(listOf("张三丰", "陈晓东").mapIndexed { index, name ->
            ContactEntry(index.toLong(), index.toLong(), name, "138 0013 800$index", "+861380013800$index")
        })
        idle()
        ReflectionHelpers.setField(activity, "contactPeople", people)
        ReflectionHelpers.getField<ContactPickerView?>(activity, "contactPicker")?.setPeople(people)
        idle()
    }

    private fun foundNames(activity: MainActivity): List<String> {
        idle()
        return descendants(activity.view(R.id.dialer_contact_list)).filterIsInstance<TextView>()
            .map { it.text.toString() }.filter { it in setOf("张三丰", "陈晓东") }.toList()
    }

    private fun clickText(activity: MainActivity, text: String) {
        idle()
        var view: View? = descendants(activity.window.decorView).filterIsInstance<TextView>().first { it.text.toString() == text }
        while (view != null && !view.isClickable) view = view.parent as? View
        view!!.performClick()
        idle()
    }

    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))

    private fun <T : View> MainActivity.view(id: Int): T = findViewById<T>(id)
        ?: throw AssertionError("missing view " + resources.getResourceEntryName(id))

    /** Left, top, right and bottom on the screen, moved views included. */
    private fun View.bounds(): IntArray = IntArray(2).also(::getLocationInWindow).let { intArrayOf(it[0], it[1], it[0] + width, it[1] + height) }

    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(descendants(view.getChildAt(index)))
    }
}
