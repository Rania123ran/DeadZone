package com.deadzone.core.data.db

import androidx.room.*
import com.deadzone.core.domain.model.*

@Entity(tableName = "facts")
data class FactEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val category: String = FactCategory.ROUTE_WAYPOINT.name,
    val title: String,
    val description: String = "",
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKm: Double? = null,
    val connectivityZone: String = SignalClassification.UNKNOWN.name,
    val sourceType: String = FactSourceType.OFFICIAL_STATIC.name,
    val sourceLabel: String? = null,
    val lastVerifiedAt: Long = System.currentTimeMillis(),
    val isVerifiedBooking: Boolean = false,
    val kind: String = Fact.Kind.PACK.name,
    val text: String = description,
    val source: String = Fact.Source.STATIC.name,
    val retrievedAt: Long? = lastVerifiedAt,
    val updatedAt: Long = lastVerifiedAt
) {
    fun toDomain(): Fact = Fact(
        id = id,
        tripId = tripId,
        category = try { FactCategory.valueOf(category) } catch (_: Exception) { FactCategory.ROUTE_WAYPOINT },
        title = title,
        description = if (description.isNotBlank()) description else text,
        locationName = locationName,
        latitude = latitude,
        longitude = longitude,
        distanceKm = distanceKm,
        connectivityZone = try { SignalClassification.valueOf(connectivityZone) } catch (_: Exception) { SignalClassification.UNKNOWN },
        sourceType = try { FactSourceType.valueOf(sourceType) } catch (_: Exception) { FactSourceType.OFFICIAL_STATIC },
        sourceLabel = sourceLabel,
        lastVerifiedAt = lastVerifiedAt,
        isVerifiedBooking = isVerifiedBooking,
        kind = try { Fact.Kind.valueOf(kind) } catch (_: Exception) { Fact.Kind.PACK },
        text = if (text.isNotBlank()) text else description,
        source = try { Fact.Source.valueOf(source) } catch (_: Exception) { Fact.Source.STATIC },
        retrievedAt = retrievedAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(f: Fact): FactEntity = FactEntity(
            id = f.id,
            tripId = f.tripId,
            category = f.category.name,
            title = f.title,
            description = f.description.ifEmpty { f.text },
            locationName = f.locationName,
            latitude = f.latitude,
            longitude = f.longitude,
            distanceKm = f.distanceKm,
            connectivityZone = f.connectivityZone.name,
            sourceType = f.sourceType.name,
            sourceLabel = f.sourceLabel,
            lastVerifiedAt = f.lastVerifiedAt,
            isVerifiedBooking = f.isVerifiedBooking,
            kind = f.kind.name,
            text = f.text.ifEmpty { f.description },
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

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey val id: String,
    val title: String,
    val origin: String,
    val destination: String,
    val travelDate: String,
    val travelMode: String,
    val preferences: String = "",
    val description: String = "",
    val isDemoTrip: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

