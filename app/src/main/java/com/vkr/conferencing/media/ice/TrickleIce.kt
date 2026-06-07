package com.vkr.conferencing.media.ice

import com.vkr.conferencing.business.signaling.IceCandidatePayload
import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.business.signaling.SignalingMessage
import java.util.UUID

/**
 * Technique 3 of §3.5. Same as iOS — the Android WebRTC SDK supports it
 * transparently, so this is a configuration switch rather than logic.
 */
data class TrickleIce(val enabled: Boolean) {
    fun send(candidate: IceCandidatePayload, via signaling: SignalingClient, callId: UUID) {
        signaling.send(SignalingMessage.IceCandidate(callId, candidate))
    }
}
