package com.vkr.conferencing.business.incomingcall

interface IncomingCallHandler {
    val approach: IncomingCallApproach
    /** True when this handler relies on an in-app banner (not Telecom). */
    val rendersInAppUi: Boolean

    fun activate()
    fun deactivate()
}

/**
 * The Strategy enum that gets switched between Approaches A / B / C.
 * Same `IncomingCallHandler` slot as iOS.
 */
enum class IncomingCallApproach(val code: String) {
    /** Approach A — WebSocket only, in-app UI. DR in Killed ≈ 0 %. */
    WEBSOCKET_ONLY("A_WebSocket"),

    /** Approach B — normal FCM + custom in-app UI. DR in Killed ≈ 66 %. */
    PUSH_CUSTOM_UI("B_PushCustomUI"),

    /** Approach C — FCM High-Priority + ConnectionService. DR in Killed ≈ 97 %. */
    FCM_HIGH_PRIORITY_CONNECTION_SERVICE("C_FcmHP_Telecom");

    val shortLabel: String
        get() = when (this) {
            WEBSOCKET_ONLY -> "A · WS"
            PUSH_CUSTOM_UI -> "B · Push"
            FCM_HIGH_PRIORITY_CONNECTION_SERVICE -> "C · FCM HP"
        }

    val detailedDescription: String
        get() = when (this) {
            WEBSOCKET_ONLY ->
                "Approach A — incoming calls arrive only through the WebSocket. DR in Killed ≈ 0 %. Useful as a control."
            PUSH_CUSTOM_UI ->
                "Approach B — regular FCM wakes the app, which draws its own banner. DR in Killed ≈ 66 %."
            FCM_HIGH_PRIORITY_CONNECTION_SERVICE ->
                "Approach C — FCM High-Priority + ConnectionService. Works even in Doze; native call UI on the lock screen. DR in Killed ≈ 97 %. Recommended."
        }

    companion object {
        fun fromCode(code: String?): IncomingCallApproach? = entries.firstOrNull { it.code == code }
    }
}
