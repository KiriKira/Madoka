package com.callagent.host.mesh

import android.content.Context
import android.os.SystemClock
import com.callagent.host.data.ApiClient
import com.callagent.host.data.ApiFailure
import com.callagent.host.data.HostSession
import com.callagent.host.data.HostSyncEngine
import com.callagent.host.data.SessionRead
import com.callagent.host.data.SessionStore
import com.callagent.host.data.databaseName
import com.callagent.host.data.sameSessionInstance
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.UUID

/** One server node of this phone's profile, in the user's priority order. */
data class HostNode(
    val key: String,
    /** The pairing this node holds; matches the active store when the node is active. */
    val sessionInstanceId: String,
    val apiBaseUrl: String,
    val label: String,
    val nodeScope: String
)

class NodeSetupFailure(message: String) : IOException(message)

/**
 * The phone's server nodes. Every node is an independent server paired
 * separately with the same old phone; they share one local profile database.
 *
 * The active node's session lives in the ordinary [SessionStore], so the rest
 * of the app is unchanged; inactive nodes keep theirs in per-node stores. A
 * switch moves sessions between the two under the store's process lock. The
 * registry itself holds no secrets.
 */
object HostNodes {
    private const val INSTALL_ID_WAIT_MS = 45_000L
    private const val INSTALL_ID_POLL_MS = 3_000L

    const val MESH_EXTENSION = "mesh"
    private const val PREFS = "host-nodes"
    private const val KEY_REGISTRY = "registry_v1"
    internal const val NODE_PREFS_PREFIX = SessionStore.NODE_PREFS_PREFIX
    private val registryLock = Any()

    internal data class Registry(
        val profileId: String?,
        val installId: String?,
        val nodes: List<HostNode>,
        val health: Map<String, NodeHealth>
    )

    fun nodes(context: Context): List<HostNode> = registry(context).nodes

    fun health(context: Context): Map<String, NodeHealth> = registry(context).health

    /** True once a second node was added; single-node phones keep the original behavior. */
    fun isMultiNode(context: Context): Boolean = nodes(context).size > 1

    fun activeNode(context: Context): HostNode? {
        val active = runCatching { SessionStore(context).read() }.getOrNull() ?: return null
        return nodes(context).firstOrNull { it.sessionInstanceId == active.sessionInstanceId }
    }

    /** The store holding [node]'s session right now. */
    fun storeFor(context: Context, node: HostNode): SessionStore {
        val active = runCatching { SessionStore(context).read() }.getOrNull()
        return if (active?.sessionInstanceId == node.sessionInstanceId) SessionStore(context)
        else SessionStore(context, NODE_PREFS_PREFIX + node.key)
    }

    fun sessionFor(context: Context, node: HostNode): HostSession? =
        runCatching { storeFor(context, node).read() }.getOrNull()
            ?.takeIf { it.sessionInstanceId == node.sessionInstanceId }

    /** Whether this phone still holds [node]'s pairing, from local state only. */
    enum class PairingState {
        PRESENT,
        /** The pairing is gone (revoked, expired or damaged): it must be paired again. */
        MISSING,
        /** The pairing is stored but Keystore cannot open it right now; nothing is lost yet. */
        UNREADABLE
    }

    fun pairingState(context: Context, node: HostNode): PairingState {
        val main = runCatching { SessionStore(context).readState() }.getOrElse { SessionRead.Unreadable(it.javaClass.simpleName) }
        if (main.session?.sessionInstanceId == node.sessionInstanceId) return PairingState.PRESENT
        val own = runCatching { SessionStore(context, NODE_PREFS_PREFIX + node.key).readState() }
            .getOrElse { SessionRead.Unreadable(it.javaClass.simpleName) }
        return when {
            own.session?.sessionInstanceId == node.sessionInstanceId -> PairingState.PRESENT
            own is SessionRead.Unreadable -> PairingState.UNREADABLE
            // The node may be the active one, whose session the main store holds.
            main is SessionRead.Unreadable -> PairingState.UNREADABLE
            else -> PairingState.MISSING
        }
    }

    fun reorder(context: Context, orderedKeys: List<String>): Boolean = synchronized(registryLock) {
        val current = registry(context)
        val byKey = current.nodes.associateBy { it.key }
        if (orderedKeys.toSet() != byKey.keys || orderedKeys.size != byKey.size) return false
        save(context, current.copy(nodes = orderedKeys.map { byKey.getValue(it) }))
    }

    /**
     * Pair another server node for the same old phone. Blocking; run off the
     * main thread. The node is accepted only when both servers support the
     * mesh extension and report the same old phone (install ID), so data of
     * two different gateways can never be merged. Follow with [catchUpSilently].
     */
    fun add(
        context: Context,
        serverUrl: String,
        pairingCode: String,
        deviceName: String,
        onWaiting: () -> Unit = {}
    ): HostNode {
        val app = context.applicationContext
        val activeStore = SessionStore(app)
        val active = activeStore.read() ?: throw NodeSetupFailure("请先完成当前服务器的配对")
        val existing = registry(app)
        val probe = ApiClient(serverUrl, activeStore)
        val normalizedUrl = normalize(serverUrl)
        val knownUrls = (existing.nodes.map { it.apiBaseUrl } + active.apiBaseUrl).map(::normalize)
        if (normalizedUrl in knownUrls) throw NodeSetupFailure("这个服务器已经在节点列表中")
        if (!supportsMesh(probe)) throw NodeSetupFailure("该服务器版本不支持多节点，请先升级服务器")
        // The same server under another address (LAN and public) would be one server twice.
        runCatching { probe.publicNodeId() }.getOrNull()?.let { newId ->
            val known = (existing.nodes.map { it.apiBaseUrl to it.label } + (active.apiBaseUrl to hostLabel(active.apiBaseUrl))).distinctBy { normalize(it.first) }
            known.firstOrNull { (url, _) -> runCatching { ApiClient(url, activeStore).publicNodeId() }.getOrNull() == newId }
                ?.let { (_, label) -> throw NodeSetupFailure("这个服务器已经以另一个地址（$label）在节点列表中") }
        }
        if (!supportsMesh(ApiClient(active.apiBaseUrl, activeStore))) {
            throw NodeSetupFailure("当前服务器版本不支持多节点，请先升级服务器")
        }
        val installId = awaitInstallId(installIds(ApiClient(active.apiBaseUrl, activeStore)), expected = null, onWaiting)
            ?: throw NodeSetupFailure("Homura 还没有向当前服务器报告身份。请确认 Homura 已打开并联网后再试")
        if (existing.installId != null && existing.installId != installId) {
            throw NodeSetupFailure("当前服务器上的 Homura 与节点列表记录的不是同一台")
        }

        val key = UUID.randomUUID().toString()
        val nodeStore = SessionStore(app, NODE_PREFS_PREFIX + key)
        nodeStore.clear()
        val paired = ApiClient(serverUrl, nodeStore).pair(pairingCode, deviceName)
        try {
            val seen = awaitInstallId(installIds(ApiClient(paired.apiBaseUrl, nodeStore)), expected = installId, onWaiting)
            if (seen == null) {
                throw NodeSetupFailure("Homura 还没有加入这个服务器。请先让 Homura 扫码或在“其他节点”里添加它，再重试")
            }
            if (seen != installId) {
                throw NodeSetupFailure("这个服务器上是另一台 SIM 网关，不能加入同一个节点列表")
            }
        } catch (failure: Exception) {
            runCatching { ApiClient(paired.apiBaseUrl, nodeStore).revoke() }
            runCatching { nodeStore.clear() }
            throw failure
        }

        val node = try {
            register(app, key, paired, installId)
        } catch (failure: Exception) {
            runCatching { ApiClient(paired.apiBaseUrl, nodeStore).revoke() }
            runCatching { nodeStore.clear() }
            throw failure
        }
        return node
    }

    /**
     * The listed node for [serverUrl] whose pairing this phone no longer holds
     * (or cannot open), so a join link or code for it re-pairs it in place.
     */
    fun nodeNeedingPairing(context: Context, serverUrl: String): HostNode? {
        val url = normalize(serverUrl)
        return nodes(context).firstOrNull { normalize(it.apiBaseUrl) == url }
            ?.takeIf { pairingState(context, it) != PairingState.PRESENT }
    }

    /**
     * Pair an existing node again with a new one-time code, keeping its place
     * in the list, its key and its data scope, so nothing has to be removed
     * and added back. Allowed only when the node's pairing is missing or
     * unreadable; the server must still show the same Homura (install ID).
     * Blocking; run off the main thread, and follow with [catchUpSilently].
     */
    fun repair(
        context: Context,
        key: String,
        pairingCode: String,
        deviceName: String,
        onWaiting: () -> Unit = {}
    ): HostNode {
        val app = context.applicationContext
        val registry = registry(app)
        val node = registry.nodes.firstOrNull { it.key == key } ?: throw NodeSetupFailure("这个节点已不在列表中")
        if (pairingState(app, node) == PairingState.PRESENT) throw NodeSetupFailure("这个节点的配对正常，无需重新配对")
        // With the main store unreadable this node may be the active one, whose old
        // session would stay behind there; wait until it can be read.
        if (SessionStore(app).readState() is SessionRead.Unreadable &&
            SessionStore(app, NODE_PREFS_PREFIX + key).readState() == SessionRead.Absent) {
            throw NodeSetupFailure("当前正在使用的配对暂时无法读取，请稍后再试")
        }
        val installId = registry.installId ?: throw NodeSetupFailure("节点列表没有记录 Homura 的身份，请移除后重新添加该节点")
        // The profile's database is named by the pairings that still work.
        val profile = registry.nodes.asSequence().filter { it.key != key }.mapNotNull { sessionFor(app, it) }
            .firstOrNull { it.profileId != null && it.profileId == registry.profileId }
            ?: throw NodeSetupFailure("请先确保至少一个其他节点可用，再重新配对这个节点")

        // Paired into a scratch store first: a failed attempt leaves the node untouched.
        val scratchName = NODE_PREFS_PREFIX + REPAIR_PREFIX + UUID.randomUUID()
        val scratch = SessionStore(app, scratchName)
        scratch.clear()
        try {
            val paired = ApiClient(node.apiBaseUrl, scratch).pair(pairingCode, deviceName)
            try {
                val seen = awaitInstallId(installIds(ApiClient(paired.apiBaseUrl, scratch)), expected = installId, onWaiting)
                if (seen == null) throw NodeSetupFailure("Homura 还没有加入这个服务器。请确认 Homura 在该节点上在线后再试")
                if (seen != installId) throw NodeSetupFailure("这个服务器上是另一台 SIM 网关，不能用于该节点")
            } catch (failure: Exception) {
                runCatching { ApiClient(paired.apiBaseUrl, scratch).revoke() }
                throw failure
            }
            val repaired = synchronized(registryLock) {
                val current = registry(app)
                val listed = current.nodes.firstOrNull { it.key == key }
                    ?: throw NodeSetupFailure("这个节点在重新配对期间被移除了")
                val updated = listed.copy(sessionInstanceId = paired.sessionInstanceId)
                SessionStore.exclusive {
                    SessionStore(app, NODE_PREFS_PREFIX + key).replace(paired.copy(
                        profileId = profile.profileId,
                        profileDatabase = profile.profileDatabase,
                        nodeScope = listed.nodeScope
                    ))
                }
                val saved = save(app, current.copy(
                    nodes = current.nodes.map { if (it.key == key) updated else it },
                    // The old result described the lost pairing; probe afresh.
                    health = current.health - key
                ))
                if (!saved) throw NodeSetupFailure("无法保存节点列表")
                updated
            }
            com.callagent.host.data.HostRunLog.add("NODE", "node ${node.label} paired again in place")
            return repaired
        } finally {
            runCatching { scratch.clear() }
            runCatching { app.deleteSharedPreferences(scratchName) }
        }
    }

    /**
     * Homura's install ID on a server, waiting a bounded time for it:
     * a gateway that just joined reports it with its next heartbeat, so the
     * main phone scanning the same code a moment later must not give up at
     * once. Returns [expected] as soon as it appears, another phone's ID when
     * only that one is there, or null when none is reported in time.
     */
    private fun installIds(client: ApiClient): () -> List<String> = { client.listGateways().mapNotNull { it.installId } }

    internal fun awaitInstallId(
        fetch: () -> List<String>,
        expected: String?,
        onWaiting: () -> Unit,
        timeoutMs: Long = INSTALL_ID_WAIT_MS,
        pauseMs: Long = INSTALL_ID_POLL_MS,
        sleep: (Long) -> Unit = Thread::sleep
    ): String? {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000
        var waited = false
        while (true) {
            val ids = fetch()
            val found = if (expected != null) ids.firstOrNull { it == expected } else ids.firstOrNull()
            if (found != null) return found
            if (System.nanoTime() >= deadline) return ids.firstOrNull()
            if (!waited) { waited = true; onWaiting() }
            sleep(pauseMs)
        }
    }

    /**
     * Record a verified node pairing (already saved in its own store under
     * [key]) and turn the active pairing into the first node of the profile.
     */
    internal fun register(context: Context, key: String, paired: HostSession, installId: String): HostNode =
        synchronized(registryLock) {
            val activeStore = SessionStore(context)
            val nodeStore = SessionStore(context, NODE_PREFS_PREFIX + key)
            val profiled = convertActiveToProfile(activeStore)
                ?: throw NodeSetupFailure("配对账户在添加期间发生变化，请重试")
            val node = HostNode(
                key = key,
                sessionInstanceId = paired.sessionInstanceId,
                apiBaseUrl = paired.apiBaseUrl,
                label = hostLabel(paired.apiBaseUrl),
                nodeScope = "node-${key.take(8)}"
            )
            nodeStore.replace(paired.copy(
                profileId = profiled.profileId,
                profileDatabase = profiled.profileDatabase,
                nodeScope = node.nodeScope
            ))
            val current = registry(context)
            val nodes = current.nodes.ifEmpty {
                listOf(HostNode(UUID.randomUUID().toString(), profiled.sessionInstanceId,
                    profiled.apiBaseUrl, hostLabel(profiled.apiBaseUrl), ""))
            }
            if (!save(context, Registry(profiled.profileId, installId, nodes + node, current.health))) {
                throw NodeSetupFailure("无法保存节点列表")
            }
            node
        }

    /** Where an inactive node keeps its session. */
    internal fun inactiveStore(context: Context, key: String) = SessionStore(context, NODE_PREFS_PREFIX + key)

    /** Remove an inactive node and revoke its pairing on that server. Blocking. */
    fun remove(context: Context, key: String) {
        val app = context.applicationContext
        val node = nodes(app).firstOrNull { it.key == key } ?: return
        if (activeNode(app)?.key == key) throw NodeSetupFailure("这是正在使用的节点，请先切换到其他节点")
        val store = SessionStore(app, NODE_PREFS_PREFIX + key)
        // The relay list names a node by this device's id there (RelayNodeSources).
        val relayId = runCatching { store.read()?.deviceId }.getOrNull()?.let { "node-$it" }
        runCatching { ApiClient(node.apiBaseUrl, store).revoke() }
        runCatching { store.clear() }
        synchronized(registryLock) {
            val current = registry(app)
            save(app, current.copy(nodes = current.nodes.filterNot { it.key == key }, health = current.health - key))
        }
        // Its TURN entry was saved apart from the node; without this it stayed listed for good.
        relayId?.let { id -> runCatching { com.callagent.rtcmedia.RelayRepository.forgetNode(app, id) } }
    }

    /**
     * Make [key] the active node. Returns its session, or null when the node
     * has no usable session. The previously active session moves to its own
     * per-node store so its refresh token is kept.
     */
    fun activate(context: Context, key: String): HostSession? {
        val app = context.applicationContext
        val registry = registry(app)
        val target = registry.nodes.firstOrNull { it.key == key } ?: return null
        val switched = SessionStore.exclusive {
            val main = SessionStore(app)
            val activeState = runCatching { main.readState() }.getOrElse { SessionRead.Unreadable(it.javaClass.simpleName) }
            // An unreadable active session is still there: moving another over it would lose it.
            if (activeState is SessionRead.Unreadable) return@exclusive null
            val active = activeState.session
            if (active?.sessionInstanceId == target.sessionInstanceId) return@exclusive active
            val targetStore = SessionStore(app, NODE_PREFS_PREFIX + target.key)
            val targetSession = runCatching { targetStore.read() }.getOrNull()
                ?.takeIf { it.sessionInstanceId == target.sessionInstanceId && it.profileId == registry.profileId }
                ?: return@exclusive null
            if (active != null) {
                val activeNode = registry.nodes.firstOrNull { it.sessionInstanceId == active.sessionInstanceId }
                    ?: return@exclusive null
                SessionStore(app, NODE_PREFS_PREFIX + activeNode.key).replace(active)
            }
            main.replace(targetSession)
            runCatching { targetStore.clear() }
            targetSession
        }
        return switched
    }

    /**
     * After the active node's pairing was lost (revoked or expired), continue
     * on the next node that still has a session instead of asking to re-pair.
     */
    fun recoverActive(context: Context): HostSession? {
        val app = context.applicationContext
        // Only an empty main store is recovered; an unreadable one may still open on the next read.
        if (runCatching { SessionStore(app).readState() }.getOrNull() != SessionRead.Absent) return null
        val candidates = nodes(app).filter { node ->
            runCatching { SessionStore(app, NODE_PREFS_PREFIX + node.key).read() }.getOrNull()
                ?.sessionInstanceId == node.sessionInstanceId
        }
        return candidates.firstNotNullOfOrNull { activate(app, it.key) }
    }

    /** Forget every node after the user unpaired this phone. Blocking. */
    fun forgetAll(context: Context) {
        val app = context.applicationContext
        val nodes = registry(app).nodes
        nodes.forEach { node ->
            val store = SessionStore(app, NODE_PREFS_PREFIX + node.key)
            runCatching { ApiClient(node.apiBaseUrl, store).revoke() }
            runCatching { store.clear() }
        }
        synchronized(registryLock) {
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    internal fun recordHealth(context: Context, updates: Map<String, NodeHealth>) = synchronized(registryLock) {
        val current = registry(context)
        save(context, current.copy(health = current.health.filterKeys { key -> current.nodes.any { it.key == key } } + updates))
    }

    internal fun installId(context: Context): String? = registry(context).installId

    internal fun registry(context: Context): Registry {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_REGISTRY, null) ?: return Registry(null, null, emptyList(), emptyMap())
        val parsed = runCatching { decode(JSONObject(raw)) }.getOrNull() ?: return Registry(null, null, emptyList(), emptyMap())
        val active = runCatching { SessionStore(context.applicationContext).read() }.getOrNull()
        // A standalone pairing made after the profile was abandoned owns the
        // phone now; the old node list no longer describes it.
        if (active != null && active.profileId != parsed.profileId) return Registry(null, null, emptyList(), emptyMap())
        return parsed
    }

    /** Servers older than the mesh extension have no /capabilities endpoint. */
    private fun supportsMesh(api: ApiClient): Boolean = try {
        MESH_EXTENSION in api.capabilities()
    } catch (failure: ApiFailure) {
        if (failure.httpStatus == 404) false else throw failure
    }

    private fun convertActiveToProfile(activeStore: SessionStore): HostSession? {
        repeat(3) {
            val current = activeStore.read() ?: return null
            if (current.profileId != null) return current
            val converted = current.copy(
                profileId = current.sessionInstanceId,
                profileDatabase = current.databaseName(),
                nodeScope = ""
            )
            if (activeStore.writeIfCurrent(current, converted)) return converted
        }
        return null
    }

    /**
     * Fold a newly added node's history into the profile database without
     * alerts, so a later switch to it only alerts about SMS that no other
     * node delivered. Blocking and best-effort; run right after [add].
     */
    fun catchUpSilently(context: Context, node: HostNode) {
        val store = SessionStore(context, NODE_PREFS_PREFIX + node.key)
        val session = runCatching { store.read() }.getOrNull() ?: return
        runCatching {
            HostSyncEngine(
                context = context,
                boundSession = session,
                sessionIsCurrent = { expected -> store.read()?.sameSessionInstance(expected) == true },
                sessionStore = store
            ).use { engine ->
                val deadline = SystemClock.elapsedRealtime() + CATCH_UP_BUDGET_MS
                repeat(CATCH_UP_ROUNDS) { if (engine.catchUpSilently(deadline)) return@use }
            }
        }
    }

    private fun save(context: Context, registry: Registry): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_REGISTRY, encode(registry).toString()).commit()

    private fun encode(registry: Registry): JSONObject = JSONObject()
        .put("profile_id", registry.profileId ?: JSONObject.NULL)
        .put("install_id", registry.installId ?: JSONObject.NULL)
        .put("nodes", JSONArray().also { array ->
            registry.nodes.forEach { node ->
                array.put(JSONObject()
                    .put("key", node.key)
                    .put("session_instance_id", node.sessionInstanceId)
                    .put("api_base_url", node.apiBaseUrl)
                    .put("label", node.label)
                    .put("node_scope", node.nodeScope))
            }
        })
        .put("health", JSONObject().also { json ->
            registry.health.forEach { (key, health) ->
                json.put(key, JSONObject()
                    .put("failures", health.consecutiveFailures)
                    .put("successes", health.consecutiveSuccesses)
                    .put("rtt_ms", health.rttMillis ?: JSONObject.NULL)
                    .put("gateway_online", health.gatewayOnline)
                    .put("checked_at", health.checkedAt)
                    .put("issue", health.issue ?: JSONObject.NULL)
                    .put("gateway_id", health.gatewayId ?: JSONObject.NULL)
                    .put("call_ready", health.callReady))
            }
        })

    private fun decode(json: JSONObject): Registry {
        val nodes = json.optJSONArray("nodes") ?: JSONArray()
        val health = json.optJSONObject("health") ?: JSONObject()
        return Registry(
            profileId = json.optNullable("profile_id"),
            installId = json.optNullable("install_id"),
            nodes = (0 until nodes.length()).map { index ->
                val node = nodes.getJSONObject(index)
                HostNode(node.getString("key"), node.getString("session_instance_id"),
                    node.getString("api_base_url"), node.optString("label"), node.optString("node_scope"))
            },
            health = health.keys().asSequence().associateWith { key ->
                val item = health.getJSONObject(key)
                NodeHealth(
                    consecutiveFailures = item.optInt("failures"),
                    consecutiveSuccesses = item.optInt("successes"),
                    rttMillis = if (item.isNull("rtt_ms")) null else item.optLong("rtt_ms"),
                    gatewayOnline = item.optBoolean("gateway_online"),
                    checkedAt = item.optLong("checked_at"),
                    issue = item.optNullable("issue"),
                    gatewayId = item.optNullable("gateway_id"),
                    callReady = item.optBoolean("call_ready")
                )
            }
        )
    }

    private fun JSONObject.optNullable(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }

    private fun normalize(url: String): String = runCatching {
        val uri = URI(url.trim())
        val path = uri.rawPath.orEmpty().trimEnd('/').removeSuffix("/v1")
        "${uri.scheme.lowercase()}://${uri.rawAuthority.lowercase()}$path"
    }.getOrDefault(url.trim().lowercase())

    internal fun hostLabel(url: String): String = runCatching { URI(url).host }.getOrNull() ?: url

    /** Scratch stores of an in-place re-pair; never a node key (those are UUIDs). */
    private const val REPAIR_PREFIX = "repair-"
    private const val CATCH_UP_BUDGET_MS = 55_000L
    private const val CATCH_UP_ROUNDS = 6
}
