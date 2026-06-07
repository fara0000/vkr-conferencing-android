package com.vkr.conferencing.business.incomingcall

import com.vkr.conferencing.business.callmanager.CallManager
import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.business.signaling.SignalingMessage
import com.vkr.conferencing.business.statestore.IncomingCall
import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Approach A — control condition. 0 % DR in Killed. */
class WebSocketOnlyHandler(
    private val signaling: SignalingClient,
    private val callManager: CallManager,
    private val telemetry: TelemetryCollector,
    private val scope: CoroutineScope
) : IncomingCallHandler {

    override val approach = IncomingCallApproach.WEBSOCKET_ONLY
    override val rendersInAppUi = true

    private var job: Job? = null

    override fun activate() {
        signaling.connect()
        job = signaling.messages
            .onEach { msg ->
                if (msg is SignalingMessage.IncomingCall) {
                    val call = IncomingCall(
                        callId = msg.callId,
                        conferenceId = msg.conferenceId,
                        callerDisplayName = msg.caller,
                        receivedAt = MonotonicClock.nowMillis(),
                        arrivalChannel = IncomingCall.ArrivalChannel.SIGNALING_WEBSOCKET
                    )
                    telemetry.recordIncomingCallReceived(call.callId, call.arrivalChannel)
                    scope.launch { callManager.handleIncoming(call, source = "webSocket") }
                }
            }
            .launchIn(scope)
    }

    override fun deactivate() {
        job?.cancel()
        signaling.disconnect()
    }
}
