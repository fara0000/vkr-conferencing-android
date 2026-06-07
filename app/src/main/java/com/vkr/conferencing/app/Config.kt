package com.vkr.conferencing.app

/** Compile-time configuration for the test bench. See iOS `Config.swift` for parity. */
object Config {
    /** WebSocket signalling URL — defaults to the bundled Node.js server. */
    const val SIGNALING_URL: String = "ws://10.0.2.2:8080/ws"

    /** HTTP endpoint where TelemetryCollector POSTs JSON-encoded events. */
    const val TELEMETRY_URL: String = "http://10.0.2.2:8080/events"

    /** STUN endpoints. coturn 4.6 was used for the experiment in §4.2. */
    val STUN_SERVERS: List<String> = listOf(
        "stun:stun.l.google.com:19302",
        "stun:stun1.l.google.com:19302"
    )

    /** Heartbeat interval for the signalling WebSocket (seconds). */
    const val SIGNALING_HEARTBEAT_INTERVAL_SECONDS: Long = 25

    /** §4.10 in the thesis — anything shorter kills calls during 5–10 s blackouts. */
    const val ICE_FAILED_TIMEOUT_SECONDS: Long = 20

    /** Notification ID for the in-app banner used by Approach B. */
    const val INCOMING_CALL_NOTIFICATION_ID: Int = 0xC411
}
