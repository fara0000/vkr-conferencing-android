package com.vkr.conferencing.media.peerconnection

import com.vkr.conferencing.business.optimizations.PreEstablishedDtls
import com.vkr.conferencing.business.signaling.IceCandidatePayload
import java.util.UUID

/**
 * Layer 4 surface used by `CallManager`. The Strategy / approaches never
 * touch this class directly — that's the iOS contract too.
 */
class PeerConnectionWrapper(
    private val iceServers: List<String>,
    private val dtlsContext: PreEstablishedDtls.Context?
) {
    var onConnected: (() -> Unit)? = null
    var onTrickleCandidate: ((IceCandidatePayload) -> Unit)? = null

    fun localAnswerSdp(): String =
        "v=0\r\no=- ${UUID.randomUUID()} 0 IN IP4 0.0.0.0\r\ns=-\r\nt=0 0\r\n"

    fun applyRemoteAnswer(sdp: String, callId: UUID) {
        // peerConnection?.setRemoteDescription(...) → completes async
        onConnected?.invoke()
    }

    fun addRemoteCandidate(payload: IceCandidatePayload, callId: UUID) {
        // peerConnection?.addIceCandidate(...)
    }

    fun restartIce(completion: () -> Unit) {
        // peerConnection?.restartIce()
        completion()
    }

    fun close() {
        // peerConnection?.close()
    }
}
