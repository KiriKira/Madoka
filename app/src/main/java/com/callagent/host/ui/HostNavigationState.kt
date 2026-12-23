package com.callagent.host.ui

/** The three persistent destinations in the host app's navigation. */
enum class HostTab {
    PHONE,
    MESSAGES,
    SETTINGS,
}

/** The pages behind Settings' first list. */
enum class SettingsSection {
    SERVER,
    DEVICES,
    RECEPTION,
    PERMISSIONS,
    DIAGNOSTICS,
}

/** A home tab or one of its focused editing/detail screens. */
sealed class HostDestination {
    object Home : HostDestination()
    object Dialer : HostDestination()
    data class Conversation(
        val simId: String?,
        val peer: String,
        val isNew: Boolean = false,
    ) : HostDestination()
    data class Settings(val section: SettingsSection) : HostDestination()
}

data class HostNavigationState(
    val tab: HostTab = HostTab.PHONE,
    val destination: HostDestination = HostDestination.Home,
) {
    fun selectTab(tab: HostTab) = copy(tab = tab, destination = HostDestination.Home)

    fun openDialer() = copy(tab = HostTab.PHONE, destination = HostDestination.Dialer)

    fun openConversation(simId: String?, peer: String, isNew: Boolean = false) =
        copy(tab = HostTab.MESSAGES, destination = HostDestination.Conversation(simId, peer, isNew))

    fun openSettings(section: SettingsSection) = copy(tab = HostTab.SETTINGS, destination = HostDestination.Settings(section))

    fun goHome() = copy(destination = HostDestination.Home)

    /**
     * What Back leads to, or null when it leaves the app. With [twoPanes] the
     * dial pad and a settings page are already part of their tab's screen, so
     * Back goes on from the tab instead of appearing to do nothing.
     */
    fun back(twoPanes: Boolean = false): HostNavigationState? {
        val atHome = destination == HostDestination.Home ||
            twoPanes && (destination == HostDestination.Dialer || destination is HostDestination.Settings)
        return when {
            !atHome -> goHome()
            tab != HostTab.PHONE -> selectTab(HostTab.PHONE)
            else -> null
        }
    }

    /**
     * The same place on a screen of another size. Folding the phone turns the
     * two-pane phone screen into the dial pad when a number was being typed
     * beside the call list, so the number is not left behind.
     */
    fun resized(fromTwoPanes: Boolean, toTwoPanes: Boolean, typedNumber: String): HostNavigationState = when {
        !fromTwoPanes || toTwoPanes || tab != HostTab.PHONE -> this
        typedNumber.isNotBlank() -> openDialer()
        else -> goHome()
    }
}
