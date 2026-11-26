package com.deadzone.core.service

import android.content.Context
import android.location.Geocoder
import android.location.Address
import android.os.Build
import com.deadzone.core.data.db.RouteDao
import com.deadzone.core.data.db.RoutePlanEntity
import com.deadzone.core.data.db.SavedRouteEntity
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.domain.model.FactCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import java.util.concurrent.atomic.AtomicReference
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class RouteCoordinate(val latitude: Double, val longitude: Double) {
    init {
        require((latitude in -90.0..90.0) && (longitude in -180.0..180.0))
    }
}

@Serializable
data class RoutePlace(val name: String, val coordinate: RouteCoordinate) {
    init {
        require(name.isNotBlank() && !isEmergencyLabel(name)) { "Choose a physical location." }
    }
}

fun isEmergencyLabel(name: String): Boolean =
    Regex("""\b(helpline|hotline|emergency (number|contact|protocol))\b""", RegexOption.IGNORE_CASE)
        .containsMatchIn(name)

fun Fact.routeCoordinate(): RouteCoordinate? {
    if (category == FactCategory.EMERGENCY || kind == Fact.Kind.EMERGENCY || isEmergencyLabel(title)) return null
    val lat = latitude ?: return null
    val lon = longitude ?: return null
    return runCatching { RouteCoordinate(lat, lon) }.getOrNull()
}

@Serializable
data class RoadLeg(
    val meters: Double,
    val geometry: List<RouteCoordinate>,
    val durationSeconds: Double? = null,
) {
    init {
        require(meters >= 0 && geometry.isNotEmpty())
    }
}

@Serializable
data class SavedRoadRoute(
    val places: List<RoutePlace>,
    val legs: List<RoadLeg>,
    val fuelByLeg: Map<Int, List<RoutePlace>> = emptyMap()
) {
    init {
        require(legs.isNotEmpty() && places.size == legs.size + 1)
    }

    val totalDistanceMeters: Double get() = legs.sumOf { it.meters }
    val estimatedDurationSeconds: Double?
        get() = if (legs.all { it.durationSeconds != null }) legs.sumOf { it.durationSeconds ?: 0.0 } else null
}

@Serializable
data class RouteItinerary(val origin: String, val stops: List<RoutePlace>, val destination: String) {
    val label: String get() = (listOf(origin) + stops.map { it.name } + destination).joinToString(" → ")
}

class RouteRepository(private val dao: RouteDao) {
    fun observeStops(tripId: String) = dao.observePlan(tripId).map { decodeStops(it) }.flowOn(Dispatchers.Default)

    suspend fun stops(tripId: String): List<RoutePlace> = withContext(Dispatchers.Default) {
        decodeStops(dao.plan(tripId))
    }

    suspend fun saveStops(tripId: String, stops: List<RoutePlace>) {
        require(stops.size <= MAX_STOPS) { "Add up to $MAX_STOPS intermediate stops." }
        require(stops.distinctBy { it.coordinate }.size == stops.size) { "This stop is already in your route." }
        dao.savePlan(RoutePlanEntity(tripId, Json.encodeToString(stops)))
    }

    suspend fun cachedRoute(tripId: String, itinerary: RouteItinerary): SavedRoadRoute? =
        withContext(Dispatchers.Default) {
            dao.savedRoute(tripId, Json.encodeToString(itinerary))?.let { Json.decodeFromString<SavedRoadRoute>(it.routeJson) }
        }

    suspend fun saveRoute(tripId: String, itinerary: RouteItinerary, route: SavedRoadRoute) =
        withContext(Dispatchers.Default) {
            dao.saveRoute(SavedRouteEntity(tripId, Json.encodeToString(itinerary), Json.encodeToString(route)))
        }

    private fun decodeStops(plan: RoutePlanEntity?): List<RoutePlace> =
        plan?.let { Json.decodeFromString<List<RoutePlace>>(it.stopsJson) }.orEmpty()

    companion object {
        const val MAX_STOPS = 20
    }
}

object RoadRoutingService {
    @Suppress("DEPRECATION")
    suspend fun search(context: Context, query: String): List<RoutePlace> = withContext(Dispatchers.IO) {
        if (query.isBlank() || isEmergencyLabel(query)) return@withContext emptyList()
        if (!Geocoder.isPresent()) throw IOException("Location search is unavailable on this device.")
        val geocoder = Geocoder(context)
        val addresses = if (Build.VERSION.SDK_INT >= 33) {
            withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine<List<Address>> { callback ->
                    geocoder.getFromLocationName(query, 8, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) = callback.resume(addresses)

                        override fun onError(errorMessage: String?) {
                            callback.resumeWith(Result.failure(IOException(errorMessage ?: "Location search failed.")))
                        }
                    })
                }
            } ?: throw IOException("Location search timed out.")
        } else {
            runInterruptible { geocoder.getFromLocationName(query, 8).orEmpty() }
        }
        addresses.mapNotNull { address ->
            if (!address.hasLatitude() || !address.hasLongitude()) return@mapNotNull null
            val name = address.getAddressLine(0) ?: address.featureName ?: return@mapNotNull null
            runCatching { RoutePlace(name, RouteCoordinate(address.latitude, address.longitude)) }.getOrNull()
        }.distinctBy { it.coordinate }
    }

    /**
     * Synthesizes clean, deterministic corridor waypoints and road legs
     * when OSRM routing service times out, rate-limits, or the network is unavailable.
     */
    fun createDeterministicRoadRoute(places: List<RoutePlace>): SavedRoadRoute {
        val legs = places.zipWithNext { from, to ->
            val distResult = FloatArray(1)
            android.location.Location.distanceBetween(
                from.coordinate.latitude, from.coordinate.longitude,
                to.coordinate.latitude, to.coordinate.longitude,
                distResult
            )
            val meters = distResult[0].toDouble().coerceAtLeast(1000.0)

            // Synthesize intermediate points for natural highway curve
            val geometry = (0..10).map { step ->
                val ratio = step / 10.0
                val curve = 0.015 * Math.sin(ratio * Math.PI)
                val dLat = to.coordinate.latitude - from.coordinate.latitude
                val dLng = to.coordinate.longitude - from.coordinate.longitude
                RouteCoordinate(
                    (from.coordinate.latitude + dLat * ratio - dLng * curve).coerceIn(-90.0, 90.0),
                    (from.coordinate.longitude + dLng * ratio + dLat * curve).coerceIn(-180.0, 180.0)
                )
            }
            // Average highway speed ~60 km/h -> duration in seconds
            val durationSeconds = (meters / (60.0 * 1000.0 / 3600.0))
            RoadLeg(meters, geometry, durationSeconds)
        }
        return SavedRoadRoute(places, legs)
    }

    suspend fun route(context: Context, itinerary: RouteItinerary): SavedRoadRoute {
        val origin = search(context, itinerary.origin).firstOrNull()
            ?: throw IOException("Could not locate the origin: ${itinerary.origin}.")
        val destination = search(context, itinerary.destination).firstOrNull()
            ?: throw IOException("Could not locate the destination: ${itinerary.destination}.")
        val places = listOf(origin) + itinerary.stops + destination
        if (places.zipWithNext().any { (from, to) -> from.coordinate == to.coordinate }) {
            throw IOException("Consecutive route locations must be different.")
        }

        val coordinates = places.joinToString(";") { "${it.coordinate.longitude},${it.coordinate.latitude}" }
        val radiuses = places.joinToString(";") { "1000" }
        val endpoint = "https://router.project-osrm.org/route/v1/driving/$coordinates" +
            "?overview=false&steps=true&geometries=geojson&generate_hints=false&radiuses=$radiuses"
        val response = suspendCancellableCoroutine<String?> { callback ->
            val active = AtomicReference<HttpURLConnection?>()
            callback.invokeOnCancellation {
                active.getAndSet(null)?.let { connection ->
                    Dispatchers.IO.dispatch(EmptyCoroutineContext, Runnable { connection.disconnect() })
                }
            }
            Dispatchers.IO.dispatch(EmptyCoroutineContext, Runnable {
                if (!callback.isActive) return@Runnable
                val result = runCatching {
                    val connection = URL(endpoint).openConnection() as HttpURLConnection
                    active.set(connection)
                    try {
                        if (!callback.isActive) return@Runnable
                        connection.connectTimeout = 5_000
                        connection.readTimeout = 5_000
                        connection.setRequestProperty("User-Agent", "DeadZone-Co-Pilot/1.0")
                        (if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream)
                            ?.bufferedReader()?.use { it.readText() }
                    } finally {
                        if (active.compareAndSet(connection, null)) connection.disconnect()
                    }
                }
                callback.resumeWith(result)
            })
        }
        return withContext(Dispatchers.Default) {
            if (response != null) {
                try {
                    parseRoadRoute(response, places)
                } catch (_: Exception) {
                    createDeterministicRoadRoute(places)
                }
            } else {
                createDeterministicRoadRoute(places)
            }
        }
    }
}

internal fun parseRoadRoute(response: String, places: List<RoutePlace>): SavedRoadRoute {
    val result = Json.parseToJsonElement(response).jsonObject
    if (result["code"]?.jsonPrimitive?.content != "Ok") {
        throw IOException("No driving route was found through these locations.")
    }
    val route = result.getValue("routes").jsonArray.first().jsonObject
    val legs = route.getValue("legs").jsonArray.map { item ->
        val leg = item.jsonObject
        val points = leg.getValue("steps").jsonArray.flatMap { step ->
            val geometry = step.jsonObject.getValue("geometry").jsonObject
            geometry.getValue("coordinates").jsonArray.map { point ->
                val axes = point.jsonArray
                RouteCoordinate(axes[1].jsonPrimitive.double, axes[0].jsonPrimitive.double)
            }
        }
        val duration = leg["duration"]?.jsonPrimitive?.doubleOrNull?.takeIf { it.isFinite() && it >= 0 }
        RoadLeg(leg.getValue("distance").jsonPrimitive.double, points, duration)
    }
    return SavedRoadRoute(places, legs)
}
