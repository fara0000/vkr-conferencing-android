package com.vkr.conferencing.business.incomingcall

import com.vkr.conferencing.business.callmanager.CallManager
import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.business.signaling.SignalingMessage
import com.vkr.conferencing.business.statestore.IncomingCall
import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.platform.push.ApnsLikePushHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Approach B — normal FCM wakes the app, the app draws its own banner.
 * DR plateau ≈ 66 % in Killed (Table 4.5).
 *
 * On Android the term "regular push" maps to a FCM message *without*
 * `priority: "high"` — the OS may batch it under Doze. We deliver it through
 * the same `ApnsLikePushHandler` interface the iOS counterpart uses, so the
 * Strategy contract is identical.
 */
class PushCustomUiHandler(
    private val signaling: SignalingClient,
    private val apnsLike: ApnsLikePushHandler,
    private val callManager: CallManager,
    private val telemetry: TelemetryCollector,
    private val scope: CoroutineScope
) : IncomingCallHandler {

    override val approach = IncomingCallApproach.PUSH_CUSTOM_UI
    override val rendersInAppUi = true

    private var observer: UUID? = null
    private var job: Job? = null

    override fun activate() {
        signaling.connect()
        observer = apnsLike.observe { payload ->
            val call = IncomingCall(
                callId = runCatching { UUID.fromString(payload.id) }.getOrDefault(UUID.randomUUID()),
                conferenceId = payload.conferenceId,
                callerDisplayName = payload.callerDisplayName,
                receivedAt = MonotonicClock.nowMillis(),
                arrivalChannel = IncomingCall.ArrivalChannel.FCM_PUSH
            )
            telemetry.recordIncomingCallReceived(call.callId, call.arrivalChannel)
            scope.launch { callManager.handleIncoming(call, source = "apnsPush") }
        }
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
        observer?.let { apnsLike.remove(it) }
        observer = null
        job?.cancel()
        signaling.disconnect()
    }
}
