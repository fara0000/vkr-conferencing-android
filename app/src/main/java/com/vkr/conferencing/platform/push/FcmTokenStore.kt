package com.vkr.conferencing.platform.push

import com.vkr.conferencing.business.telemetry.TelemetryCollector
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Holds the active FCM token and fan-out for high-priority "incoming call"
 * payloads. The Approach C strategy subscribes here.
 */
class FcmTokenStore(private val telemetry: TelemetryCollector) {

    @Volatile
    var token: String? = null
        private set

    private val observers: MutableMap<UUID, (FcmIncomingCallPayload) -> Unit> = ConcurrentHashMap()

    fun didRegister(token: String) {
        this.token = token
        telemetry.recordFcmTokenUpdated(token)
    }

    fun deliverHighPriority(payload: FcmIncomingCallPayload) {
        observers.values.forEach { it(payload) }
    }

    fun onHighPriorityPush(observer: (FcmIncomingCallPayload) -> Unit): UUID {
        val id = UUID.randomUUID()
        observers[id] = observer
        return id
    }

    fun removePushObserver(id: UUID) {
        observers.remove(id)
    }
}
