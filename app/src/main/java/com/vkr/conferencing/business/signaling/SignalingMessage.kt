package com.vkr.conferencing.business.signaling

import kotlinx.serialization.Polymorphic
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class IceCandidatePayload(
    val sdpMid: String?,
    val sdpMLineIndex: Int,
    val candidate: String
)

/** Same on-wire format as the iOS counterpart. */
@Serializable
sealed interface SignalingMessage {

    @Serializable
    @SerialName("hello")
    data class Hello(val clientId: String, val voipToken: String?) : SignalingMessage

    @Serializable
    @SerialName("offer")
    data class Offer(
        @Serializable(with = UuidSerializer::class) val callId: UUID,
        val conferenceId: String,
        val sdp: String
    ) : SignalingMessage

    @Serializable
    @SerialName("answer")
    data class Answer(
        @Serializable(with = UuidSerializer::class) val callId: UUID,
        val sdp: String
    ) : SignalingMessage

    @Serializable
    @SerialName("iceCandidate")
    data class IceCandidate(
        @Serializable(with = UuidSerializer::class) val callId: UUID,
        val candidate: IceCandidatePayload
    ) : SignalingMessage

    @Serializable
    @SerialName("incomingCall")
    data class IncomingCall(
        @Serializable(with = UuidSerializer::class) val callId: UUID,
        val conferenceId: String,
        val caller: String,
        val sentAt: Double
    ) : SignalingMessage

    @Serializable
    @SerialName("bye")
    data class Bye(
        @Serializable(with = UuidSerializer::class) val callId: UUID,
        val reason: String
    ) : SignalingMessage

    @Serializable
    @SerialName("heartbeat")
    data object Heartbeat : SignalingMessage
}
