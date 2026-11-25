package com.deadzone.core.service

import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class RouteCalculationTest {
    private val manali = RoutePlace("Manali", RouteCoordinate(32.24, 77.19))
    private val keylong = RoutePlace("Keylong", RouteCoordinate(32.57, 77.03))
    private val jispa = RoutePlace("Jispa", RouteCoordinate(32.64, 77.18))
    private val leh = RoutePlace("Leh", RouteCoordinate(34.16, 77.58))
    private val original = RouteItinerary(manali.name, emptyList(), leh.name)
    private val complete = original.copy(stops = listOf(keylong, jispa))
    private val reordered = complete.copy(stops = listOf(jispa, keylong))

    @Test
    fun rapidAdditionsAndDuplicatesOnlyCalculateFinalOrder() = runTest {
        val requests = MutableSharedFlow<RouteRequest?>()
        val calls = mutableListOf<RouteItinerary>()
        val states = mutableListOf<RouteLoadState>()
        backgroundScope.launch {
            requests.calculateRoutes({ null }, { calls.add(it); road(it) }, { _, _ -> }).toList(states)
        }
        runCurrent()
        requests.emit(RouteRequest(original, true, 0))
        advanceTimeBy(100)
        requests.emit(RouteRequest(original.copy(stops = listOf(keylong)), true, 0))
        advanceTimeBy(100)
        requests.emit(RouteRequest(complete, true, 0))
        requests.emit(RouteRequest(complete, true, 0))
        advanceTimeBy(301)
        runCurrent()
        assertEquals(listOf(complete), calls)
        assertEquals(RouteLoadState.Ready(complete, road(complete)), states.last())
    }

    @Test
    fun reorderingCancelsInFlightRequestAndOnlyPersistsNewRoute() = runTest {
        val requests = MutableSharedFlow<RouteRequest?>()
        val saved = mutableListOf<RouteItinerary>()
        val states = mutableListOf<RouteLoadState>()
        var cancelled = false
        backgroundScope.launch {
            requests.calculateRoutes(
                { null },
                {
                    if (it == complete) {
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled = true
                        }
                    }
                    road(it)
                },
                { plan, _ -> saved.add(plan) }
            ).toList(states)
        }
        runCurrent()
        requests.emit(RouteRequest(complete, true, 0))
        advanceTimeBy(301)
        requests.emit(null)
        requests.emit(RouteRequest(reordered, true, 0))
        advanceTimeBy(301)
        runCurrent()
        assertTrue(cancelled)
        assertEquals(listOf(reordered), saved)
        assertEquals(RouteLoadState.Ready(reordered, road(reordered)), states.last())
    }

    @Test
    fun routingFailureIsVisibleAndRetryCanSucceed() = runTest {
        val requests = MutableSharedFlow<RouteRequest?>()
        val states = mutableListOf<RouteLoadState>()
        var attempts = 0
        backgroundScope.launch {
            requests.calculateRoutes(
                { null }, { if (++attempts == 1) throw IOException("No road") else road(it) }, { _, _ -> }
            ).toList(states)
        }
        runCurrent()
        requests.emit(RouteRequest(complete, true, 0))
        advanceTimeBy(301)
        runCurrent()
        assertEquals(RouteLoadState.Error(complete, "Driving route unavailable. No road"), states.last())
        requests.emit(RouteRequest(complete, true, 1))
        advanceTimeBy(301)
        runCurrent()
        assertEquals(RouteLoadState.Ready(complete, road(complete)), states.last())
    }

    private fun road(itinerary: RouteItinerary): SavedRoadRoute {
        val places = listOf(manali) + itinerary.stops + leh
        return SavedRoadRoute(places, places.zipWithNext { from, to ->
            RoadLeg(1_000.0, listOf(from.coordinate, to.coordinate))
        })
    }
}
