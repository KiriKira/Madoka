package com.callagent.host.mesh

import com.callagent.host.RobolectricAndroidKeyStoreProvider
import com.callagent.host.TestAndroidKeyStoreBacking
import com.callagent.host.data.HostSession
import com.callagent.host.data.SessionStore
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class RemoteRepairTest {
    private val app = RuntimeEnvironment.getApplication()
    private var originalProvider: Provider? = null
    private val relay = MockWebServer()
    private val target = MockWebServer()
    private val requestId = "3f0c8a52-6a51-4d3e-9a43-0f1d2c7b9e11"
    private val targetNodeId = "bbbbbbbb-0000-4000-8000-000000000002"
    @Volatile private var created: JSONObject? = null
    @Volatile private var answer: (JSONObject) -> JSONObject = { JSONObject().put("status", "pending") }
    @Volatile private var polls = 0

    @Before fun setUp() {
        originalProvider = Security.getProvider("AndroidKeyStore")
        Security.removeProvider("AndroidKeyStore")
        TestAndroidKeyStoreBacking.keys.clear()
        Security.insertProviderAt(RobolectricAndroidKeyStoreProvider(), 1)
        clearPreferences()
        relay.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.path == "/v1/gateways" -> gateways()
                request.method == "POST" && request.path == "/v1/node-pairing-requests" -> {
                    created = JSONObject(request.body.readUtf8())
                    MockResponse().setResponseCode(201).setBody(JSONObject().put("request_id", requestId).put("status", "pending").toString())
                }
                request.path == "/v1/node-pairing-requests/$requestId" -> {
                    polls++
                    MockResponse().setBody(answer(created!!).put("request_id", requestId).toString())
                }
                else -> MockResponse().setResponseCode(404)
            }
        }
        target.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/v1/capabilities" -> MockResponse().setBody(JSONObject().put("protocol_version", 1).put("node_id", targetNodeId).toString())
                "/v1/pairings/claim" -> if (JSONObject(request.body.readUtf8()).optString("pairing_code") == "minted-code")
                    MockResponse().setBody(JSONObject().put("owner_id", "owner-vps").put("device_id", "device-new").put("role", "client")
                        .put("access_token", "access-new").put("access_expires_at", "2099-01-01T00:00:00Z")
                        .put("refresh_token", "refresh-new").put("refresh_expires_at", "2099-01-02T00:00:00Z").toString())
                    else MockResponse().setResponseCode(401)
                "/v1/gateways" -> gateways()
                else -> MockResponse().setResponseCode(404)
            }
        }
        relay.start(); target.start()
        assertTrue(SessionStore(app).writeIfCurrent(null, session("home", url(relay))))
        HostNodes.register(app, "key-vps", session("vps", url(target)), "install-1")
        HostNodes.inactiveStore(app, "key-vps").clear()
    }

    @After fun tearDown() {
        relay.shutdown(); target.shutdown()
        clearPreferences()
        TestAndroidKeyStoreBacking.keys.clear()
        Security.removeProvider("AndroidKeyStore")
        originalProvider?.let { Security.insertProviderAt(it, 1) }
    }

    @Test fun homuraMintsTheCodeAndTheNodeIsPairedInPlace() {
        answer = { request ->
            if (polls < 2) JSONObject().put("status", "pending")
            else JSONObject().put("status", "fulfilled").put("sealed_code", NodePairingSeal.seal(request.getString("client_key"), requestId,
                JSONObject().put("pairing_code", "minted-code").toString().toByteArray()))
        }
        val before = HostNodes.nodes(app).map { it.key }
        val progress = mutableListOf<String>()

        val repaired = RemoteRepair.repair(app, "key-vps", "Fold", onProgress = { progress += it }, sleep = {})

        val sent = created!!
        assertEquals("gw-relay", sent.getString("gateway_id"))
        assertEquals(url(target), sent.getString("target_url"))
        assertEquals("the lost node is named by its identity", targetNodeId, sent.getString("target_node_id"))
        assertFalse("only the public key leaves the phone", sent.toString().contains("PRIVATE"))
        assertEquals(before, HostNodes.nodes(app).map { it.key })
        assertEquals(HostNodes.PairingState.PRESENT, HostNodes.pairingState(app, repaired))
        assertEquals("access-new", HostNodes.inactiveStore(app, "key-vps").read()!!.accessToken)
        assertTrue(progress.any { it.contains("等待 Homura") })
    }

    @Test fun homuraFailureIsExplained() {
        answer = { JSONObject().put("status", "failed").put("failure", "node_unknown") }
        val failure = runCatching { RemoteRepair.repair(app, "key-vps", "Fold", sleep = {}) }.exceptionOrNull()
        assertTrue(failure is NodeSetupFailure)
        assertTrue(failure!!.message!!.contains("节点列表里没有"))
        assertEquals(HostNodes.PairingState.MISSING, HostNodes.pairingState(app, HostNodes.nodes(app)[1]))
    }

    @Test fun silenceTimesOut() {
        val failure = runCatching { RemoteRepair.repair(app, "key-vps", "Fold", sleep = {}, waitMs = 6_000L) }.exceptionOrNull()
        assertTrue(failure!!.message!!.contains("没有响应"))
    }

    private fun gateways() = MockResponse().setBody(JSONObject().put("items", JSONArray()
        .put(JSONObject().put("gateway_id", "gw-relay").put("install_id", "install-1").put("online", true))).toString())

    private fun url(server: MockWebServer) = server.url("/v1").toString().trimEnd('/')

    private fun clearPreferences() {
        SessionStore.forgetDecryptedForTest()
        java.io.File(app.applicationInfo.dataDir, "shared_prefs").listFiles()
            ?.filter { it.name.startsWith("host-") || it.name.startsWith("session-") }
            ?.forEach { app.getSharedPreferences(it.name.removeSuffix(".xml"), 0).edit().clear().commit() }
    }

    private fun session(id: String, url: String) = HostSession("instance-$id", url, "owner-$id", "device-$id", "client",
        "access-$id", "2099-01-01T00:00:00Z", "refresh-$id", "2099-01-02T00:00:00Z")
}
