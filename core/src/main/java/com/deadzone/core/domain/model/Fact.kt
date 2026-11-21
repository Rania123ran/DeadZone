package com.deadzone.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Fact(
    val id: String,
    val tripId: String,
    val kind: Kind,
    val title: String,
    val text: String,
    val source: Source,
    val retrievedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    @Serializable
    enum class Kind {
        TICKET,
        HOTEL,
        TRANSIT,
        ITINERARY,
        PACK,
        EMERGENCY
    }

    @Serializable
    enum class Source {
        USER,
        CLOUD,
        STATIC
    }
}
