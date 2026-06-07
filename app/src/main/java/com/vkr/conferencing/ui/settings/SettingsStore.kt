package com.vkr.conferencing.ui.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vkr.conferencing.app.Config
import com.vkr.conferencing.business.incomingcall.IncomingCallApproach
import com.vkr.conferencing.business.optimizations.OptimizationFlags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("vkr.settings")

/**
 * Persisted settings — counterpart of the iOS `SettingsStore`. Backed by
 * DataStore so the chosen approach survives kill/relaunch, which the
 * experiment design needs (you don't want to re-pick approach between
 * cold-start trials).
 */
class SettingsStore private constructor(
    private val context: Context,
    private val approachFlow: MutableStateFlow<IncomingCallApproach>,
    private val flagsFlow: MutableStateFlow<OptimizationFlags>,
    private val iceTimeoutFlow: MutableStateFlow<Long>
) {

    val approach: StateFlow<IncomingCallApproach> = approachFlow
    val optimizationFlags: StateFlow<OptimizationFlags> = flagsFlow
    val iceFailedTimeoutSeconds: StateFlow<Long> = iceTimeoutFlow

    suspend fun setApproach(value: IncomingCallApproach) {
        approachFlow.value = value
        context.dataStore.edit { it[KEY_APPROACH] = value.code }
    }

    suspend fun setFlags(value: OptimizationFlags) {
        flagsFlow.value = value
        context.dataStore.edit {
            it[KEY_OPT_PREWARM] = value.preWarmedSignaling
            it[KEY_OPT_STUN] = value.stunPrefetch
            it[KEY_OPT_TRICKLE] = value.trickleIce
            it[KEY_OPT_DTLS] = value.preEstablishedDtls
        }
    }

    suspend fun setIceTimeout(seconds: Long) {
        iceTimeoutFlow.value = seconds
        context.dataStore.edit { it[KEY_ICE_TIMEOUT] = seconds }
    }

    companion object {
        private val KEY_APPROACH = stringPreferencesKey("approach")
        private val KEY_OPT_PREWARM = booleanPreferencesKey("opt.prewarm")
        private val KEY_OPT_STUN = booleanPreferencesKey("opt.stun")
        private val KEY_OPT_TRICKLE = booleanPreferencesKey("opt.trickle")
        private val KEY_OPT_DTLS = booleanPreferencesKey("opt.dtls")
        private val KEY_ICE_TIMEOUT = longPreferencesKey("ice.timeout")

        /** Blocking factory — used by `VKRConferencingApp.onCreate()`. */
        fun create(context: Context): SettingsStore = kotlinx.coroutines.runBlocking {
            val prefs = context.dataStore.data.first()
            val approach = IncomingCallApproach.fromCode(prefs[KEY_APPROACH])
                ?: IncomingCallApproach.FCM_HIGH_PRIORITY_CONNECTION_SERVICE
            val flags = OptimizationFlags(
                preWarmedSignaling = prefs[KEY_OPT_PREWARM] ?: true,
                stunPrefetch = prefs[KEY_OPT_STUN] ?: true,
                trickleIce = prefs[KEY_OPT_TRICKLE] ?: true,
                preEstablishedDtls = prefs[KEY_OPT_DTLS] ?: false
            )
            val timeout = prefs[KEY_ICE_TIMEOUT] ?: Config.ICE_FAILED_TIMEOUT_SECONDS
            SettingsStore(
                context,
                MutableStateFlow(approach),
                MutableStateFlow(flags),
                MutableStateFlow(timeout)
            )
        }
    }
}
