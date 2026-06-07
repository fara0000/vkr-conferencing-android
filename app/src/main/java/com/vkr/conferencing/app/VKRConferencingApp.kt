package com.vkr.conferencing.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.vkr.conferencing.R
import com.vkr.conferencing.business.callmanager.CallManager
import com.vkr.conferencing.business.incomingcall.IncomingCallApproach
import com.vkr.conferencing.business.incomingcall.IncomingCallHandler
import com.vkr.conferencing.business.incomingcall.IncomingCallHandlerFactory
import com.vkr.conferencing.business.optimizations.PreEstablishedDtls
import com.vkr.conferencing.business.optimizations.PreWarmedSignaling
import com.vkr.conferencing.business.optimizations.StunPrefetcher
import com.vkr.conferencing.business.signaling.SignalingClient
import com.vkr.conferencing.business.statestore.CallStateStore
import com.vkr.conferencing.business.telemetry.TelemetryCollector
import com.vkr.conferencing.media.peerconnection.PeerConnectionFactoryWrapper
import com.vkr.conferencing.platform.audiosession.AudioSessionManager
import com.vkr.conferencing.platform.callui.VkrCallUi
import com.vkr.conferencing.platform.networkobserver.NetworkObserver
import com.vkr.conferencing.platform.push.ApnsLikePushHandler
import com.vkr.conferencing.platform.push.FcmTokenStore
import com.vkr.conferencing.ui.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Application entry point + dependency container.
 *
 * Mirrors the iOS `AppContainer` exactly — same four layers, same Strategy
 * slot. The reason both clients are organised identically is that §4.1 of the
 * thesis depends on it: the comparison is honest only because nothing besides
 * the strategy differs across the three approaches.
 */
class VKRConferencingApp : Application() {

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob())

    // Settings & shared state
    lateinit var settings: SettingsStore
        private set
    lateinit var callStateStore: CallStateStore
        private set

    // Layer 2 — Platform APIs
    lateinit var audioSession: AudioSessionManager
        private set
    lateinit var callUi: VkrCallUi
        private set
    lateinit var networkObserver: NetworkObserver
        private set
    lateinit var fcmTokenStore: FcmTokenStore
        private set
    lateinit var apnsLikePushHandler: ApnsLikePushHandler
        private set

    // Layer 3 — Business Logic
    lateinit var telemetry: TelemetryCollector
        private set
    lateinit var signaling: SignalingClient
        private set
    lateinit var preWarmedSignaling: PreWarmedSignaling
        private set
    lateinit var stunPrefetcher: StunPrefetcher
        private set
    lateinit var preEstablishedDtls: PreEstablishedDtls
        private set
    lateinit var callManager: CallManager
        private set
    var currentHandler: IncomingCallHandler? = null
        private set

    // Layer 4 — Media stack
    lateinit var peerConnectionFactory: PeerConnectionFactoryWrapper
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        settings = SettingsStore.create(this)
        callStateStore = CallStateStore()
        telemetry = TelemetryCollector(Config.TELEMETRY_URL, appScope)
        peerConnectionFactory = PeerConnectionFactoryWrapper(this)
        signaling = SignalingClient(Config.SIGNALING_URL, telemetry, appScope)
        audioSession = AudioSessionManager(this, telemetry)
        callUi = VkrCallUi(this, telemetry, audioSession)
        networkObserver = NetworkObserver(this, telemetry, appScope)
        fcmTokenStore = FcmTokenStore(telemetry)
        apnsLikePushHandler = ApnsLikePushHandler(telemetry)
        preWarmedSignaling = PreWarmedSignaling(signaling, settings)
        stunPrefetcher = StunPrefetcher(Config.STUN_SERVERS, telemetry, settings)
        preEstablishedDtls = PreEstablishedDtls(telemetry, settings)

        callManager = CallManager(
            signaling = signaling,
            callUi = callUi,
            audioSession = audioSession,
            networkObserver = networkObserver,
            peerConnectionFactory = peerConnectionFactory,
            stunPrefetcher = stunPrefetcher,
            preEstablishedDtls = preEstablishedDtls,
            telemetry = telemetry,
            stateStore = callStateStore,
            scope = appScope
        )

        registerNotificationChannels()

        // Hot-swap the Strategy when Settings changes.
        appScope.launch {
            settings.approach.collectLatest { approach -> swapHandler(approach) }
        }
    }

    private fun swapHandler(approach: IncomingCallApproach) {
        currentHandler?.deactivate()
        val next = IncomingCallHandlerFactory.create(
            approach = approach,
            signaling = signaling,
            callManager = callManager,
            callUi = callUi,
            fcmTokenStore = fcmTokenStore,
            apnsLikePushHandler = apnsLikePushHandler,
            telemetry = telemetry,
            scope = appScope
        )
        next.activate()
        currentHandler = next
        telemetry.recordApproachSwitched(approach)
    }

    private fun registerNotificationChannels() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_INCOMING_CALL,
                    getString(R.string.channel_calls_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = getString(R.string.channel_calls_description)
                    setShowBadge(false)
                },
                NotificationChannel(
                    CHANNEL_ACTIVE_CALL,
                    getString(R.string.channel_audio_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.channel_audio_description)
                    setShowBadge(false)
                }
            )
        )
    }

    companion object {
        const val CHANNEL_INCOMING_CALL = "vkr.incoming"
        const val CHANNEL_ACTIVE_CALL = "vkr.active"

        @Volatile
        private var instance: VKRConferencingApp? = null

        fun from(context: Context): VKRConferencingApp =
            (context.applicationContext as? VKRConferencingApp)
                ?: instance!!
    }
}
