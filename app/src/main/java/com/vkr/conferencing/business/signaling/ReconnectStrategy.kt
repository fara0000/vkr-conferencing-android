package com.vkr.conferencing.business.signaling

import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * Exponential back-off with jitter (§M7). 0.5 s → 1 → 2 → 4 … capped at 30 s.
 * Jitter ±20 % to avoid the thundering-herd after a global blackout.
 */
class ReconnectStrategy(
    private val initialDelaySeconds: Double = 0.5,
    private val maxDelaySeconds: Double = 30.0,
    private val multiplier: Double = 2.0,
    private val jitter: Double = 0.2
) {
    private var attempt = 0

    fun nextDelaySeconds(): Double {
        val base = min(initialDelaySeconds * multiplier.pow(attempt.toDouble()), maxDelaySeconds)
        attempt++
        val spread = base * jitter
        return base + Random.nextDouble(-spread, spread)
    }

    fun reset() { attempt = 0 }
}
