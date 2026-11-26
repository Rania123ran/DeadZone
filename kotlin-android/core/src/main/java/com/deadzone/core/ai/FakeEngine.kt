package com.deadzone.core.ai

import com.deadzone.core.domain.engine.InferenceEngine
import com.deadzone.core.domain.engine.ModelOutput
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.retrieval.BM25Retriever

data class FakeEngineConfig(
    val injectInventedNumber: Boolean = false,
    val injectInvalidFactId: Boolean = false,
    val injectFakeQuote: Boolean = false,
    val forceVerdict: QAResponse.Verdict? = null,
    val simulatedPath: AskResult.Path = AskResult.Path.ON_DEVICE
)

/**
 * Deterministic Fake Engine strictly named FakeEngine.
 * Allowed ONLY in unit tests (Hard Rule 4).
 */
class FakeEngine(val config: FakeEngineConfig = FakeEngineConfig()) : InferenceEngine {

    override suspend fun generateQA(
        question: String,
        facts: List<Fact>,
        isRetry: Boolean,
        tripContext: com.deadzone.core.domain.engine.TripContext?
    ): ModelOutput {
        val source = config.simulatedPath

        if (config.forceVerdict != null) {
            val json = """{"verdict": "${config.forceVerdict.name}"}"""
            return ModelOutput(rawText = json, source = source)
        }

        if (facts.isEmpty()) {
            return ModelOutput(rawText = """{"verdict": "NOT_IN_DOCS"}""", source = source)
        }

        // Match the fact
        val matchedFact = facts.first()

        // Sentence splitting
        val sentences = matchedFact.text.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }
        val expandedTokens = BM25Retriever.expandTokens(BM25Retriever.tokenize(question))

        // Best sentence
        val quote = sentences.maxByOrNull { s ->
            val sTokens = BM25Retriever.tokenize(s)
            var count = sTokens.count { it in expandedTokens }
            if (question.contains("time", ignoreCase = true) && Regex("\\d+:\\d+").containsMatchIn(s)) count += 4
            if (question.contains("petrol", ignoreCase = true) && s.contains("fuel", ignoreCase = true)) count += 4
            count
        } ?: sentences.first()

        if (config.injectInvalidFactId) {
            val json = """{"verdict": "ANSWERED", "factId": "non-existent-999", "quote": "$quote", "answer": "$quote"}"""
            return ModelOutput(rawText = json, source = source)
        }

        if (config.injectFakeQuote) {
            val json = """{"verdict": "ANSWERED", "factId": "${matchedFact.id}", "quote": "Completely hallucinated quote.", "answer": "Hallucinated answer."}"""
            return ModelOutput(rawText = json, source = source)
        }

        if (config.injectInventedNumber) {
            val json = """{"verdict": "ANSWERED", "factId": "${matchedFact.id}", "quote": "$quote", "answer": "$quote Extra delay 09:45 PM cost 9999."}"""
            return ModelOutput(rawText = json, source = source)
        }

        val json = """{"verdict": "ANSWERED", "factId": "${matchedFact.id}", "quote": "$quote", "answer": "$quote"}"""
        return ModelOutput(rawText = json, source = source)
    }
}
