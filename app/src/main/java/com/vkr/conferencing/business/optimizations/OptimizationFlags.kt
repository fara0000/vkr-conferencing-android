package com.vkr.conferencing.business.optimizations

import kotlinx.serialization.Serializable

/**
 * Toggleable optimisations from §3.5 — matches `OptimizationFlags.swift`
 * verbatim so the same per-technique deltas can be reproduced on both
 * platforms.
 */
@Serializable
data class OptimizationFlags(
    val preWarmedSignaling: Boolean,
    val stunPrefetch: Boolean,
    val trickleIce: Boolean,
    val preEstablishedDtls: Boolean
) {
    companion object {
        val ALL_ENABLED = OptimizationFlags(
            preWarmedSignaling = true,
            stunPrefetch = true,
            trickleIce = true,
            preEstablishedDtls = false
        )

        val BASELINE = OptimizationFlags(
            preWarmedSignaling = false,
            stunPrefetch = false,
            trickleIce = false,
            preEstablishedDtls = false
        )
    }
}
