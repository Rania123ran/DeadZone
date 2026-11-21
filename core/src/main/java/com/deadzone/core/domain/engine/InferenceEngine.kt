package com.deadzone.core.domain.engine

import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.Fact

data class ModelOutput(
    val rawText: String,
    val source: AskResult.Path
)

interface InferenceEngine {
    suspend fun generateQA(
        question: String,
        facts: List<Fact>,
        isRetry: Boolean = false
    ): ModelOutput
}
