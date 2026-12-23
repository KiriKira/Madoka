package com.callagent.host.calls

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Looper
import com.callagent.host.RobolectricAndroidKeyStoreProvider
import com.callagent.host.data.ApiFailure
import com.callagent.host.data.HostSession
import com.callagent.host.data.SessionChanged
import com.callagent.host.data.SessionNeedsPairing
import com.callagent.host.data.SessionStore
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.Security
import java.time.Duration
import java.util.concurrent.CountDownLatch

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], shadows = [StartupTelecomShadow::class])
class CallAuthorityRetryTest {
    @Test fun onlySilenceOverloadAndServerErrorsAreAskedAgain() {
        for (passing in listOf(IOException("route"), SocketTimeoutException(), ApiFailure(503, "", false), ApiFailure(502, "", false),
            ApiFailure(429, "RATE_LIMITED", true))) assertNotNull(passing.toString(), CallAuthorityRetry.delayMillis(passing, 0, 0L))
        for (answer in listOf(ApiFailure(404, "CALL_NOT_FOUND", false), ApiFailure(403, "", false), ApiFailure(401, "", false),
            SessionNeedsPairing(), SessionChanged(), IllegalStateException())) assertNull(answer.toString(), CallAuthorityRetry.delayMillis(answer, 0, 0L))
    }

    @Test fun theFirstRepeatIsQuickAndTheLastWithinThirtySeconds() {
        val lost = IOException("route")
        assertEquals(listOf(250L, 500L, 1000L, 2000L, 2000L), (0..4).map { CallAuthorityRetry.delayMillis(lost, it, 0L) })
        assertNotNull(CallAuthorityRetry.delayMillis(lost, 40, 29_999L))
        assertNull(CallAuthorityRetry.delayMillis(lost, 40, 30_000L))
    }

    @Test fun aCallOutlivesTheFirstRequestsOverANewNetworkFailing() = withCallOverANewNetwork { server, check ->
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AFTER_REQUEST))
        server.enqueue(MockResponse().setBody(remoteCall("dialing")))
        check()
        until("three requests") { server.requestCount == 3 }
        settle()
        assertEquals(CallPhase.DIALING, CallRuntime.currentSession?.phase)
        assertEquals("answered: not asked again", 3, server.requestCount)
    }

    @Test fun aCallTheServerNoLongerKnowsEndsAtOnce() = withCallOverANewNetwork { server, check ->
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"CALL_NOT_FOUND"}}"""))
        check()
        until("the call ends") { CallRuntime.currentSession?.phase == CallPhase.FAILED }
        assertEquals(1, server.requestCount)
    }

    private fun settle() = repeat(20) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); Thread.sleep(10) }
    private fun until(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 15_000_000_000L
        while (!condition()) {
            if (System.nanoTime() > end) fail("$what; phase=${CallRuntime.currentSession?.phase}")
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); Thread.sleep(10)
        }
    }

    private fun remoteCall(state: String) = JSONObject().put("call_id", CALL).put("gateway_id", "gateway").put("client_id", "client")
        .put("sim_id", "sim").put("mapping_revision", 1).put("direction", "outbound").put("state", state).put("state_revision", 1)
        .put("created_at", "2026-01-01T00:00:00Z").toString()

    private fun withCallOverANewNetwork(body: (MockWebServer, () -> Unit) -> Unit) {
        val keys = Security.getProvider("AndroidKeyStore")
        Security.removeProvider("AndroidKeyStore"); Security.insertProviderAt(RobolectricAndroidKeyStoreProvider(), 1)
        StartupTelecomShadow.release = CountDownLatch(0); StartupTelecomShadow.returned = CountDownLatch(1)
        val controller = Robolectric.buildService(HostCallService::class.java).create()
        val service = controller.get()
        val store = SessionStore(service)
        val server = MockWebServer().apply { start() }
        try {
            assertTrue(store.writeIfCurrent(store.read(), HostSession("node", server.url("/v1").toString(), "owner", "client", "client",
                "access", "2099-01-01T00:00:00Z", "refresh", "2099-02-01T00:00:00Z")))
            assertTrue(CallRuntime.coordinator.beginOutbound("sim", "+12025550101"))
            assertTrue(CallRuntime.coordinator.outboundAuthorized(CALL, System.currentTimeMillis() + 60_000, System.currentTimeMillis()))
            assertTrue(CallRuntime.coordinator.registrationReady(CALL))
            assertEquals(CallPhase.DIALING, CallRuntime.currentSession?.phase)
            val network = checkNotNull((service.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).activeNetwork)
            field("currentDefaultNetwork").set(service, network)
            field("networkUnavailable").set(service, false)
            val generation = field("networkMonitorGeneration").get(service) as Long
            val events = (field("networkEventGeneration").get(service) as java.util.concurrent.atomic.AtomicLong).get()
            val long = Long::class.javaPrimitiveType
            val verify = HostCallService::class.java.getDeclaredMethod("verifyCallAuthorityAfterNetworkRecovery", CallSession::class.java,
                Network::class.java, long, long, long, long, Int::class.javaPrimitiveType).apply { isAccessible = true }
            field("authorityCheck").set(service, 1L)
            body(server) {
                val call = checkNotNull(CallRuntime.currentSession)
                (field("io").get(service) as java.util.concurrent.ExecutorService).execute {
                    verify.invoke(service, call, network, generation, events, 1L, android.os.SystemClock.elapsedRealtime(), 0)
                }
            }
        } finally {
            controller.destroy()
            CallRuntime.coordinator.failed(CALL, "test cleanup"); CallRuntime.clearTerminal(CALL)
            store.clear(); server.close()
            Security.removeProvider("AndroidKeyStore"); keys?.let { Security.insertProviderAt(it, 1) }
        }
    }
    private fun field(name: String) = HostCallService::class.java.getDeclaredField(name).apply { isAccessible = true }

    private companion object { const val CALL = "outbound-call" }
}
