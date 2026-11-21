package com.deadzone.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class TripData(
    val tripId: String,
    val title: String,
    val transports: List<TransportEntry> = emptyList(),
    val hotels: List<HotelEntry> = emptyList(),
    val itineraryItems: List<ItineraryEntry> = emptyList(),
    val emergencyContacts: List<EmergencyContactEntry> = emptyList()
)

@Serializable
data class TransportEntry(
    val carrier: String,
    val type: String, // e.g. Bus, Bike Rental, Flight
    val fromLocation: String,
    val toLocation: String,
    val departureTime: String,
    val arrivalTime: String? = null,
    val seatNumber: String? = null,
    val bookingReference: String? = null,
    val notes: String? = null
)

@Serializable
data class HotelEntry(
    val hotelName: String,
    val location: String,
    val checkInDate: String,
    val checkInTime: String = "14:00",
    val checkOutTime: String = "10:00",
    val bookingReference: String? = null,
    val mealPlan: String? = null,
    val notes: String? = null
)

@Serializable
data class ItineraryEntry(
    val dayNumber: Int,
    val date: String,
    val activity: String,
    val checkpoint: String? = null,
    val notes: String? = null
)

@Serializable
data class EmergencyContactEntry(
    val name: String,
    val roleOrPost: String, // e.g. Army Medical Camp, Police, Disaster Helpline
    val phoneNumber: String,
    val locationHint: String
)

@Serializable
data class PackItem(
    val category: String, // fuel, atm, medical, permits, weather, checkpoints, emergency
    val name: String,
    val locationHint: String,
    val kmFromStart: Double? = null,
    val notes: String,
    val sourceUrl: String? = null,
    val retrievedAt: Long = System.currentTimeMillis()
)
