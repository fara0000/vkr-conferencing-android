package com.vkr.conferencing.platform.push

import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Normal-priority FCM pipeline. Approach B uses this — same interface as the
 * iOS `ApnsPushHandler` so the Strategy contract reads the same on both
 * platforms.
 */
class ApnsLikePushHandler(private val telemetry: TelemetryCollector) {

    private val observers: MutableMap<UUID, (ApnsLikePayload) -> Unit> = ConcurrentHashMap()

    fun observe(handler: (ApnsLikePayload) -> Unit): UUID {
        val id = UUID.randomUUID()
        observers[id] = handler
        return id
    }

    fun remove(id: UUID) { observers.remove(id) }

    fun deliver(payload: ApnsLikePayload) {
        telemetry.recordFcmPushReceived(MonotonicClock.nowMillis(), payload.id)
        observers.values.forEach { it(payload) }
    }
}
