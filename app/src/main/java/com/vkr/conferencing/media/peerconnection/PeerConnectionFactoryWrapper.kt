package com.vkr.conferencing.media.peerconnection

import android.content.Context
import com.vkr.conferencing.business.optimizations.PreEstablishedDtls

/**
 * Layer 4 entry. In production this wraps `org.webrtc.PeerConnectionFactory`;
 * the test-bench placeholder lets the rest of the app compile without the
 * native blob. Replace the body with real WebRTC calls for a device build.
 */
class PeerConnectionFactoryWrapper(private val context: Context) {

    fun makePeerConnection(
        iceServers: List<String>,
        preEstablishedDtlsContext: PreEstablishedDtls.Context?
    ): PeerConnectionWrapper = PeerConnectionWrapper(iceServers, preEstablishedDtlsContext)

    fun placeholderOffer(): String =
        "v=0\r\no=- 0 0 IN IP4 0.0.0.0\r\ns=VKRConferencing\r\nt=0 0\r\n"
}
