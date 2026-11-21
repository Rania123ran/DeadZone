package com.deadzone.core.data.db

import androidx.room.*
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.domain.model.QueuedQuestion
import com.deadzone.core.domain.model.RunLog

@Entity(tableName = "facts")
data class FactEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val kind: String,
    val title: String,
    val text: String,
    val source: String,
    val retrievedAt: Long?,
    val updatedAt: Long
) {
    fun toDomain(): Fact = Fact(
        id = id,
        tripId = tripId,
        kind = Fact.Kind.valueOf(kind),
        title = title,
        text = text,
        source = Fact.Source.valueOf(source),
        retrievedAt = retrievedAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(f: Fact): FactEntity = FactEntity(
            id = f.id,
            tripId = f.tripId,
            kind = f.kind.name,
            title = f.title,
            text = f.text,
            source = f.source.name,
            retrievedAt = f.retrievedAt,
            updatedAt = f.updatedAt
        )
    }
}

@Entity(tableName = "queue")
data class QueuedQuestionEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val question: String,
    val createdAt: Long,
    val status: String,
    val attempts: Int,
    val answer: String?,
    val citationQuote: String? = null
) {
    fun toDomain(): QueuedQuestion = QueuedQuestion(
        id = id,
        tripId = tripId,
        question = question,
        createdAt = createdAt,
        status = try {
            QueuedQuestion.QueueStatus.valueOf(status)
        } catch (_: Exception) {
            QueuedQuestion.QueueStatus.QUEUED
        },
        attempts = attempts,
        answer = answer,
        citationQuote = citationQuote
    )

    companion object {
        fun fromDomain(q: QueuedQuestion): QueuedQuestionEntity = QueuedQuestionEntity(
            id = q.id,
            tripId = q.tripId,
            question = q.question,
            createdAt = q.createdAt,
            status = q.status.name,
            attempts = q.attempts,
            answer = q.answer,
            citationQuote = q.citationQuote
        )
    }
}

@Entity(tableName = "logs")
data class RunLogEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val question: String,
    val tripId: String,
    val path: String,
    val status: String,
    val latencyMs: Long,
    val retrievedFactIdsJson: String,
    val verdict: String?,
    val guardDowngrade: Boolean,
    val guardError: String?
) {
    fun toDomain(): RunLog = RunLog(
        id = id,
        timestamp = timestamp,
        question = question,
        tripId = tripId,
        path = try { AskResult.Path.valueOf(path) } catch (_: Exception) { AskResult.Path.RETRIEVAL_ONLY },
        status = try { AskResult.Status.valueOf(status) } catch (_: Exception) { AskResult.Status.ERROR },
        latencyMs = latencyMs,
        retrievedFactIds = if (retrievedFactIdsJson.isBlank()) emptyList() else retrievedFactIdsJson.split(","),
        verdict = verdict,
        guardDowngrade = guardDowngrade,
        guardError = guardError
    )

    companion object {
        fun fromDomain(l: RunLog): RunLogEntity = RunLogEntity(
            id = l.id,
            timestamp = l.timestamp,
            question = l.question,
            tripId = l.tripId,
            path = l.path.name,
            status = l.status.name,
            latencyMs = l.latencyMs,
            retrievedFactIdsJson = l.retrievedFactIds.joinToString(","),
            verdict = l.verdict,
            guardDowngrade = l.guardDowngrade,
            guardError = l.guardError
        )
    }
}
