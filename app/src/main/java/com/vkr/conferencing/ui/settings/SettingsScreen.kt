package com.vkr.conferencing.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vkr.conferencing.app.VKRConferencingApp
import com.vkr.conferencing.business.incomingcall.IncomingCallApproach
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(container: VKRConferencingApp, modifier: Modifier = Modifier) {
    val approach by container.settings.approach.collectAsState()
    val flags by container.settings.optimizationFlags.collectAsState()
    val iceTimeout by container.settings.iceFailedTimeoutSeconds.collectAsState()
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Approach (Chapter 4)", style = MaterialTheme.typography.titleMedium)

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            IncomingCallApproach.entries.forEachIndexed { index, value ->
                SegmentedButton(
                    selected = approach == value,
                    onClick = { scope.launch { container.settings.setApproach(value) } },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = IncomingCallApproach.entries.size
                    )
                ) { Text(value.shortLabel) }
            }
        }
        Text(
            approach.detailedDescription,
            style = MaterialTheme.typography.bodySmall
        )

        HorizontalDivider()
        Text("Optimisations (Chapter 3)", style = MaterialTheme.typography.titleMedium)

        OptimizationRow("Pre-warming WebSocket", flags.preWarmedSignaling) {
            scope.launch { container.settings.setFlags(flags.copy(preWarmedSignaling = it)) }
        }
        OptimizationRow("STUN pre-fetch", flags.stunPrefetch) {
            scope.launch { container.settings.setFlags(flags.copy(stunPrefetch = it)) }
        }
        OptimizationRow("Trickle ICE", flags.trickleIce) {
            scope.launch { container.settings.setFlags(flags.copy(trickleIce = it)) }
        }
        OptimizationRow("Pre-established DTLS", flags.preEstablishedDtls) {
            scope.launch { container.settings.setFlags(flags.copy(preEstablishedDtls = it)) }
        }
        Text(
            "Cumulative TTM effect at Wi-Fi baseline: 2780 → 1050 ms (−62 %, ×2.6).",
            style = MaterialTheme.typography.bodySmall
        )

        HorizontalDivider()
        Text("Network behaviour", style = MaterialTheme.typography.titleMedium)
        Text("ICE failed timeout: ${iceTimeout}s")
        Slider(
            value = iceTimeout.toFloat(),
            onValueChange = { scope.launch { container.settings.setIceTimeout(it.toLong()) } },
            valueRange = 5f..60f
        )
        Text(
            "Section 4.10 recommends ≥ 20 s — anything shorter kills calls during normal 5–10 s mobile blackouts.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun OptimizationRow(label: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}
