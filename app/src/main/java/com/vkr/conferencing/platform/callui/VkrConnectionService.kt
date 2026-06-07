package com.vkr.conferencing.platform.callui

import android.os.Build
import android.os.Bundle
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import androidx.annotation.RequiresApi
import com.vkr.conferencing.app.VKRConferencingApp
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Android counterpart of iOS CXProvider's `provider(_:perform:answer)` / `end`.
 *
 * The class itself is the registered `ConnectionService`; the inner
 * `VkrConnection` is the object the system uses to show the call UI and
 * dispatch answer / reject to us.
 *
 * Once instantiated by the platform, the `Connection` lives until either side
 * disconnects — even if the rest of the app is killed afterwards, the system
 * keeps the UI on screen as long as the connection is `STATE_RINGING` or
 * `STATE_ACTIVE`.
 */
@RequiresApi(Build.VERSION_CODES.O)
class VkrConnectionService : ConnectionService() {

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val extras = request?.extras ?: Bundle()
        val callIdString = extras.getString(VkrCallUi.EXTRA_CALL_ID)
        val callId = runCatching { UUID.fromString(callIdString) }.getOrDefault(UUID.randomUUID())
        val caller = extras.getString(VkrCallUi.EXTRA_CALLER) ?: "Unknown"

        val connection = VkrConnection(callId, caller, container = container)
        connection.connectionProperties = Connection.PROPERTY_SELF_MANAGED
        connection.audioModeIsVoip = true
        connection.connectionCapabilities =
            Connection.CAPABILITY_HOLD or Connection.CAPABILITY_SUPPORT_HOLD
        connection.setRinging()
        active[callId] = connection
        return connection
    }

    private val container: VKRConferencingApp
        get() = applicationContext as VKRConferencingApp

    companion object {
        private val active: MutableMap<UUID, VkrConnection> = ConcurrentHashMap()

        fun endConnection(callId: UUID) {
            active.remove(callId)?.apply {
                setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
                destroy()
            }
        }
    }

    private class VkrConnection(
        private val callId: UUID,
        private val callerName: String,
        private val container: VKRConferencingApp
    ) : Connection() {

        override fun onAnswer() {
            super.onAnswer()
            setActive()
            container.callUi.dispatchAnswer(callId)
        }

        override fun onReject() {
            super.onReject()
            setDisconnected(DisconnectCause(DisconnectCause.REJECTED))
            container.callUi.dispatchEnd(callId)
            destroy()
        }

        override fun onDisconnect() {
            super.onDisconnect()
            setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
            container.callUi.dispatchEnd(callId)
            destroy()
        }
    }
}
