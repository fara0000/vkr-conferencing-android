package com.vkr.conferencing.platform.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.vkr.conferencing.app.VKRConferencingApp

/**
 * FCM entry point — Layer 2.
 *
 * Two responsibilities:
 *   1. Hand new tokens to `FcmTokenStore` so the server can route pushes.
 *   2. When a message arrives:
 *        • `priority: "high"` AND payload looks like an incoming call
 *          → deliver to `FcmTokenStore.deliverHighPriority(...)` so the
 *          Approach C strategy can drive Telecom.
 *        • otherwise → deliver to `ApnsLikePushHandler` so the Approach B
 *          strategy can render its custom banner.
 *
 * FCM HP messages are delivered even in Doze (§F5), which is what makes
 * Approach C reach 97 % DR in Killed.
 */
class FcmReceiverService : FirebaseMessagingService() {

    private val container: VKRConferencingApp get() = applicationContext as VKRConferencingApp

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        container.fcmTokenStore.didRegister(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val kind = data["kind"] ?: return
        if (kind != "incomingCall") return

        if (message.priority == RemoteMessage.PRIORITY_HIGH) {
            container.fcmTokenStore.deliverHighPriority(
                FcmIncomingCallPayload(
                    callId = data["callId"] ?: return,
                    conferenceId = data["conferenceId"] ?: return,
                    caller = data["caller"] ?: "Unknown",
                    sentAtMillis = data["sentAt"]?.toLongOrNull() ?: System.currentTimeMillis()
                )
            )
        } else {
            container.apnsLikePushHandler.deliver(
                ApnsLikePayload(
                    id = data["callId"] ?: return,
                    conferenceId = data["conferenceId"] ?: return,
                    callerDisplayName = data["caller"] ?: "Unknown",
                    createdAt = data["sentAt"]?.toDoubleOrNull() ?: 0.0
                )
            )
        }
    }
}

data class FcmIncomingCallPayload(
    val callId: String,
    val conferenceId: String,
    val caller: String,
    val sentAtMillis: Long
)

data class ApnsLikePayload(
    val id: String,
    val conferenceId: String,
    val callerDisplayName: String,
    val createdAt: Double
)
