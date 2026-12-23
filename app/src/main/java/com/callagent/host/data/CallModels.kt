package com.callagent.host.data

data class RemoteCall(
    val callId: String,
    val gatewayId: String,
    val clientId: String?,
    val simId: String,
    val mappingRevision: Long,
    val direction: String,
    val state: String,
    val stateRevision: Long,
    val from: String?,
    val to: String?,
    val createdAt: String,
    val expiresAt: String?,
    val answeredAt: String? = null,
    val endedAt: String? = null,
    val reason: String? = null,
    /** When the call's ringing or dial window ends, on this phone's clock (see CallClock). */
    val localExpiresAtMillis: Long? = null
) {
    val terminal: Boolean get() = state == "ended"
    override fun toString(): String = "RemoteCall(callId=$callId, state=$state)"
}

/** Over without anyone taking it: not answered here or elsewhere, and not declined. */
val RemoteCall.unanswered: Boolean
    get() = state == "ended" && answeredAt == null && reason != "answered_elsewhere" && reason != "declined"

fun RemoteCall.localTerminalNotice(): String? = when {
    state != "ended" -> null
    reason == "answered_elsewhere" -> "另一台主机已接听此来电。"
    reason == "declined" -> "已拒接，所有主机已停止响铃。"
    else -> null
}
