package com.deadzone.core.data.config

/**
 * Application & AI Logic configuration.
 * Cloud model names live here (and via Remote Config).
 * Using gemini-3.8-flash with gemini-3.8-flash-lite (or gemini-2.5-flash-lite) fallback.
 */
data class AppConfig(
    val cloudModelName: String = "gemini-3.8-flash",
    val cloudGroundingModelName: String = "gemini-3.8-flash",
    val fallbackCloudModelName: String = "gemini-3.8-flash-lite",
    val pingUrl: String = "https://www.google.com/generate_204",
    val pingTimeoutMs: Long = 3000L,
    val requiredConsecutiveSuccesses: Int = 2,
    val tokenBudget: Int = 1200,
    val minScoreThreshold: Double = 0.15,
    val maxBusyRetries: Int = 3
)
