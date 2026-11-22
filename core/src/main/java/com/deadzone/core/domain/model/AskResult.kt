package com.deadzone.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class AskResult(
    val status: Status,
    val answer: String? = null,
    val citation: Citation? = null,
    val path: Path,
    val latencyMs: Long,
    val queuedId: String? = null,
    val modelName: String? = null,
    val guardPassed: Boolean? = null
) {
    @Serializable
    enum class Status {
        ANSWERED,
        QUEUED,
        NOT_IN_DOCS,
        ERROR,
        REQUIRES_LIVE_CHECK
    }

    @Serializable
    enum class Path {
        ON_DEVICE,
        CLOUD,
        RETRIEVAL_ONLY,
        STATIC,
        QUEUED
    }

    @Serializable
    data class Citation(
        val factId: String,
        val quote: String
    )
}
