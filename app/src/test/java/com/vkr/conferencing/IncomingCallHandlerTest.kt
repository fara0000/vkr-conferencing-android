package com.vkr.conferencing

import com.google.common.truth.Truth.assertThat
import com.vkr.conferencing.business.incomingcall.IncomingCallApproach
import com.vkr.conferencing.business.optimizations.OptimizationFlags
import com.vkr.conferencing.business.signaling.ReconnectStrategy
import com.vkr.conferencing.business.statestore.CallState
import com.vkr.conferencing.business.statestore.canStartOutgoing
import kotlinx.serialization.json.Json
import org.junit.Test
import java.util.UUID

class IncomingCallHandlerTest {

    @Test
    fun `enum has three approaches`() {
        assertThat(IncomingCallApproach.entries).hasSize(3)
        assertThat(IncomingCallApproach.FCM_HIGH_PRIORITY_CONNECTION_SERVICE.code)
            .isEqualTo("C_FcmHP_Telecom")
    }

    @Test
    fun `call state can start outgoing only from idle`() {
        assertThat(CallState.Idle.canStartOutgoing()).isTrue()
        assertThat(CallState.Connecting(session()).canStartOutgoing()).isFalse()
        assertThat(CallState.Active(session()).canStartOutgoing()).isFalse()
    }

    @Test
    fun `reconnect strategy grows exponentially`() {
        val strategy = ReconnectStrategy(
            initialDelaySeconds = 0.5,
            maxDelaySeconds = 30.0,
            multiplier = 2.0,
            jitter = 0.0
        )
        assertThat(strategy.nextDelaySeconds()).isWithin(0.001).of(0.5)
        assertThat(strategy.nextDelaySeconds()).isWithin(0.001).of(1.0)
        assertThat(strategy.nextDelaySeconds()).isWithin(0.001).of(2.0)
        assertThat(strategy.nextDelaySeconds()).isWithin(0.001).of(4.0)
    }

    @Test
    fun `optimization flags roundtrip through json`() {
        val flags = OptimizationFlags(
            preWarmedSignaling = true,
            stunPrefetch = true,
            trickleIce = true,
            preEstablishedDtls = true
        )
        val encoded = Json.encodeToString(OptimizationFlags.serializer(), flags)
        val decoded = Json.decodeFromString(OptimizationFlags.serializer(), encoded)
        assertThat(decoded).isEqualTo(flags)
    }

    private fun session() = com.vkr.conferencing.business.statestore.CallSession(
        id = UUID.randomUUID(),
        conferenceId = "test",
        startedAt = 0
    )
}
