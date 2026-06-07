package com.vkr.conferencing.business.callmanager

import com.vkr.conferencing.business.optimizations.PreEstablishedDtls
import com.vkr.conferencing.business.optimizations.StunPrefetcher
import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.business.signaling.SignalingMessage
import com.vkr.conferencing.business.statestore.CallSession
import com.vkr.conferencing.business.statestore.CallState
import com.vkr.conferencing.business.statestore.CallStateStore
import com.vkr.conferencing.business.statestore.IncomingCall
import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.media.peerconnection.PeerConnectionFactoryWrapper
import com.vkr.conferencing.media.peerconnection.PeerConnectionWrapper
import com.vkr.conferencing.platform.audiosession.AudioSessionManager
import com.vkr.conferencing.platform.callui.VkrCallUi
import com.vkr.conferencing.platform.networkobserver.NetworkObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Central session controller (§3.3, §I3). Mirrors iOS `CallManager` closely.
 *
 * It is the only object aware of the *whole* call flow:
 *   • IncomingCallHandlers tell it "a call arrived"
 *   • UI tells it "accept / decline"
 *   • NetworkObserver tells it "the path changed" → fires ICE Restart
 */
class CallManager(
    private val signaling: SignalingClient,
    private val callUi: VkrCallUi,
    private val audioSession: AudioSessionManager,
    private val networkObserver: NetworkObserver,
    private val peerConnectionFactory: PeerConnectionFactoryWrapper,
    private val stunPrefetcher: StunPrefetcher,
    private val preEstablishedDtls: PreEstablishedDtls,
    private val telemetry: TelemetryCollector,
    private val stateStore: CallStateStore,
    private val scope: CoroutineScope
) {
    private var activeCall: IncomingCall? = null
    private var activePeer: PeerConnectionWrapper? = null
    private var acceptedAtMillis: Long? = null
    private var iceRestartInProgress = false

    init {
        signaling.messages
            .onEach { handle(it) }
            .launchIn(scope)

        networkObserver.events
            .onEach { handleNetworkChange(it) }
            .launchIn(scope)
    }

    // ----- Inbound -----

    suspend fun handleIncoming(call: IncomingCall, source: String) {
        activeCall = call
        stateStore.transition(CallState.Incoming(call))

        // For Approach C the Telecom layer already showed the UI before we
        // were called. For A and B we are the ones that record the UI shown
        // timestamp here.
        if (source != "voipPush") {
            telemetry.recordIncomingCallUiShown(call.callId, MonotonicClock.millisSince(call.receivedAt))
        }
    }

    fun acceptIncoming(call: IncomingCall) = scope.launch { acceptIncomingByCallId(call.callId) }

    suspend fun acceptIncomingByCallId(callId: UUID) {
        val call = activeCall ?: return
        if (call.callId != callId) return
        acceptedAtMillis = MonotonicClock.nowMillis()
        telemetry.recordCallAccepted(callId)

        val session = CallSession(callId, call.conferenceId, MonotonicClock.nowMillis())
        stateStore.transition(CallState.Connecting(session))

        audioSession.activateForCall()
        val peer = peerConnectionFactory.makePeerConnection(
            iceServers = stunPrefetcher.iceServers(),
            preEstablishedDtlsContext = preEstablishedDtls.consume()
        )
        peer.onConnected = {
            scope.launch {
                val ttm = MonotonicClock.millisSince(acceptedAtMillis ?: return@launch)
                telemetry.recordCallConnected(callId, ttm)
                stateStore.transition(CallState.Active(session))
            }
        }
        peer.onTrickleCandidate = { candidate ->
            signaling.send(SignalingMessage.IceCandidate(callId, candidate))
        }
        activePeer = peer
        signaling.send(SignalingMessage.Answer(callId, peer.localAnswerSdp()))
    }

    fun declineIncoming(call: IncomingCall) = scope.launch { declineIncomingByCallId(call.callId) }

    suspend fun declineIncomingByCallId(callId: UUID) {
        signaling.send(SignalingMessage.Bye(callId, reason = "declined"))
        callUi.end(callId)
        terminate(callId, reason = "declined")
    }

    fun hangUp() {
        val call = activeCall ?: return
        scope.launch { terminate(call.callId, reason = "user_hangup") }
    }

    // ----- Outbound -----

    suspend fun startOutgoing(conferenceId: String) {
        val callId = UUID.randomUUID()
        val session = CallSession(callId, conferenceId, MonotonicClock.nowMillis())
        stateStore.transition(CallState.Connecting(session))
        signaling.send(
            SignalingMessage.Offer(callId, conferenceId, peerConnectionFactory.placeholderOffer())
        )
    }

    // ----- Network handover -----

    private fun handleNetworkChange(event: NetworkObserver.Event) {
        val peer = activePeer ?: return
        if (iceRestartInProgress) return
        if (event is NetworkObserver.Event.InterfaceChanged) {
            iceRestartInProgress = true
            telemetry.recordNetworkChange(event.from, event.to)
            peer.restartIce {
                iceRestartInProgress = false
            }
        }
    }

    private fun handle(msg: SignalingMessage) {
        when (msg) {
            is SignalingMessage.Answer -> activePeer?.applyRemoteAnswer(msg.sdp, msg.callId)
            is SignalingMessage.IceCandidate -> activePeer?.addRemoteCandidate(msg.candidate, msg.callId)
            is SignalingMessage.Bye -> scope.launch { terminate(msg.callId, msg.reason) }
            else -> Unit
        }
    }

    private suspend fun terminate(callId: UUID, reason: String) {
        telemetry.recordCallEnded(callId, reason)
        activePeer?.close()
        activePeer = null
        activeCall = null
        acceptedAtMillis = null
        audioSession.deactivate()
        stateStore.transition(CallState.Idle)
    }
}
