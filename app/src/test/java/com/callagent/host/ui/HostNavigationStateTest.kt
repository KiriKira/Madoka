package com.callagent.host.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HostNavigationStateTest {
    @Test
    fun startsOnPhoneAndEachTabReturnsToItsHomeScreen() {
        val initial = HostNavigationState()
        assertEquals(HostTab.PHONE, initial.tab)
        assertEquals(HostDestination.Home, initial.destination)

        val dialer = initial.openDialer()
        assertEquals(HostTab.PHONE, dialer.tab)
        assertEquals(HostDestination.Dialer, dialer.destination)
        assertEquals(HostNavigationState(HostTab.MESSAGES), dialer.selectTab(HostTab.MESSAGES))
        assertEquals(HostNavigationState(HostTab.SETTINGS), dialer.selectTab(HostTab.SETTINGS))
    }

    @Test
    fun conversationKeepsSimAndPeerAndBackReturnsToMessages() {
        val detail = HostNavigationState().openConversation("sim-a", "+15550001001")
        assertEquals(HostTab.MESSAGES, detail.tab)
        assertEquals(HostDestination.Conversation("sim-a", "+15550001001"), detail.destination)
        assertEquals(HostNavigationState(HostTab.MESSAGES), detail.back())
    }

    @Test
    fun unknownSimThreadRemainsReadOnlyUntilUserChoosesALine() {
        val unknown = HostNavigationState().openConversation(null, "+15550001002")
        assertEquals(HostDestination.Conversation(null, "+15550001002"), unknown.destination)
        assertEquals(HostDestination.Conversation("sim-b", "+15550001002"),
            unknown.openConversation("sim-b", "+15550001002").destination)
    }

    @Test
    fun backGoesUpThenToThePhoneTabThenLeaves() {
        val section = HostNavigationState().openSettings(SettingsSection.RECEPTION)
        assertEquals(HostNavigationState(HostTab.SETTINGS), section.back())
        assertEquals(HostNavigationState(HostTab.PHONE), HostNavigationState(HostTab.SETTINGS).back())
        assertNull(HostNavigationState().back())
    }

    @Test
    fun besideItsListAPageThatIsAlwaysThereIsNotAStepForBack() {
        assertNull("the dial pad belongs to the unfolded phone screen", HostNavigationState().openDialer().back(twoPanes = true))
        assertEquals(HostNavigationState(HostTab.PHONE), HostNavigationState().openSettings(SettingsSection.SERVER).back(twoPanes = true))
        assertEquals("a conversation is closed first", HostNavigationState(HostTab.MESSAGES),
            HostNavigationState().openConversation("sim-a", "+15550001001").back(twoPanes = true))
    }

    @Test
    fun foldingKeepsTheNumberBeingTypedAndTheConversationBeingRead() {
        val phone = HostNavigationState()
        assertEquals(phone.openDialer(), phone.resized(fromTwoPanes = true, toTwoPanes = false, typedNumber = "138"))
        assertEquals(phone, phone.openDialer().resized(fromTwoPanes = true, toTwoPanes = false, typedNumber = ""))
        assertEquals("rotating one page keeps it", phone.openDialer(), phone.openDialer().resized(false, false, ""))
        val conversation = phone.openConversation("sim-a", "+15550001001")
        assertEquals(conversation, conversation.resized(true, false, "138"))
        assertEquals(conversation, conversation.resized(false, true, ""))
    }
}
