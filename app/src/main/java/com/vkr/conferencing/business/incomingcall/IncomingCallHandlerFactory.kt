package com.vkr.conferencing.business.incomingcall

import com.vkr.conferencing.business.callmanager.CallManager
import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.platform.callui.VkrCallUi
import com.vkr.conferencing.platform.push.ApnsLikePushHandler
import com.vkr.conferencing.platform.push.FcmTokenStore
import kotlinx.coroutines.CoroutineScope

object IncomingCallHandlerFactory {
    fun create(
        approach: IncomingCallApproach,
        signaling: SignalingClient,
        callManager: CallManager,
        callUi: VkrCallUi,
        fcmTokenStore: FcmTokenStore,
        apnsLikePushHandler: ApnsLikePushHandler,
        telemetry: TelemetryCollector,
        scope: CoroutineScope
    ): IncomingCallHandler = when (approach) {
        IncomingCallApproach.WEBSOCKET_ONLY ->
            WebSocketOnlyHandler(signaling, callManager, telemetry, scope)
        IncomingCallApproach.PUSH_CUSTOM_UI ->
            PushCustomUiHandler(signaling, apnsLikePushHandler, callManager, telemetry, scope)
        IncomingCallApproach.FCM_HIGH_PRIORITY_CONNECTION_SERVICE ->
            FcmConnectionServiceHandler(signaling, fcmTokenStore, callUi, callManager, telemetry, scope)
    }
}
