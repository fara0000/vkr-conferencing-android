package com.vkr.conferencing.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.vkr.conferencing.app.VKRConferencingApp
import com.vkr.conferencing.ui.conference.ConferenceScreen
import com.vkr.conferencing.ui.settings.SettingsScreen
import com.vkr.conferencing.ui.telemetry.TelemetryScreen

@Composable
fun RootScreen(container: VKRConferencingApp) {
    var tab by remember { mutableStateOf(Tab.CALL) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == Tab.CALL,
                    onClick = { tab = Tab.CALL },
                    icon = { Icon(Icons.Default.Call, contentDescription = null) },
                    label = { Text("Call") }
                )
                NavigationBarItem(
                    selected = tab == Tab.SETTINGS,
                    onClick = { tab = Tab.SETTINGS },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Settings") }
                )
                NavigationBarItem(
                    selected = tab == Tab.TELEMETRY,
                    onClick = { tab = Tab.TELEMETRY },
                    icon = { Icon(Icons.Default.Timeline, contentDescription = null) },
                    label = { Text("Telemetry") }
                )
            }
        }
    ) { padding ->
        when (tab) {
            Tab.CALL -> ConferenceScreen(container, Modifier.padding(padding))
            Tab.SETTINGS -> SettingsScreen(container, Modifier.padding(padding))
            Tab.TELEMETRY -> TelemetryScreen(container, Modifier.padding(padding))
        }
    }
}

private enum class Tab { CALL, SETTINGS, TELEMETRY }
