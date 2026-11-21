package com.deadzone.core.domain.builder

import com.deadzone.core.domain.model.*

/**
 * Deterministically constructs concise, natural-language Facts from manual trip entries.
 * No AI inference is used in this transformation (Hard Rule A).
 */
object FactBuilder {

    fun buildFactsFromTrip(trip: TripData): List<Fact> {
        val facts = mutableListOf<Fact>()
        val tripId = trip.tripId

        // 1. Transports (Bus, Bike Rental, Flights)
        trip.transports.forEachIndexed { index, t ->
            val id = "$tripId-transport-${index + 1}"
            val title = "${t.carrier} ${t.type}: ${t.fromLocation} to ${t.toLocation}"
            val textBuilder = StringBuilder()
            textBuilder.append("${t.carrier} ${t.type} from ${t.fromLocation} to ${t.toLocation}. ")
            textBuilder.append("Departs at ${t.departureTime}. ")
            t.arrivalTime?.let { textBuilder.append("Arrives at $it. ") }
            t.seatNumber?.let { textBuilder.append("Seat number $it. ") }
            t.bookingReference?.let { textBuilder.append("Booking reference #$it. ") }
            t.notes?.let { textBuilder.append("$it ") }

            facts.add(
                Fact(
                    id = id,
                    tripId = tripId,
                    kind = Fact.Kind.TICKET,
                    title = title,
                    text = textBuilder.toString().trim(),
                    source = Fact.Source.USER
                )
            )
        }

        // 2. Hotels / Camps / Lodges
        trip.hotels.forEachIndexed { index, h ->
            val id = "$tripId-hotel-${index + 1}"
            val title = "Hotel ${h.hotelName} at ${h.location}"
            val textBuilder = StringBuilder()
            textBuilder.append("Reservation at ${h.hotelName} located in ${h.location}. ")
            textBuilder.append("Check-in date is ${h.checkInDate}. ")
            textBuilder.append("Check-in time is ${h.checkInTime}. Check-out time is ${h.checkOutTime}. ")
            h.bookingReference?.let { textBuilder.append("Booking confirmation #$it. ") }
            h.mealPlan?.let { textBuilder.append("Meal plan: $it. ") }
            h.notes?.let { textBuilder.append("$it ") }

            facts.add(
                Fact(
                    id = id,
                    tripId = tripId,
                    kind = Fact.Kind.HOTEL,
                    title = title,
                    text = textBuilder.toString().trim(),
                    source = Fact.Source.USER
                )
            )
        }

        // 3. Daily Itinerary & Checkpoints
        trip.itineraryItems.forEachIndexed { index, item ->
            val id = "$tripId-itinerary-${index + 1}"
            val title = "Day ${item.dayNumber} (${item.date}): ${item.activity}"
            val textBuilder = StringBuilder()
            textBuilder.append("Day ${item.dayNumber} itinerary on ${item.date}: ${item.activity}. ")
            item.checkpoint?.let { textBuilder.append("Route checkpoint: $it. ") }
            item.notes?.let { textBuilder.append("$it ") }

            facts.add(
                Fact(
                    id = id,
                    tripId = tripId,
                    kind = Fact.Kind.ITINERARY,
                    title = title,
                    text = textBuilder.toString().trim(),
                    source = Fact.Source.USER
                )
            )
        }

        // 4. Official Emergency Contacts (Never fabricated; user/official sources only)
        trip.emergencyContacts.forEachIndexed { index, e ->
            val id = "$tripId-emergency-${index + 1}"
            val title = "Emergency Contact: ${e.name} (${e.roleOrPost})"
            val text = "${e.name} (${e.roleOrPost}) at ${e.locationHint}. Emergency Phone: ${e.phoneNumber}."

            facts.add(
                Fact(
                    id = id,
                    tripId = tripId,
                    kind = Fact.Kind.EMERGENCY,
                    title = title,
                    text = text,
                    source = Fact.Source.STATIC
                )
            )
        }

        return facts
    }
}
