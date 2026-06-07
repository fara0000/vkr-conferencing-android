package com.vkr.conferencing.ui.conference

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vkr.conferencing.app.VKRConferencingApp
import com.vkr.conferencing.business.statestore.CallState
import com.vkr.conferencing.business.statestore.IncomingCall
import com.vkr.conferencing.business.telemetry.MonotonicClock
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ConferenceScreen(container: VKRConferencingApp, modifier: Modifier = Modifier) {
    val state by container.callStateStore.state.collectAsState()
    val scope = rememberCoroutineScope()
    var conferenceId by remember { mutableStateOf("conf-${(1000..9999).random()}") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Call state", style = MaterialTheme.typography.titleMedium)
        Text(state.userFacingDescription(), style = MaterialTheme.typography.bodyLarge)

        HorizontalDivider()

        OutlinedTextField(
            value = conferenceId,
            onValueChange = { conferenceId = it },
            label = { Text("Conference ID") }
        )
        Button(
            enabled = state.canStartOutgoing(),
            onClick = { scope.launch { container.callManager.startOutgoing(conferenceId) } }
        ) { Text("Place outgoing call") }

        Button(
            onClick = {
                val mock = IncomingCall(
                    callId = UUID.randomUUID(),
                    conferenceId = conferenceId,
                    callerDisplayName = "Bench Caller",
                    receivedAt = MonotonicClock.nowMillis(),
                    arrivalChannel = IncomingCall.ArrivalChannel.SIGNALING_WEBSOCKET
                )
                scope.launch {
                    container.callManager.handleIncoming(mock, source = "localSimulation")
                }
            }
        ) { Text("Simulate incoming (test)") }

        HorizontalDivider()

        when (val s = state) {
            is CallState.Active -> {
                Text("Active session: ${s.session.id.toString().take(8)}…")
                Button(onClick = { container.callManager.hangUp() }) { Text("Hang up") }
            }
            else -> Text("No active call", style = MaterialTheme.typography.bodySmall)
        }
    }
}
