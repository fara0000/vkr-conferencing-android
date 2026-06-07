package com.vkr.conferencing.platform.audiosession

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import com.vkr.conferencing.business.telemetry.TelemetryCollector

/** Android equivalent of iOS `AudioSessionManager`. Centralises audio mode flip-flop (§I5). */
class AudioSessionManager(
    private val context: Context,
    private val telemetry: TelemetryCollector
) {
    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun activateForCall() {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = true
            telemetry.recordSignalingState("audio.activated")
        } catch (t: Throwable) {
            telemetry.recordSignalingState("audio.failed:${t.message}")
        }
    }

    fun deactivate() {
        try {
            audioManager.mode = AudioManager.MODE_NORMAL
            audioManager.isSpeakerphoneOn = false
            telemetry.recordSignalingState("audio.deactivated")
        } catch (_: Throwable) { /* best-effort */ }
    }

    fun callAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
}
