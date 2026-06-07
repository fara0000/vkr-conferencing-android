package com.vkr.conferencing.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.vkr.conferencing.ui.theme.VKRConferencingTheme
import com.vkr.conferencing.ui.RootScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container by lazy { VKRConferencingApp.from(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VKRConferencingTheme {
                RootScreen(container)
            }
        }

        // Pre-warming WebSocket (technique 1 in §3.5) — runs whenever we
        // become resumed so the WS handshake is already complete by the time
        // a call arrives.
        lifecycleScope.launch {
            container.preWarmedSignaling.warmIfEnabled()
        }
    }
}
