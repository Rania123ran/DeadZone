package com.deadzone.core.service

import com.deadzone.core.domain.model.Fact
import com.deadzone.core.domain.model.FactCategory
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class RoadRoutingTest {
    private val origin = RoutePlace("Origin", RouteCoordinate(48.85, 2.35))
    private val first = RoutePlace("First stop", RouteCoordinate(49.0, 2.4))
    private val second = RoutePlace("Second stop", RouteCoordinate(49.1, 2.5))
    private val destination = RoutePlace("Destination", RouteCoordinate(49.2, 2.6))

    @Test
    fun itineraryUsesUserOrder() {
        val itinerary = RouteItinerary(origin.name, listOf(second, first), destination.name)
        assertEquals("Origin → Second stop → First stop → Destination", itinerary.label)
    }

    @Test
    fun parserUsesServiceGeometryAndOneLegPerStop() {
        val places = listOf(origin, first, second, destination)
        val leg = """{"distance":1234,"duration":90.5,"steps":[{"geometry":{"coordinates":[[2.35,48.85],[2.37,48.86]]}}]}"""
        val response = """{"code":"Ok","routes":[{"legs":[$leg,$leg,$leg]}]}"""
        val route = parseRoadRoute(response, places)
        assertEquals(places, route.places)
        assertEquals(3, route.legs.size)
        assertEquals(1234.0, route.legs.first().meters, 0.0)
        assertEquals(3702.0, route.totalDistanceMeters, 0.0)
        assertEquals(271.5, route.estimatedDurationSeconds!!, 0.0)
        assertNull(route.copy(legs = route.legs.mapIndexed { index, leg ->
            if (index == 0) leg.copy(durationSeconds = null) else leg
        }).estimatedDurationSeconds)
        assertEquals(RouteCoordinate(48.86, 2.37), route.legs.first().geometry.last())
    }

    @Test
    fun historicalCachedRouteDoesNotInventADuration() {
        val raw = """{"places":[{"name":"Origin","coordinate":{"latitude":48.85,"longitude":2.35}},
            {"name":"Destination","coordinate":{"latitude":49.2,"longitude":2.6}}],
            "legs":[{"meters":1534.0,"geometry":[{"latitude":48.85,"longitude":2.35},
            {"latitude":49.2,"longitude":2.6}]}]}"""
        val route = kotlinx.serialization.json.Json.decodeFromString<SavedRoadRoute>(raw)

        assertEquals(1534.0, route.totalDistanceMeters, 0.0)
        assertNull(route.estimatedDurationSeconds)
    }

    @Test
    fun unavailableRoadIsAnError() {
        assertThrows(IOException::class.java) {
            parseRoadRoute("""{"code":"NoRoute"}""", listOf(origin, destination))
        }
    }

    @Test
    fun invalidLocationsAndEmergencyInformationAreExcluded() {
        assertThrows(IllegalArgumentException::class.java) { RouteCoordinate(Double.NaN, 12.0) }
        assertThrows(IllegalArgumentException::class.java) { RouteCoordinate(35.0, 181.0) }
        assertThrows(IllegalArgumentException::class.java) { RoutePlace("", origin.coordinate) }
        assertThrows(IllegalArgumentException::class.java) {
            RoutePlace("National Emergency Helpline", origin.coordinate)
        }
        val medical = Fact("m", "trip", FactCategory.MEDICAL, "Clinic", latitude = 48.85, longitude = 2.35)
        assertEquals(origin.coordinate, medical.routeCoordinate())
        assertNull(medical.copy(category = FactCategory.EMERGENCY).routeCoordinate())
        assertNull(medical.copy(title = "National Emergency Helpline").routeCoordinate())
        assertNull(medical.copy(latitude = null).routeCoordinate())
    }
}
