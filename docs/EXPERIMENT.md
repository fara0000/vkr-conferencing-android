# Reproducing Chapter 4 measurements with this client

The Android test bench is one of two clients (the other being the iOS client
in `vkr-conferencing-ios`) used to collect every measurement in §4.5–4.9 of
the thesis. The Python pipeline in `vkr-conferencing-stats` aggregates the
telemetry these clients emit.

## What the client measures, where it's measured

| Metric | Captured at | Source file |
|---|---|---|
| **TTI** — time-to-incoming-UI | from `voipPushReceived` to `incomingCallUiShown` | Approach C: `FcmConnectionServiceHandler.kt`<br>Approach A/B: `CallManager.kt` |
| **TTM** — time-to-media | from `callAccepted` to `callConnected` | `CallManager.kt` + `PeerConnectionWrapper.kt` |
| **DR** — delivery ratio | per-call boolean | computed off-device |
| **RT** — recovery time | from a `network.*` event to next `callConnected` | `NetworkObserver.kt` → `CallManager.kt` |

All four are timed with `SystemClock.elapsedRealtimeNanos()` via
`MonotonicClock`. This is §K3's answer for Android: NTP cannot move the
counter, and Doze does not pause it.

## Single measurement run

1. Connect the device, `adb logcat -s vkr.conferencing` filters our tag.
2. Open **Settings** → pick the approach.
3. Toggle the optimisations you need for the run.
4. **Telemetry** tab shows the live event flow.
5. Move the device into the lifecycle state of interest:
   * Foreground   — app on screen.
   * Background   — press Home.
   * Suspended    — wait ~30 s after backgrounding (Doze).
   * Killed       — swipe out of Recents (+ disable from Settings if needed
                    to defeat manufacturer auto-resurrection).
6. The Node.js test runner in `vkr-conferencing-stats/signaling-server`
   delivers `n=50` incoming-call payloads.
7. Python pipeline aggregates → median, p95, bootstrap CI, significance test.

## Reproducing Table 4.8 (optimisations) end-to-end

| Run | OptimizationFlags |
|---|---|
| baseline | all off |
| +PrWS | `preWarmedSignaling = true` |
| +STUN | + `stunPrefetch = true` |
| +Trickle | + `trickleIce = true` |
| +DTLS | + `preEstablishedDtls = true` |

For each row: 50 calls, Wi-Fi baseline, Approach C, Foreground.
