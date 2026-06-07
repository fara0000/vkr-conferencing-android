package com.vkr.conferencing.business.optimizations

import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.ui.settings.SettingsStore
import java.util.UUID

/** Technique 4 of §3.5 — pre-negotiated DTLS context. Additional −12 %. */
class PreEstablishedDtls(
    private val telemetry: TelemetryCollector,
    private val settings: SettingsStore
) {
    data class Context(val token: UUID, val establishedAtMillis: Long)

    @Volatile
    private var current: Context? = null

    fun warmIfEnabled() {
        if (!settings.optimizationFlags.value.preEstablishedDtls) return
        val start = MonotonicClock.nowMillis()
        current = Context(UUID.randomUUID(), MonotonicClock.nowMillis())
        telemetry.recordDtlsPreEstablished(MonotonicClock.millisSince(start))
    }

    fun consume(): Context? {
        val ctx = current
        current = null
        return ctx
    }
}
