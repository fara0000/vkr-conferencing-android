# ВКР Конференции — клиент Android

> `vkr-conferencing-android`

Эталонный Android-клиент к магистерской ВКР **«Исследование подходов к разработке мобильных приложений для онлайн-конференций на основе технологий передачи мультимедийных сообщений»** (ITMO, 2026).

Реализация трёх архитектурных подходов к обработке входящих вызовов на Android, сравниваемых в Главе 4 ВКР, плюс четыре техники оптимизации критического пути установления соединения.

## What this repo is

A working Jetpack Compose test-bench app that implements **the same three approaches as runtime-switchable strategies inside one APK** (paragraph 4.1 of the thesis):

| Approach | Delivery channel | Call UI | DR in Killed (thesis result) |
|---|---|---|---|
| **A — WebSocket-Only** | only WebSocket | in-app | **0 %** |
| **B — Push + Custom UI** | normal FCM | in-app banner | **66 %** |
| **C — FCM High-Priority + ConnectionService** | FCM HP | system Telecom UI | **97 %** |

Switching the approach in Settings only swaps the `IncomingCallHandler` implementation — every other layer is shared. Same idea as the iOS counterpart: a single APK, the strategy changes, everything else stays identical.

## Architecture — 4 layers

```
┌─────────────────────────────────────────────────────────┐
│  1. UI Layer (Jetpack Compose + MVVM)                   │
│     IncomingCallScreen · ConferenceScreen · Settings    │
├─────────────────────────────────────────────────────────┤
│  2. Platform APIs Layer                                 │
│     FCM Receiver · Telecom/ConnectionService            │
│     AudioManager · ConnectivityManager.NetworkCallback  │
├─────────────────────────────────────────────────────────┤
│  3. Business Logic Layer                                │
│     CallManager · SignalingClient · StateStore          │
│     TelemetryCollector · IncomingCallHandlers           │
├─────────────────────────────────────────────────────────┤
│  4. Media Stack Layer (Google WebRTC)                   │
│     PeerConnection · ICE · Opus · H.264                 │
└─────────────────────────────────────────────────────────┘
```

The principle is identical to the iOS version: each layer talks only to its neighbour, and the platform layer hides every Android specificity from the business logic — that is what lets the three approaches share the same `CallManager`.

## Four optimisation techniques

Implemented inside Approach C and individually toggleable in `Settings`. Cumulative effect from the thesis (Wi-Fi baseline, TTM median):

| Technique | Source file | Cumulative Δ median |
|---|---|---|
| Pre-warming WebSocket | `business/optimizations/PreWarmedSignaling.kt` | **−23 %** |
| STUN pre-fetch | `business/optimizations/StunPrefetcher.kt` | **−42 %** |
| Trickle ICE | `media/ice/TrickleIce.kt` | **−50 %** |
| Pre-established DTLS | `business/optimizations/PreEstablishedDtls.kt` | **−62 %** |

## Metrics (TelemetryCollector)

Times are measured with `SystemClock.elapsedRealtimeNanos()` — monotonic, immune to NTP/wall-clock jumps. Four metrics are emitted exactly as in Chapter 4:

* **TTI** — time-to-incoming-UI
* **TTM** — time-to-media (first SRTP packet)
* **DR** — delivery ratio (per-call boolean)
* **RT** — recovery time after a network event

Events are POSTed to the bundled Node.js telemetry server in [`vkr-conferencing-stats`](https://github.com/fara0000/vkr-conferencing-stats).

## Build

Requires **Android Studio Hedgehog (2023.1.1)** or newer, JDK 17, Android SDK 34.

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

For Approach C you need:

1. A Firebase project with FCM enabled.
2. `app/google-services.json` placed next to `app/build.gradle.kts` (an `.example` template is committed; the real file is gitignored).
3. The default app to be granted the **Phone** role on first launch — required for `ConnectionService` UI on the lock screen.

Approach A and B run without FCM credentials.

## Configuration

`app/src/main/java/com/vkr/conferencing/app/Config.kt`:

```kotlin
const val SIGNALING_URL  = "wss://your-signaling-server.example/ws"
val STUN_SERVERS         = listOf("stun:stun.l.google.com:19302")
val TURN_SERVERS         = listOf(/* … */)
const val TELEMETRY_URL  = "https://your-telemetry-server.example/events"
```

Point those at the bundled Node.js server in `vkr-conferencing-stats/signaling-server` for local runs.

## Repository map

```
app/src/main/java/com/vkr/conferencing/
├── app/                       — Application, MainActivity, Config
├── ui/                        — Compose screens + view-models (Layer 1)
├── platform/                  — Layer 2 (FCM, Telecom, audio, network)
├── business/
│   ├── callmanager/           — central session controller
│   ├── signaling/             — OkHttp WebSocket + reconnect
│   ├── statestore/            — reactive StateFlow store
│   ├── telemetry/             — TelemetryCollector + monotonic timers
│   ├── incomingcall/          — Strategy: A / B / C
│   └── optimizations/         — 4 optimisation techniques
└── media/                     — Layer 4 (PeerConnection, ICE, codecs)
docs/
├── ARCHITECTURE.md
└── EXPERIMENT.md
```

## Related repositories

* [`vkr-conferencing-ios`](https://github.com/fara0000/vkr-conferencing-ios) — iOS counterpart
* [`vkr-conferencing-stats`](https://github.com/fara0000/vkr-conferencing-stats) — Python statistics + Node.js signaling server
* [`vkr-conferencing-landing`](https://github.com/fara0000/vkr-conferencing-landing) — landing page with thesis summary

## License

MIT. See [LICENSE](LICENSE).
