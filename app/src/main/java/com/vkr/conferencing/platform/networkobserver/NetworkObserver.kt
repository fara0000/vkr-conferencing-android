package com.vkr.conferencing.platform.networkobserver

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Wi-Fi ↔ Mobile handover detector — fires `ICE Restart` upstream in
 * `CallManager`. Equivalent of iOS `NetworkObserver`.
 */
class NetworkObserver(
    context: Context,
    private val telemetry: TelemetryCollector,
    private val scope: CoroutineScope
) {
    sealed interface Event {
        data class BecameAvailable(val interfaceLabel: String) : Event
        data class Lost(val reason: String) : Event
        data class InterfaceChanged(val from: String, val to: String) : Event
    }

    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 8)
    val events: SharedFlow<Event> = _events

    private var lastInterface: String? = null

    init {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val label = labelFor(cm.getNetworkCapabilities(network))
                telemetry.recordSignalingState("network.available:$label")
                lastInterface?.let { previous ->
                    if (previous != label) {
                        _events.tryEmit(Event.InterfaceChanged(previous, label))
                    }
                }
                lastInterface = label
                _events.tryEmit(Event.BecameAvailable(label))
            }

            override fun onLost(network: Network) {
                telemetry.recordSignalingState("network.lost")
                _events.tryEmit(Event.Lost(reason = "network.lost"))
            }
        })
    }

    private fun labelFor(caps: NetworkCapabilities?): String = when {
        caps == null -> "unknown"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
        else -> "other"
    }
}
