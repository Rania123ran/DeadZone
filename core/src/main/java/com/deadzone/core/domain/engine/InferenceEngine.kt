package com.deadzone.core.domain.engine

import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.Fact

data class ModelOutput(
    val rawText: String,
    val source: AskResult.Path,
    val modelName: String = when (source) {
        AskResult.Path.ON_DEVICE -> "On-Device: Gemini Nano (PREVIEW_FAST)"
        AskResult.Path.CLOUD -> "Cloud: gemini-3.8-flash"
        AskResult.Path.STATIC -> "Static Emergency Protocol"
        AskResult.Path.QUEUED -> "Offline Reconnect Queue"
        AskResult.Path.RETRIEVAL_ONLY -> "Offline Hybrid · Local BM25 + VerbatimGuard"
    }
)

interface InferenceEngine {
    suspend fun generateQA(
        question: String,
        facts: List<Fact>,
        isRetry: Boolean = false
    ): ModelOutput
}
