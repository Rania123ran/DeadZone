package com.deadzone.core.router

import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.retrieval.BM25Retriever
import com.deadzone.core.retrieval.ScoredFact
import java.util.UUID

sealed interface RouterDecision {
    data class StaticEmergency(val result: AskResult) : RouterDecision
    data class QueueLiveInfo(val result: AskResult, val queuedId: String) : RouterDecision
    data class RequiresLiveCheck(val result: AskResult) : RouterDecision
    data class NotInDocs(val result: AskResult) : RouterDecision
    data class ProceedToModel(val retrieved: List<ScoredFact>) : RouterDecision
}

object QuestionRouter {

    private val EMERGENCY_REGEX = Regex(
        "\\b(emergency|sos|police|ambulance|hospital|doctor|disaster|injured|medical\\s+help|helpline|112|1077)\\b",
        RegexOption.IGNORE_CASE
    )

    private val LIVE_INFO_REGEX = Regex(
        "\\b(now|today|currently|delayed|delay|delays|open\\s+now|live|traffic|price|current\\s+price|petrol\\s+price|road\\s+condition|road\\s+status|landslide|closed\\s+today|weather\\s+now|is\\s+.+\\s+open\\s+right\\s+now)\\b",
        RegexOption.IGNORE_CASE
    )

    fun route(
        question: String,
        tripId: String,
        allFacts: List<Fact>,
        startTimeMs: Long
    ): RouterDecision {
        val qTrim = question.trim()

        // 1. Emergency intent -> Static Card (Hard Rule 8: verified official contacts only)
        if (EMERGENCY_REGEX.containsMatchIn(qTrim)) {
            val emergencyFact = allFacts.find { it.kind == Fact.Kind.EMERGENCY }
                ?: allFacts.find { it.title.contains("Emergency", ignoreCase = true) || it.text.contains("112", ignoreCase = true) }

            val latency = System.currentTimeMillis() - startTimeMs
            val answerText = (emergencyFact?.text
                ?: "Official National Emergency Helpline: 112. Himachal Disaster Management Authority: 1077.") +
                "\n\nRegional control-room numbers vary by district — verify locally. Last verified: Nov 2026"

            return RouterDecision.StaticEmergency(
                AskResult(
                    status = AskResult.Status.ANSWERED,
                    answer = answerText,
                    citation = emergencyFact?.let {
                        AskResult.Citation(it.id, it.text.take(150))
                    },
                    path = AskResult.Path.STATIC,
                    latencyMs = latency,
                    modelName = "Static Emergency Protocol",
                    guardPassed = true
                )
            )
        }

        // 2. Clear live-info intent -> REQUIRES_LIVE_CHECK (Do NOT silently auto-queue)
        if (LIVE_INFO_REGEX.containsMatchIn(qTrim)) {
            val latency = System.currentTimeMillis() - startTimeMs

            return RouterDecision.RequiresLiveCheck(
                result = AskResult(
                    status = AskResult.Status.REQUIRES_LIVE_CHECK,
                    answer = "I have saved route and checkpoint info, but I cannot verify live road/weather conditions without internet. Connect to a network to check the latest status.",
                    path = AskResult.Path.RETRIEVAL_ONLY,
                    latencyMs = latency,
                    modelName = "Offline Route Rule",
                    guardPassed = false
                )
            )
        }

        // 3. Retrieval Scored Check
        val retrieved = BM25Retriever.retrieve(allFacts, qTrim)
        if (retrieved.isEmpty()) {
            val latency = System.currentTimeMillis() - startTimeMs
            return RouterDecision.NotInDocs(
                AskResult(
                    status = AskResult.Status.NOT_IN_DOCS,
                    path = AskResult.Path.RETRIEVAL_ONLY,
                    latencyMs = latency,
                    modelName = "Deterministic Router / BM25",
                    guardPassed = false
                )
            )
        }

        return RouterDecision.ProceedToModel(retrieved)
    }
}
