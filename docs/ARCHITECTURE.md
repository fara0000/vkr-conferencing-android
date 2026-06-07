# Architecture — VKR Conferencing Android

Counterpart of `vkr-conferencing-ios/docs/ARCHITECTURE.md`. The structure is
**deliberately identical** — that's the §4.1 honesty requirement: only the
strategy slot differs between approaches A / B / C, and the same is true
between iOS and Android counterparts.

```
┌────────────────────────────────────────────────────────────────────┐
│ Layer 1 — UI (Jetpack Compose + MVVM)                              │
│ ▪ ui/RootScreen.kt                                                 │
│ ▪ ui/conference/ConferenceScreen.kt                                │
│ ▪ ui/settings/SettingsScreen.kt + SettingsStore.kt                 │
│ ▪ ui/telemetry/TelemetryScreen.kt                                  │
├────────────────────────────────────────────────────────────────────┤
│ Layer 2 — Platform APIs                                            │
│ ▪ platform/push/FcmReceiverService.kt   (FCM)                      │
│ ▪ platform/push/FcmTokenStore.kt        (HP fan-out)               │
│ ▪ platform/push/ApnsLikePushHandler.kt  (normal-priority FCM)      │
│ ▪ platform/callui/VkrCallUi.kt          (Telecom facade)           │
│ ▪ platform/callui/VkrConnectionService.kt                          │
│ ▪ platform/audiosession/AudioSessionManager.kt                     │
│ ▪ platform/audiosession/CallAudioForegroundService.kt              │
│ ▪ platform/networkobserver/NetworkObserver.kt                      │
├────────────────────────────────────────────────────────────────────┤
│ Layer 3 — Business Logic                                           │
│ ▪ business/callmanager/CallManager.kt                              │
│ ▪ business/signaling/SignalingClient.kt + ReconnectStrategy.kt     │
│ ▪ business/signaling/SignalingMessage.kt                           │
│ ▪ business/statestore/CallState.kt + CallStateStore.kt             │
│ ▪ business/telemetry/TelemetryCollector.kt + MonotonicClock.kt     │
│ ▪ business/incomingcall/                                           │
│   ├ IncomingCallHandler.kt (interface)                             │
│   ├ WebSocketOnlyHandler.kt           — Approach A                 │
│   ├ PushCustomUiHandler.kt            — Approach B                 │
│   ├ FcmConnectionServiceHandler.kt    — Approach C (recommended)   │
│   └ IncomingCallHandlerFactory.kt                                  │
│ ▪ business/optimizations/                                          │
│   ├ OptimizationFlags.kt                                           │
│   ├ PreWarmedSignaling.kt                                          │
│   ├ StunPrefetcher.kt                                              │
│   └ PreEstablishedDtls.kt                                          │
├────────────────────────────────────────────────────────────────────┤
│ Layer 4 — Media Stack (Google WebRTC for Android)                  │
│ ▪ media/peerconnection/PeerConnectionFactoryWrapper.kt             │
│ ▪ media/peerconnection/PeerConnectionWrapper.kt                    │
│ ▪ media/ice/TrickleIce.kt                                          │
│ ▪ media/codecs/CodecPreferences.kt                                 │
└────────────────────────────────────────────────────────────────────┘
```

## Strategy boundary

`IncomingCallHandler` is identical to the iOS protocol. The thing it owns is
**only the delivery path**:

* `WebSocketOnlyHandler` — Approach A. Subscribes to `SignalingClient` and
  forwards `incomingCall` messages.
* `PushCustomUiHandler` — Approach B. Subscribes to the normal-priority FCM
  pipeline (`ApnsLikePushHandler`) + the WebSocket as a best-effort fast
  path.
* `FcmConnectionServiceHandler` — Approach C. Subscribes to the FCM
  HIGH-priority pipeline (`FcmTokenStore.onHighPriorityPush`) and
  **synchronously** calls `VkrCallUi.reportIncoming(...)` → Telecom shows the
  native call UI even on the lock screen.

Everything below the Strategy line is shared.

## Where the four optimisations sit

| Technique | File | Cumulative Δ TTM median |
|---|---|---|
| Pre-warming WebSocket | `business/optimizations/PreWarmedSignaling.kt` | −23 % |
| STUN pre-fetch | `business/optimizations/StunPrefetcher.kt` | −42 % |
| Trickle ICE | `media/ice/TrickleIce.kt` | −50 % |
| Pre-established DTLS | `business/optimizations/PreEstablishedDtls.kt` | −62 % |

## Permissions / manifest highlights

* `MANAGE_OWN_CALLS` — required by `ConnectionService` self-managed mode.
* `USE_FULL_SCREEN_INTENT` — required for lock-screen call UI fallback on
  Android 14+ (where the system tightened the rules).
* `FOREGROUND_SERVICE_PHONE_CALL` — declared on the active-call audio
  service so the OS keeps the microphone hot.
* `BIND_TELECOM_CONNECTION_SERVICE` — Android's `ConnectionService`
  binding permission, set on `VkrConnectionService`.
* `POST_NOTIFICATIONS` — Android 13+ runtime permission for Approach B
  banner.
