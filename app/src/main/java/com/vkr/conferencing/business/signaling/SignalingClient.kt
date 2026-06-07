package com.vkr.conferencing.business.signaling

import com.vkr.conferencing.app.Config
import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString

/**
 * OkHttp-backed WebSocket signalling client. Counterpart of the iOS
 * `SignalingClient` — same lifecycle, same auto-reconnect, same heartbeat.
 */
class SignalingClient(
    private val url: String,
    private val telemetry: TelemetryCollector,
    private val scope: CoroutineScope,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val http: OkHttpClient = OkHttpClient.Builder().build()
) {
    enum class State { DISCONNECTED, CONNECTING, CONNECTED, FAILED }

    private val _state = MutableStateFlow(State.DISCONNECTED)
    val state: StateFlow<State> = _state

    private val _messages = MutableSharedFlow<SignalingMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<SignalingMessage> = _messages

    private var socket: WebSocket? = null
    private val backoff = ReconnectStrategy()
    private var heartbeatJob: Job? = null
    private var explicitDisconnect = false

    fun connect() {
        if (_state.value == State.CONNECTING || _state.value == State.CONNECTED) return
        _state.value = State.CONNECTING
        telemetry.recordSignalingState("connecting")
        explicitDisconnect = false

        val startMs = MonotonicClock.nowMillis()
        val request = Request.Builder().url(url).build()
        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _state.value = State.CONNECTED
                backoff.reset()
                telemetry.recordSignalingState("connected:${MonotonicClock.millisSince(startMs).toInt()}ms")
                startHeartbeat()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val msg = runCatching { json.decodeFromString<SignalingMessage>(text) }.getOrNull()
                msg?.let { _messages.tryEmit(it) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleFailure("closed code=$code reason=$reason")
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleFailure("failure ${t.message}")
            }
        })
    }

    fun disconnect() {
        explicitDisconnect = true
        heartbeatJob?.cancel()
        socket?.close(1000, "client")
        socket = null
        _state.value = State.DISCONNECTED
        telemetry.recordSignalingState("disconnected:client")
    }

    fun send(message: SignalingMessage) {
        val text = json.encodeToString(SignalingMessage.serializer(), message)
        socket?.send(text)
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (true) {
                delay(Config.SIGNALING_HEARTBEAT_INTERVAL_SECONDS * 1000)
                send(SignalingMessage.Heartbeat)
            }
        }
    }

    private fun handleFailure(reason: String) {
        heartbeatJob?.cancel()
        socket = null
        _state.value = State.FAILED
        telemetry.recordSignalingState("failed:$reason")
        if (explicitDisconnect) return
        scope.launch {
            delay((backoff.nextDelaySeconds() * 1000).toLong())
            connect()
        }
    }
}
