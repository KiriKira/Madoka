package com.callagent.host.data

import com.callagent.host.RobolectricAndroidKeyStoreProvider
import com.callagent.host.TestAndroidKeyStoreBacking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.security.KeyStoreException
import java.security.Provider
import java.security.Security

/**
 * A pairing must survive a read that Keystore cannot serve: only data that is
 * itself damaged may stop being offered, and even that is kept aside.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionStoreFailureTest {
    private val app = RuntimeEnvironment.getApplication()
    private val idle = "host-node-idle"
    private val busy = "host-node-busy"
    private var oldProvider: Provider? = null
    private val session = HostSession("instance", "https://example.test/v1", "owner", "device", "client",
        "access", "2099-01-01T00:00:00Z", "refresh", "2099-01-02T00:00:00Z")

    @Before fun setUp() {
        oldProvider = Security.getProvider("AndroidKeyStore")
        Security.removeProvider("AndroidKeyStore")
        TestAndroidKeyStoreBacking.keys.clear()
        TestAndroidKeyStoreBacking.lookupFailure = null
        Security.insertProviderAt(RobolectricAndroidKeyStoreProvider(), 1)
        wipe()
    }

    @After fun tearDown() {
        TestAndroidKeyStoreBacking.lookupFailure = null
        wipe()
        TestAndroidKeyStoreBacking.keys.clear()
        Security.removeProvider("AndroidKeyStore")
        oldProvider?.let { Security.insertProviderAt(it, 1) }
    }

    private fun wipe() {
        listOf(idle, busy, SessionStore.ACTIVE_PREFS, "session-keystore").forEach {
            app.getSharedPreferences(it, 0).edit().clear().commit()
        }
        SessionStore.forgetDecryptedForTest()
    }

    @Test fun aBusyKeystoreOnAColdReadKeepsThePairing() {
        SessionStore(app, idle).replace(session)
        SessionStore.forgetDecryptedForTest()
        TestAndroidKeyStoreBacking.lookupFailure = { KeyStoreException("system busy") }

        val state = SessionStore(app, idle).readState()
        assertTrue("reported as unreadable, not as unpaired: $state", state is SessionRead.Unreadable)
        assertNotNull("the sealed session is still stored", app.getSharedPreferences(idle, 0).getString("ciphertext", null))

        TestAndroidKeyStoreBacking.lookupFailure = null
        assertEquals(session, SessionStore(app, idle).read())
    }

    @Test fun anUnreadableStoreIsNeverPairedOver() {
        SessionStore(app, idle).replace(session)
        SessionStore.forgetDecryptedForTest()
        TestAndroidKeyStoreBacking.lookupFailure = { KeyStoreException("system busy") }
        assertFalse(SessionStore(app, idle).writeIfCurrent(null, session.copy(sessionInstanceId = "other")))
        TestAndroidKeyStoreBacking.lookupFailure = null
        assertEquals(session, SessionStore(app, idle).read())
    }

    /**
     * The original failure: the key went out of sight, a write generated a new
     * key under the same alias, and only the node that was not rewritten since
     * (the idle one) could never be opened again.
     */
    @Test fun aKeyOutOfSightIsNotReplacedUnderTheSameAlias() {
        SessionStore(app, idle).replace(session)
        SessionStore.forgetDecryptedForTest()
        val original = TestAndroidKeyStoreBacking.keys.toMap()
        TestAndroidKeyStoreBacking.keys.clear()

        assertTrue(SessionStore(app, idle).readState() is SessionRead.Unreadable)
        // An active node keeps refreshing tokens meanwhile.
        SessionStore(app, busy).replace(session.copy(sessionInstanceId = "busy"))
        assertFalse("a new key never takes the old alias", TestAndroidKeyStoreBacking.keys.containsKey(SessionStore.LEGACY_ALIAS))
        assertNotNull(app.getSharedPreferences(idle, 0).getString("ciphertext", null))

        // The old key comes back: both stores open, each with its own key.
        TestAndroidKeyStoreBacking.keys.putAll(original)
        SessionStore.forgetDecryptedForTest()
        assertEquals(session, SessionStore(app, idle).read())
        assertEquals("busy", SessionStore(app, busy).read()!!.sessionInstanceId)
    }

    @Test fun damagedDataIsMovedAsideWithItsReason() {
        SessionStore(app, idle).replace(session)
        app.getSharedPreferences(idle, 0).edit().putString("ciphertext", "AAAAAAAAAAAAAAAAAAAAAAAAAAAA").commit()
        SessionStore.forgetDecryptedForTest()

        val store = SessionStore(app, idle)
        assertEquals(SessionRead.Absent, store.readState())
        assertTrue(store.quarantineReason()!!.contains("AEADBadTagException"))
        assertNull(app.getSharedPreferences(idle, 0).getString("ciphertext", null))
        // A new pairing can be written into the same store.
        assertTrue(store.writeIfCurrent(null, session))
        assertEquals(session, store.read())
    }

    @Test fun aFirstInstallKeepsTheLegacyAlias() {
        SessionStore(app).replace(session)
        assertTrue(TestAndroidKeyStoreBacking.keys.containsKey(SessionStore.LEGACY_ALIAS))
        assertEquals(1, TestAndroidKeyStoreBacking.keys.size)
    }
}
