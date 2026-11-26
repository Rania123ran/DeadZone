package com.deadzone.core.service

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest

data class RouteRequest(val itinerary: RouteItinerary, val canRoute: Boolean, val retry: Int)

sealed interface RouteLoadState {
    val itinerary: RouteItinerary

    data class Loading(override val itinerary: RouteItinerary) : RouteLoadState
    data class Ready(override val itinerary: RouteItinerary, val route: SavedRoadRoute) : RouteLoadState
    data class Error(override val itinerary: RouteItinerary, val message: String) : RouteLoadState
}

@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<RouteRequest?>.calculateRoutes(
    readCache: suspend (RouteItinerary) -> SavedRoadRoute?,
    calculate: suspend (RouteItinerary) -> SavedRoadRoute,
    writeCache: suspend (RouteItinerary, SavedRoadRoute) -> Unit
): Flow<RouteLoadState> = distinctUntilChanged().transformLatest { request ->
    if (request == null) return@transformLatest
    val itinerary = request.itinerary
    emit(RouteLoadState.Loading(itinerary))
    try {
        val cached = readCache(itinerary)
        when {
            cached != null -> emit(RouteLoadState.Ready(itinerary, cached))
            itinerary.origin.isBlank() || itinerary.destination.isBlank() ->
                emit(RouteLoadState.Error(itinerary, "This trip needs an origin and destination."))
            !request.canRoute -> emit(RouteLoadState.Error(
                itinerary, "Connect to calculate a driving route for this stop order. No saved route is available."
            ))
            else -> {
                delay(300)
                val route = calculate(itinerary)
                writeCache(itinerary, route)
                emit(RouteLoadState.Ready(itinerary, route))
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        emit(RouteLoadState.Error(itinerary, "Driving route unavailable. ${failure.message.orEmpty()}"))
    }
}
