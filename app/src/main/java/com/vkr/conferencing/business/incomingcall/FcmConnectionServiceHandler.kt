package com.vkr.conferencing.business.incomingcall

import com.vkr.conferencing.business.callmanager.CallManager
import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.business.statestore.IncomingCall
import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.platform.callui.VkrCallUi
import com.vkr.conferencing.platform.push.FcmTokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Approach C — FCM High-Priority + ConnectionService.
 *
 * The whole point: FCM HP wakes the app (or the receiver service while the
 * app is fully killed), and `VkrCallUi.reportIncoming()` synchronously hands
 * the call to the platform Telecom stack so the system draws the native
 * incoming-call UI — even on the lock screen, even in Doze.
 *
 * This is the Android twin of iOS Approach C. 97 % DR in Killed.
 */
class FcmConnectionServiceHandler(
    private val signaling: SignalingClient,
    private val fcmTokenStore: FcmTokenStore,
    private val callUi: VkrCallUi,
    private val callManager: CallManager,
    private val telemetry: TelemetryCollector,
    private val scope: CoroutineScope
) : IncomingCallHandler {

    override val approach = IncomingCallApproach.FCM_HIGH_PRIORITY_CONNECTION_SERVICE
    /** Approach C uses the system Telecom UI — no in-app banner overlay. */
    override val rendersInAppUi = false

    private var pushObserver: UUID? = null
    private var answerObserver: UUID? = null
    private var endObserver: UUID? = null

    override fun activate() {
        // Wire CallUi (Telecom) callbacks into CallManager.
        answerObserver = callUi.onAnswer { callId ->
            telemetry.recordCallAccepted(callId)
            scope.launch { callManager.acceptIncomingByCallId(callId) }
        }
        endObserver = callUi.onEnd { callId ->
            telemetry.recordCallEnded(callId, reason = "telecom")
            scope.launch { callManager.declineIncomingByCallId(callId) }
        }

        // Hot path: FCM HP push → callUi.reportIncoming() → CallManager.
        pushObserver = fcmTokenStore.onHighPriorityPush { payload ->
            val receivedAt = MonotonicClock.nowMillis()
            telemetry.recordVoipPushReceived(receivedAt)
            val call = IncomingCall(
                callId = runCatching { UUID.fromString(payload.callId) }.getOrDefault(UUID.randomUUID()),
                conferenceId = payload.conferenceId,
                callerDisplayName = payload.caller,
                receivedAt = receivedAt,
                arrivalChannel = IncomingCall.ArrivalChannel.VOIP_PUSH
            )
            telemetry.recordIncomingCallReceived(call.callId, call.arrivalChannel)

            // SYNCHRONOUS — hand to Telecom before doing anything else.
            callUi.reportIncoming(call) {
                val tti = MonotonicClock.millisSince(receivedAt)
                telemetry.recordIncomingCallUiShown(call.callId, tti)
                scope.launch { callManager.handleIncoming(call, source = "voipPush") }
            }
        }

        // Keep the WebSocket warm for outgoing + active-call signalling.
        signaling.connect()
    }

    override fun deactivate() {
        pushObserver?.let { fcmTokenStore.removePushObserver(it) }
        answerObserver?.let { callUi.removeAnswerObserver(it) }
        endObserver?.let { callUi.removeEndObserver(it) }
        pushObserver = null
        answerObserver = null
        endObserver = null
        signaling.disconnect()
    }
}
