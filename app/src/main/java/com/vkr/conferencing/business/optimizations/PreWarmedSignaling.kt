package com.vkr.conferencing.business.optimizations

import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.ui.settings.SettingsStore

/** Technique 1 of §3.5 — open the WebSocket on app foreground. −23 % TTM. */
class PreWarmedSignaling(
    private val signaling: SignalingClient,
    private val settings: SettingsStore
) {
    fun warmIfEnabled() {
        if (settings.optimizationFlags.value.preWarmedSignaling) signaling.connect()
    }
}
