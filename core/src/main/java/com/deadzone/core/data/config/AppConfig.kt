package com.deadzone.core.data.config

/**
 * Application & AI Logic configuration.
 * Cloud model names live here (and via Remote Config), NEVER hardcoded Gemini 2.5 (Hard Rule 3).
 */
data class AppConfig(
    // Valid models from https://firebase.google.com/docs/ai-logic/models (e.g. gemini-3.5-flash-lite, gemini-3.8-flash, gemini-3.0-flash)
    val cloudModelName: String = "gemini-3.5-flash-lite",
    val cloudGroundingModelName: String = "gemini-3.8-flash",
    val pingUrl: String = "https://www.google.com/generate_204",
    val pingTimeoutMs: Long = 3000L,
    val requiredConsecutiveSuccesses: Int = 2,
    val tokenBudget: Int = 1200,
    val minScoreThreshold: Double = 0.15,
    val maxBusyRetries: Int = 3
)
