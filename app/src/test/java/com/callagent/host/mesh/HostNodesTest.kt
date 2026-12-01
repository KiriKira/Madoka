package com.callagent.host.mesh

import com.callagent.host.RobolectricAndroidKeyStoreProvider
import com.callagent.host.TestAndroidKeyStoreBacking
import com.callagent.host.background.sessionStamp
import com.callagent.host.data.HostSession
import com.callagent.host.data.SessionStore
import com.callagent.host.data.clientDatabaseName
import com.callagent.host.data.databaseName
import com.callagent.host.data.sameProfile
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.security.Provider
import java.security.Security

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HostNodesTest {
    private val app = RuntimeEnvironment.getApplication()
    private var originalProvider: Provider? = null
    private val home = session("home", "https://home.example.test/v1")
    private val vps = session("vps", "https://vps.example.test/v1")

    @Before
    fun setUp() {
        originalProvider = Security.getProvider("AndroidKeyStore")
        Security.removeProvider("AndroidKeyStore")
        TestAndroidKeyStoreBacking.keys.clear()
        Security.insertProviderAt(RobolectricAndroidKeyStoreProvider(), 1)
        clearPreferences()
        assertTrue(SessionStore(app).writeIfCurrent(null, home))
    }

    @After
    fun tearDown() {
        TestAndroidKeyStoreBacking.lookupFailure = null
        clearPreferences()
        TestAndroidKeyStoreBacking.keys.clear()
        Security.removeProvider("AndroidKeyStore")
        originalProvider?.let { Security.insertProviderAt(it, 1) }
    }

    @Test
    fun addingANodeTurnsThePairingIntoAProfileWithoutMovingItsData() {
        val stampBefore = sessionStamp(home)
        val node = HostNodes.register(app, "key-vps", vps, "install-1")

        val active = SessionStore(app).read()!!
        assertEquals(home.sessionInstanceId, active.profileId)
        assertEquals("the first node keeps its database", clientDatabaseName(home.apiBaseUrl, home.ownerId, home.deviceId),
            active.databaseName())
        assertEquals("", active.nodeScope)
        assertEquals("background binding is unchanged", stampBefore, sessionStamp(active))

        val nodes = HostNodes.nodes(app)
        assertEquals(listOf(home.sessionInstanceId, vps.sessionInstanceId), nodes.map { it.sessionInstanceId })
        assertEquals(node, nodes[1])
        val stored = HostNodes.inactiveStore(app, "key-vps").read()!!
        assertTrue(stored.sameProfile(active))
        assertEquals(node.nodeScope, stored.nodeScope)
        assertTrue(HostNodes.isMultiNode(app))
        assertEquals("install-1", HostNodes.installId(app))
    }

    @Test
    fun switchingMovesSessionsBetweenStoresAndKeepsTheProfile() {
        HostNodes.register(app, "key-vps", vps, "install-1")
        val homeKey = HostNodes.nodes(app).first().key

        val switched = HostNodes.activate(app, "key-vps")!!
        assertEquals(vps.sessionInstanceId, switched.sessionInstanceId)
        val active = SessionStore(app).read()!!
        assertEquals(vps.sessionInstanceId, active.sessionInstanceId)
        assertEquals(vps.refreshToken, active.refreshToken)
        assertEquals("key-vps", HostNodes.activeNode(app)?.key)
        assertEquals(sessionStamp(home), sessionStamp(active))
        assertNull("the active node's own store is emptied", HostNodes.inactiveStore(app, "key-vps").read())
        assertEquals(home.refreshToken, HostNodes.inactiveStore(app, homeKey).read()?.refreshToken)

        assertEquals(home.sessionInstanceId, HostNodes.activate(app, homeKey)?.sessionInstanceId)
        assertEquals(home.sessionInstanceId, SessionStore(app).read()?.sessionInstanceId)
        assertEquals(vps.refreshToken, HostNodes.inactiveStore(app, "key-vps").read()?.refreshToken)
    }

    @Test
    fun losingTheActivePairingFallsBackToAnotherNode() {
        HostNodes.register(app, "key-vps", vps, "install-1")
        assertTrue(SessionStore(app).clearIfCurrent(SessionStore(app).read()!!))
        val recovered = HostNodes.recoverActive(app)
        assertEquals(vps.sessionInstanceId, recovered?.sessionInstanceId)
        assertNull("nothing to recover while a node is active", HostNodes.recoverActive(app))
    }

    @Test
    fun aLostOrUnreadablePairingIsToldApartFromAWorkingOne() {
        val node = HostNodes.register(app, "key-vps", vps, "install-1")
        assertEquals(HostNodes.PairingState.PRESENT, HostNodes.pairingState(app, node))

        SessionStore.forgetDecryptedForTest()
        TestAndroidKeyStoreBacking.lookupFailure = { java.security.KeyStoreException("busy") }
        try {
            assertEquals(HostNodes.PairingState.UNREADABLE, HostNodes.pairingState(app, node))
            assertNull("an unreadable active store is not recovered over", HostNodes.recoverActive(app))
            assertNull("nor switched over", HostNodes.activate(app, "key-vps"))
        } finally {
            TestAndroidKeyStoreBacking.lookupFailure = null
        }
        assertEquals("nothing was lost", HostNodes.PairingState.PRESENT, HostNodes.pairingState(app, node))

        HostNodes.inactiveStore(app, "key-vps").clear()
        assertEquals(HostNodes.PairingState.MISSING, HostNodes.pairingState(app, node))
        assertEquals(node, HostNodes.nodeNeedingPairing(app, "https://VPS.example.test/"))
        assertNull(HostNodes.nodeNeedingPairing(app, home.apiBaseUrl))
    }

    @Test
    fun aLostNodeIsPairedAgainInPlace() {
        MockWebServer().use { server ->
            server.dispatcher = pairingServer("install-1")
            server.start()
            val url = server.url("/v1").toString().trimEnd('/')
            val lost = HostNodes.register(app, "key-vps", vps.copy(apiBaseUrl = url), "install-1")
            HostNodes.inactiveStore(app, "key-vps").clear()
            val before = HostNodes.nodes(app)

            val repaired = HostNodes.repair(app, "key-vps", "code-1", "Fold")

            assertEquals("same key, place and data scope", lost.copy(sessionInstanceId = repaired.sessionInstanceId), repaired)
            assertNotEquals(lost.sessionInstanceId, repaired.sessionInstanceId)
            assertEquals(before.map { it.key }, HostNodes.nodes(app).map { it.key })
            val stored = HostNodes.inactiveStore(app, "key-vps").read()!!
            assertEquals(repaired.sessionInstanceId, stored.sessionInstanceId)
            assertEquals("access-new", stored.accessToken)
            assertTrue(stored.sameProfile(SessionStore(app).read()!!))
            assertEquals(lost.nodeScope, stored.nodeScope)
            assertEquals(HostNodes.PairingState.PRESENT, HostNodes.pairingState(app, repaired))
            assertEquals("the repaired node can be switched to", repaired.sessionInstanceId,
                HostNodes.activate(app, "key-vps")?.sessionInstanceId)
            assertFalse("no scratch store is left behind",
                java.io.File(app.applicationInfo.dataDir, "shared_prefs").list().orEmpty().any { it.contains("repair-") })
        }
    }

    @Test
    fun aServerWithAnotherGatewayCannotRepairTheNode() {
        MockWebServer().use { server ->
            server.dispatcher = pairingServer("install-other")
            server.start()
            val url = server.url("/v1").toString().trimEnd('/')
            val lost = HostNodes.register(app, "key-vps", vps.copy(apiBaseUrl = url), "install-1")
            HostNodes.inactiveStore(app, "key-vps").clear()

            val failure = runCatching { HostNodes.repair(app, "key-vps", "code-1", "Fold") }.exceptionOrNull()
            assertTrue(failure is NodeSetupFailure)
            assertEquals("the node is unchanged", lost, HostNodes.nodes(app)[1])
            assertNull(HostNodes.inactiveStore(app, "key-vps").read())
        }
    }

    @Test
    fun aWorkingNodeIsNotRepaired() {
        HostNodes.register(app, "key-vps", vps, "install-1")
        val failure = runCatching { HostNodes.repair(app, "key-vps", "code-1", "Fold") }.exceptionOrNull()
        assertTrue(failure is NodeSetupFailure)
    }

    private fun pairingServer(installId: String) = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse = when {
            request.path == "/v1/pairings/claim" -> MockResponse().setBody(JSONObject()
                .put("owner_id", "owner-vps").put("device_id", "device-new").put("role", "client")
                .put("access_token", "access-new").put("access_expires_at", "2099-01-01T00:00:00Z")
                .put("refresh_token", "refresh-new").put("refresh_expires_at", "2099-01-02T00:00:00Z").toString())
            request.path == "/v1/gateways" -> MockResponse().setBody(JSONObject().put("items", JSONArray()
                .put(JSONObject().put("gateway_id", "gw").put("install_id", installId).put("online", true))).toString())
            request.path == "/v1/auth/revoke" -> MockResponse().setResponseCode(204)
            else -> MockResponse().setResponseCode(404)
        }
    }

    @Test
    fun reorderAcceptsOnlyAPermutation() {
        HostNodes.register(app, "key-vps", vps, "install-1")
        val keys = HostNodes.nodes(app).map { it.key }
        assertFalse(HostNodes.reorder(app, keys.take(1)))
        assertTrue(HostNodes.reorder(app, keys.reversed()))
        assertEquals(keys.reversed(), HostNodes.nodes(app).map { it.key })
    }

    @Test
    fun aFreshStandalonePairingIgnoresTheOldNodeList() {
        HostNodes.register(app, "key-vps", vps, "install-1")
        val active = SessionStore(app).read()!!
        assertTrue(SessionStore(app).clearIfCurrent(active))
        val other = session("other", "https://other.example.test/v1")
        assertTrue(SessionStore(app).writeIfCurrent(null, other))
        assertTrue(HostNodes.nodes(app).isEmpty())
        assertFalse(HostNodes.isMultiNode(app))
        assertNotEquals(sessionStamp(home), sessionStamp(other))
    }

    @Test
    fun healthSurvivesAReload() {
        HostNodes.register(app, "key-vps", vps, "install-1")
        val health = NodeHealth(consecutiveSuccesses = 2, rttMillis = 70, gatewayOnline = true, checkedAt = 5,
            gatewayId = "gw-vps", callReady = true)
        HostNodes.recordHealth(app, mapOf("key-vps" to health))
        assertEquals(health, HostNodes.health(app)["key-vps"])
    }

    private fun clearPreferences() {
        SessionStore.forgetDecryptedForTest()
        listOf("host-session", "host-nodes", "host-node-key-vps", "session-keystore").forEach {
            app.getSharedPreferences(it, 0).edit().clear().commit()
        }
        app.getSharedPreferences("host-nodes", 0).all.clear()
        java.io.File(app.applicationInfo.dataDir, "shared_prefs").listFiles()
            ?.filter { it.name.startsWith("host-node-") }
            ?.forEach { app.getSharedPreferences(it.name.removeSuffix(".xml"), 0).edit().clear().commit() }
    }

    private fun session(id: String, url: String) = HostSession(
        sessionInstanceId = "instance-$id",
        apiBaseUrl = url,
        ownerId = "owner-$id",
        deviceId = "device-$id",
        role = "client",
        accessToken = "access-$id",
        accessExpiresAt = "2099-01-01T00:00:00Z",
        refreshToken = "refresh-$id",
        refreshExpiresAt = "2099-01-02T00:00:00Z",
    )
}
