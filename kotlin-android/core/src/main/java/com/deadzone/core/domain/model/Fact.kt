package com.deadzone.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class FactCategory {
    TRANSPORT,
    ACCOMMODATION,
    ROUTE_WAYPOINT,
    FUEL,
    MEDICAL,
    ATM_SERVICES,
    PERMITS,
    EMERGENCY,
    WEATHER_PREP,
    FAQ
}

@Serializable
enum class SignalClassification {
    ONLINE,
    WEAK_ESTIMATED,
    DEAD_ZONE_ESTIMATED,
    UNKNOWN
}

@Serializable
enum class FactSourceType {
    USER_CONFIRMED,
    AI_ROUTE_RESEARCH,
    OFFICIAL_STATIC
}

@Serializable
data class Fact(
    val id: String,
    val tripId: String,
    val category: FactCategory = FactCategory.ROUTE_WAYPOINT,
    val title: String,
    val description: String = "",
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKm: Double? = null,
    val connectivityZone: SignalClassification = SignalClassification.UNKNOWN,
    val sourceType: FactSourceType = FactSourceType.OFFICIAL_STATIC,
    val sourceLabel: String? = null,
    val lastVerifiedAt: Long = System.currentTimeMillis(),
    val isVerifiedBooking: Boolean = false,

    // Backward compatibility bridges
    val kind: Kind = when (category) {
        FactCategory.TRANSPORT -> Kind.TICKET
        FactCategory.ACCOMMODATION -> Kind.HOTEL
        FactCategory.ROUTE_WAYPOINT -> Kind.ITINERARY
        FactCategory.EMERGENCY -> Kind.EMERGENCY
        else -> Kind.PACK
    },
    val text: String = description.ifEmpty { title },
    val source: Source = when (sourceType) {
        FactSourceType.USER_CONFIRMED -> Source.USER
        FactSourceType.AI_ROUTE_RESEARCH -> Source.CLOUD
        FactSourceType.OFFICIAL_STATIC -> Source.STATIC
    },
    val retrievedAt: Long? = lastVerifiedAt,
    val updatedAt: Long = lastVerifiedAt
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
