package com.callagent.host.mesh

import android.content.Context
import com.callagent.host.data.ApiClient
import com.callagent.host.data.ApiFailure
import org.json.JSONObject
import java.security.KeyPair

/**
 * Pair a node again without touching Homura or the server (node_pairing_v1).
 *
 * Through another node that still works (the relay), this phone asks Homura
 * for a client pairing code on the lost node. Homura mints it there with its
 * own gateway credentials and returns it sealed to a one-time key that never
 * leaves this phone, so the relay only sees ciphertext. The code is then used
 * by [HostNodes.repair], which keeps the node's place, key and data.
 *
 * Needs Homura online on both the relay and the lost node; otherwise the
 * manual way (a pairing code from the server) still works.
 */
object RemoteRepair {
    private const val POLL_MS = 2_000L
    private const val WAIT_MS = 100_000L

    fun repair(
        context: Context,
        key: String,
        deviceName: String,
        onProgress: (String) -> Unit = {},
        sleep: (Long) -> Unit = Thread::sleep,
        waitMs: Long = WAIT_MS,
        keys: KeyPair = NodePairingSeal.newKeyPair()
    ): HostNode {
        val app = context.applicationContext
        val node = HostNodes.nodes(app).firstOrNull { it.key == key } ?: throw NodeSetupFailure("这个节点已不在列表中")
        if (HostNodes.pairingState(app, node) == HostNodes.PairingState.PRESENT) throw NodeSetupFailure("这个节点的配对正常，无需重新配对")
        val installId = HostNodes.installId(app) ?: throw NodeSetupFailure("节点列表没有记录 Homura 的身份，请用配对码手动重新配对")
        // The lost node by identity, since Homura may reach it under another address.
        val targetNodeId = runCatching { ApiClient(node.apiBaseUrl, HostNodes.inactiveStore(app, key)).publicNodeId() }.getOrNull()
        val relays = HostNodes.nodes(app).filter { it.key != key && HostNodes.sessionFor(app, it) != null }
            .sortedByDescending { HostNodes.activeNode(app)?.key == it.key }
        if (relays.isEmpty()) throw NodeSetupFailure("没有其他可用的节点能联系 Homura，请用配对码手动重新配对")

        var reason = "其他节点都无法联系 Homura"
        for (relay in relays) {
            val api = ApiClient(relay.apiBaseUrl, HostNodes.storeFor(app, relay))
            val gateway = runCatching { api.listGateways().firstOrNull { it.installId == installId } }.getOrNull()
            if (gateway == null) {
                reason = "Homura 不在 ${relay.label} 上"
                continue
            }
            onProgress("正在通过 ${relay.label} 联系 Homura…")
            val requestId = try {
                api.createNodePairingRequest(gateway.gatewayId, node.apiBaseUrl, targetNodeId, NodePairingSeal.publicKeyText(keys))
            } catch (failure: ApiFailure) {
                when (failure.httpStatus) {
                    404 -> { reason = "${relay.label} 的服务器版本不支持远程重新配对"; continue }
                    429 -> throw NodeSetupFailure("重新配对请求过于频繁，请一小时后再试")
                    else -> { reason = "${relay.label} 拒绝了请求"; continue }
                }
            } catch (_: Exception) {
                reason = "连不上 ${relay.label}"
                continue
            }
            onProgress("已通过 ${relay.label} 发出请求，正在等待 Homura 在 ${node.label} 上生成配对码…")
            val code = await(api, requestId, keys, node, sleep, waitMs)
            onProgress("已收到配对码，正在重新配对 ${node.label}…")
            return HostNodes.repair(app, key, code, deviceName) {
                onProgress("正在等待 Homura 出现在 ${node.label}（最多约 45 秒）…")
            }
        }
        throw NodeSetupFailure("$reason。请确认 Homura 在线，或用配对码手动重新配对")
    }

    private fun await(api: ApiClient, requestId: String, keys: KeyPair, node: HostNode, sleep: (Long) -> Unit, waitMs: Long): String {
        var waited = 0L
        while (true) {
            val state = runCatching { api.nodePairingRequest(requestId) }.getOrNull()
            when (state?.optString("status")) {
                "fulfilled" -> {
                    val clear = try {
                        NodePairingSeal.open(keys, requestId, state.getString("sealed_code"))
                    } catch (_: Exception) {
                        throw NodeSetupFailure("收到的配对码无法解开，请重试")
                    }
                    return JSONObject(String(clear, Charsets.UTF_8)).optString("pairing_code").takeIf { it.isNotBlank() }
                        ?: throw NodeSetupFailure("收到的配对码无效，请重试")
                }
                "failed" -> throw NodeSetupFailure(failureText(state.optString("failure"), node))
                "expired" -> throw NodeSetupFailure("Homura 没有及时响应，请确认它在线后重试")
            }
            if (waited >= waitMs) throw NodeSetupFailure("Homura 没有响应，可能暂时离线。请稍后重试，或用配对码手动重新配对")
            sleep(POLL_MS)
            waited += POLL_MS
        }
    }

    internal fun failureText(failure: String, node: HostNode): String = when (failure) {
        "node_unknown" -> "Homura 的节点列表里没有 ${node.label}"
        "node_unreachable" -> "Homura 暂时连不上 ${node.label}"
        "node_unsupported" -> "${node.label} 的服务器版本不支持远程重新配对，请升级该节点（SoulGem 或 GriefSeed），或用配对码手动重新配对"
        "node_refused" -> "${node.label} 拒绝了 Homura 的请求（Homura 在该节点上的配对可能也失效了）"
        "rate_limited" -> "${node.label} 上生成配对码过于频繁，请一小时后再试"
        else -> "远程重新配对失败（$failure）"
    }
}
