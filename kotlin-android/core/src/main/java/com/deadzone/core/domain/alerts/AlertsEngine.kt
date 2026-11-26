package com.deadzone.core.domain.alerts

import com.deadzone.core.domain.model.TripData

data class ItineraryAlert(
    val severity: Severity,
    val title: String,
    val description: String
) {
    enum class Severity { CRITICAL, WARNING, INFO }
}

object AlertsEngine {

    fun analyzeItinerary(trip: TripData): List<ItineraryAlert> {
        val alerts = mutableListOf<ItineraryAlert>()

        // 1. Check for missing emergency contacts
        if (trip.emergencyContacts.isEmpty()) {
            alerts.add(
                ItineraryAlert(
                    severity = ItineraryAlert.Severity.CRITICAL,
                    title = "Missing Emergency Contacts",
                    description = "No local emergency contacts or medical helplines configured for ${trip.title}. Add police (112) or transit camp details."
                )
            )
        }

        // 2. Check for missing hotel bookings when multi-day
        if (trip.itineraryItems.size > 1 && trip.hotels.isEmpty()) {
            alerts.add(
                ItineraryAlert(
                    severity = ItineraryAlert.Severity.WARNING,
                    title = "Missing Hotel / Camp Reservation",
                    description = "Trip has ${trip.itineraryItems.size} days planned but 0 hotel or campsite reservations."
                )
            )
        }

        // 3. Check for transport arrival vs check-in date alignment
        trip.transports.firstOrNull()?.let { transport ->
            val firstHotel = trip.hotels.firstOrNull()
            if (firstHotel != null && transport.arrivalTime != null) {
                // If hotel checkin is after 14:00 and arrival is early morning
                if (transport.arrivalTime.contains("AM", ignoreCase = true) && firstHotel.checkInTime.startsWith("14")) {
                    alerts.add(
                        ItineraryAlert(
                            severity = ItineraryAlert.Severity.INFO,
                            title = "Early Arrival Notice",
                            description = "You arrive in ${transport.toLocation} in the morning (${transport.arrivalTime}) but check-in at ${firstHotel.hotelName} is at ${firstHotel.checkInTime}. Early luggage drop may be required."
                        )
                    )
                }
            }
        }

        return alerts
    }
}
