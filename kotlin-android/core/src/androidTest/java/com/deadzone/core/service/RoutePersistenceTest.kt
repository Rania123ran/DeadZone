package com.deadzone.core.service

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.deadzone.core.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RoutePersistenceTest {
    @Test
    fun persistedStopsAndRoadsAreIsolatedByTripAndExactOrder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val filename = "route-test-${UUID.randomUUID()}.db"
        fun openDatabase() = Room.databaseBuilder(context, AppDatabase::class.java, filename).build()

        suspend fun useRepository(block: suspend (RouteRepository) -> Unit) {
            val database = openDatabase()
            try {
                block(RouteRepository(database.routeDao()))
            } finally {
                database.close()
            }
        }

        val start = RoutePlace("Origin", RouteCoordinate(48.0, 2.0))
        val end = RoutePlace("Destination", RouteCoordinate(49.0, 3.0))
        val first = RoutePlace("First", RouteCoordinate(48.2, 2.2))
        val second = RoutePlace("Second", RouteCoordinate(48.4, 2.4))
        val original = RouteItinerary(start.name, listOf(first, second), end.name)
        val reordered = original.copy(stops = listOf(second, first))
        val route = SavedRoadRoute(
            listOf(start, first, second, end),
            listOf(start, first, second, end).zipWithNext { from, to ->
                RoadLeg(1000.0, listOf(from.coordinate, to.coordinate), durationSeconds = 120.0)
            }
        )

        try {
            runBlocking {
                useRepository { repository ->
                    repository.saveStops("trip-a", original.stops)
                    repository.saveStops("trip-b", listOf(first))
                    repository.saveRoute("trip-a", original, route)
                    repository.saveStops("trip-a", reordered.stops)
                }

                useRepository { repository ->
                    assertEquals(reordered.stops, repository.observeStops("trip-a").first())
                    assertEquals(listOf(first), repository.observeStops("trip-b").first())
                    assertEquals(route, repository.cachedRoute("trip-a", original))
                    assertNull(repository.cachedRoute("trip-a", reordered))
                    assertNull(repository.cachedRoute("trip-b", original))
                    repository.saveStops("trip-a", emptyList())
                    assertTrue(repository.stops("trip-a").isEmpty())
                    assertEquals(listOf(first), repository.stops("trip-b"))
                }
            }
        } finally {
            context.deleteDatabase(filename)
        }
    }
}
