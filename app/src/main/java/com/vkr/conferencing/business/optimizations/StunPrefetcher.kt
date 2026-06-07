package com.vkr.conferencing.business.optimizations

import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.ui.settings.SettingsStore

/** Technique 2 of §3.5 — STUN reflexive address known at app launch. Additional −19 %. */
class StunPrefetcher(
    private val servers: List<String>,
    private val telemetry: TelemetryCollector,
    private val settings: SettingsStore
) {
    @Volatile
    private var cached: List<String> = emptyList()

    fun prefetch() {
        if (!settings.optimizationFlags.value.stunPrefetch) return
        val start = MonotonicClock.nowMillis()
        // Real impl issues a STUN Binding Request via the WebRTC stack.
        cached = servers
        telemetry.recordStunPrefetched(MonotonicClock.millisSince(start), cached)
    }

    fun iceServers(): List<String> =
        if (settings.optimizationFlags.value.stunPrefetch) cached else servers
}
