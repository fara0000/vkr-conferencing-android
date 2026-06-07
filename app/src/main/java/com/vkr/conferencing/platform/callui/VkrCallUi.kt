package com.vkr.conferencing.platform.callui

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.annotation.RequiresApi
import com.vkr.conferencing.business.statestore.IncomingCall
import com.vkr.conferencing.business.telemetry.MonotonicClock
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.platform.audiosession.AudioSessionManager
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Thin facade over the Android Telecom stack — the equivalent of the iOS
 * `CallKitProvider`. Reports incoming calls to the system so the user sees
 * the native call UI, even on the lock screen.
 *
 * Two important details from §F11, §H5 of the thesis:
 *   1. We register a *self-managed* PhoneAccount on first use — this is the
 *      modern (API 26+) path that lets a third-party VoIP app drive the
 *      same UI as the GSM dialer.
 *   2. `addNewIncomingCall(...)` is what actually triggers the system to
 *      construct a `VkrConnectionService.Connection` for us — that connection
 *      is the one that holds answer/end callbacks.
 */
class VkrCallUi(
    private val context: Context,
    private val telemetry: TelemetryCollector,
    private val audioSession: AudioSessionManager
) {
    private val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager

    private val answerObservers: MutableMap<UUID, (UUID) -> Unit> = ConcurrentHashMap()
    private val endObservers: MutableMap<UUID, (UUID) -> Unit> = ConcurrentHashMap()

    @RequiresApi(Build.VERSION_CODES.O)
    private val phoneAccountHandle: PhoneAccountHandle by lazy {
        val handle = PhoneAccountHandle(
            ComponentName(context, VkrConnectionService::class.java),
            "vkr.self-managed"
        )
        val account = PhoneAccount.builder(handle, "VKR Conferencing")
            .setCapabilities(
                PhoneAccount.CAPABILITY_SELF_MANAGED or
                        PhoneAccount.CAPABILITY_VIDEO_CALLING
            )
            .build()
        telecom.registerPhoneAccount(account)
        handle
    }

    /**
     * Report a new incoming call to the system. **Must** be invoked
     * synchronously from the FCM HP receiver (§F12 / §H1 — Android allows a
     * little more headroom than iOS, but the principle is identical).
     */
    @RequiresApi(Build.VERSION_CODES.O)
    fun reportIncoming(call: IncomingCall, afterReport: () -> Unit) {
        val extras = Bundle().apply {
            putParcelable(
                TelecomManager.EXTRA_INCOMING_CALL_ADDRESS,
                Uri.fromParts("sip", "${call.callerDisplayName}@vkr", null)
            )
            putString(EXTRA_CALL_ID, call.callId.toString())
            putString(EXTRA_CONFERENCE_ID, call.conferenceId)
            putString(EXTRA_CALLER, call.callerDisplayName)
        }
        val reportedAt = MonotonicClock.nowMillis()
        try {
            telecom.addNewIncomingCall(phoneAccountHandle, extras)
            telemetry.recordCallKitReported(
                callId = call.callId,
                elapsedMillis = MonotonicClock.millisSince(reportedAt),
                succeeded = true
            )
            afterReport()
        } catch (t: Throwable) {
            telemetry.recordCallKitReported(call.callId, 0.0, succeeded = false)
        }
    }

    fun end(callId: UUID) {
        VkrConnectionService.endConnection(callId)
    }

    fun onAnswer(handler: (UUID) -> Unit): UUID {
        val id = UUID.randomUUID()
        answerObservers[id] = handler
        return id
    }

    fun onEnd(handler: (UUID) -> Unit): UUID {
        val id = UUID.randomUUID()
        endObservers[id] = handler
        return id
    }

    fun removeAnswerObserver(id: UUID) { answerObservers.remove(id) }
    fun removeEndObserver(id: UUID) { endObservers.remove(id) }

    // Called by VkrConnectionService when the system fires answer/end actions.
    internal fun dispatchAnswer(callId: UUID) {
        audioSession.activateForCall()
        answerObservers.values.forEach { it(callId) }
    }

    internal fun dispatchEnd(callId: UUID) {
        audioSession.deactivate()
        endObservers.values.forEach { it(callId) }
    }

    companion object {
        const val EXTRA_CALL_ID = "vkr.callId"
        const val EXTRA_CONFERENCE_ID = "vkr.conferenceId"
        const val EXTRA_CALLER = "vkr.caller"
    }
}
