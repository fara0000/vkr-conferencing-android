package com.vkr.conferencing.business.statestore

import java.util.UUID

data class IncomingCall(
    val callId: UUID,
    val conferenceId: String,
    val callerDisplayName: String,
    /** Monotonic timestamp (ms) captured when the call entered the process. */
    val receivedAt: Long,
    val arrivalChannel: ArrivalChannel
) {
    enum class ArrivalChannel { VOIP_PUSH, FCM_PUSH, SIGNALING_WEBSOCKET }
}

data class CallSession(
    val id: UUID,
    val conferenceId: String,
    val startedAt: Long
)

sealed interface CallState {
    data object Idle : CallState
    data class Incoming(val call: IncomingCall) : CallState
    data class Connecting(val session: CallSession) : CallState
    data class Active(val session: CallSession) : CallState
    data class Failed(val reason: String) : CallState
}

fun CallState.canStartOutgoing(): Boolean = this is CallState.Idle

fun CallState.userFacingDescription(): String = when (this) {
    is CallState.Idle -> "Idle"
    is CallState.Incoming -> "Incoming · ${call.callerDisplayName}"
    is CallState.Connecting -> "Connecting…"
    is CallState.Active -> "On call"
    is CallState.Failed -> "Failed: $reason"
}
