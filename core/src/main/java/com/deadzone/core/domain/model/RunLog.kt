package com.deadzone.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ConnectivityState {
    OFFLINE,
    WEAK,
    ONLINE
}

@Serializable
data class RunLog(
    val id: String,
    val timestamp: Long,
    val question: String,
    val tripId: String,
    val path: AskResult.Path,
    val status: AskResult.Status,
    val latencyMs: Long,
    val retrievedFactIds: List<String>,
    val verdict: String? = null,
    val guardDowngrade: Boolean = false,
    val guardError: String? = null
)

@Serializable
data class QueuedQuestion(
    val id: String,
    val tripId: String,
    val question: String,
    val createdAt: Long = System.currentTimeMillis(),
    val status: QueueStatus = QueueStatus.QUEUED,
    val attempts: Int = 0,
    val answer: String? = null,
    val citationQuote: String? = null
) {
    enum class QueueStatus { QUEUED, PENDING, FLUSHING, ANSWERED, RESOLVED, FAILED }
}

@Serializable
data class ItineraryPatch(
    val type: PatchType,
    val description: String,
    val targetFactId: String? = null,
    val newFact: Fact? = null
) {
    enum class PatchType { DELAY, CONFLICT, PLAN_B }
}

@Serializable
data class SyncResult(
    val answers: List<BatchedAnswer>,
    val patches: List<ItineraryPatch>,
    val alerts: List<String>,
    val bytesSent: Long,
    val bytesReceived: Long
)

@Serializable
data class BatchedAnswer(
    val queueId: String,
    val question: String,
    val answer: String,
    val citationQuote: String? = null,
    val grounded: Boolean = true
)
