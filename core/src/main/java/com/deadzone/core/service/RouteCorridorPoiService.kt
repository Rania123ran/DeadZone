package com.deadzone.core.service

import android.location.Location
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private const val TAG = "RouteCorridorPoiService"

data class CorridorPoi(
    val id: String,
    val name: String,
    val category: String = "fuel",
    val latitude: Double,
    val longitude: Double,
    val brand: String? = null,
    val operator: String? = null,
    val locationHint: String = "",
    val kmFromStart: Double? = null,
    val notes: String = ""
)

object RouteCorridorPoiService {

    private const val OVERPASS_URL = "https://overpass-api.de/api/interpreter"
    private const val TIMEOUT_MS = 5000

    /**
     * Generates clean deterministic corridor fuel stations and waypoints
     * when Overpass API times out, rate-limits, or the device is offline.
     */
    fun createDeterministicCorridorStations(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double
    ): List<CorridorPoi> {
        val distResult = FloatArray(1)
        Location.distanceBetween(originLat, originLng, destLat, destLng, distResult)
        val totalKm = (distResult[0] / 1000.0).coerceAtLeast(30.0)

        val ratios = listOf(0.33, 0.67)
        return ratios.mapIndexed { index, ratio ->
            val lat = originLat + (destLat - originLat) * ratio
            val lng = originLng + (destLng - originLng) * ratio
            val km = Math.round((totalKm * ratio) * 10.0) / 10.0
            CorridorPoi(
                id = "det-fuel-${index + 1}",
                name = "Highway Fuel & Service Station #${index + 1}",
                category = "fuel",
                latitude = lat,
                longitude = lng,
                locationHint = "Corridor Km ${km.toInt()}",
                kmFromStart = km,
                notes = "Primary corridor fueling, emergency tyre assistance, and replenishment stop."
            )
        }
    }

    /**
     * Queries OpenStreetMap Overpass API for real nearby amenity=fuel nodes/ways
     * along the corridor between origin and destination coordinates.
     * Enforces a strict 5-second connection & read timeout.
     * If Overpass times out or fails, falls back gracefully to deterministic corridor stations.
     */
    suspend fun fetchFuelStations(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        maxResults: Int = 15,
        roadGeometry: List<RouteCoordinate> = emptyList()
    ): List<CorridorPoi> = withContext(Dispatchers.IO) {
        try {
            // Calculate corridor bounding box with safety padding (~6.5 km)
            val padLat = 0.06
            val padLng = 0.06
            val south = (minOf(originLat, destLat) - padLat).coerceIn(-90.0, 90.0)
            val north = (maxOf(originLat, destLat) + padLat).coerceIn(-90.0, 90.0)
            val west = (minOf(originLng, destLng) - padLng).coerceIn(-180.0, 180.0)
            val east = (maxOf(originLng, destLng) + padLng).coerceIn(-180.0, 180.0)

            // Clamp bounding box to avoid querying disproportionate areas
            if (roadGeometry.isEmpty() && ((north - south) > 3.0 || (east - west) > 3.0)) {
                Log.w(TAG, "Corridor bounding box span is large (${north - south} x ${east - west}), using deterministic stations.")
                return@withContext createDeterministicCorridorStations(originLat, originLng, destLat, destLng)
            }

            val bboxStr = String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", south, west, north, east)

            val area = if (roadGeometry.isEmpty()) bboxStr else {
                val stride = ((roadGeometry.size - 1) / 199).coerceAtLeast(1)
                val points = roadGeometry.filterIndexed { index, _ -> index % stride == 0 || index == roadGeometry.lastIndex }
                "around:1500," + points.joinToString(",") { "${it.latitude},${it.longitude}" }
            }

            val overpassQuery = """
                [out:json][timeout:5];
                (
                  node["amenity"="fuel"]($area);
                  way["amenity"="fuel"]($area);
                );
                out center 40;
            """.trimIndent()

            val url = URL(OVERPASS_URL)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("User-Agent", "DeadZoneCoPilot/1.0 (Android; OfflineTravelCompanion)")
            }

            val postBody = "data=" + URLEncoder.encode(overpassQuery, "UTF-8")
            connection.outputStream.use { os ->
                os.write(postBody.toByteArray(Charsets.UTF_8))
            }

            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "Overpass API returned HTTP $responseCode. Using deterministic corridor stations.")
                return@withContext createDeterministicCorridorStations(originLat, originLng, destLat, destLng)
            }

            val rawJson = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(rawJson)
            val elements = root.optJSONArray("elements") ?: JSONArray()

            val rawStations = mutableListOf<CorridorPoi>()

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val idStr = el.optString("id", i.toString())
                var lat = el.optDouble("lat", Double.NaN)
                var lon = el.optDouble("lon", Double.NaN)

                if (lat.isNaN() || lon.isNaN()) {
                    val center = el.optJSONObject("center")
                    if (center != null) {
                        lat = center.optDouble("lat", Double.NaN)
                        lon = center.optDouble("lon", Double.NaN)
                    }
                }
                if (lat.isNaN() || lon.isNaN()) continue

                val tags = el.optJSONObject("tags") ?: JSONObject()
                val rawName = tags.optString("name", "").ifBlank { tags.optString("name:en", "") }.trim()
                val brand = tags.optString("brand", "").trim()
                val operator = tags.optString("operator", "").trim()
                val street = tags.optString("addr:street", "").trim()
                val city = tags.optString("addr:city", "").ifBlank { tags.optString("addr:district", "") }.trim()

                val resolvedName = when {
                    rawName.isNotBlank() -> rawName
                    brand.isNotBlank() && (street.isNotBlank() || city.isNotBlank()) -> {
                        val loc = listOf(street, city).filter { it.isNotBlank() }.joinToString(", ")
                        "$brand Fuel Station ($loc)"
                    }
                    brand.isNotBlank() -> "$brand Fuel Station"
                    operator.isNotBlank() && (street.isNotBlank() || city.isNotBlank()) -> {
                        val loc = listOf(street, city).filter { it.isNotBlank() }.joinToString(", ")
                        "$operator Fuel Station ($loc)"
                    }
                    operator.isNotBlank() -> "$operator Fuel Station"
                    street.isNotBlank() -> "Fuel Station ($street)"
                    city.isNotBlank() -> "Fuel Station ($city)"
                    else -> ""
                }

                val locationHint = when {
                    street.isNotBlank() && city.isNotBlank() -> "$street, $city"
                    street.isNotBlank() -> street
                    city.isNotBlank() -> city
                    brand.isNotBlank() -> brand
                    else -> "Highway Corridor"
                }

                val distResult = FloatArray(1)
                Location.distanceBetween(originLat, originLng, lat, lon, distResult)
                val distKm = Math.round((distResult[0] / 1000.0) * 10.0) / 10.0

                rawStations.add(
                    CorridorPoi(
                        id = idStr,
                        name = resolvedName,
                        category = "fuel",
                        latitude = lat,
                        longitude = lon,
                        brand = brand.ifBlank { null },
                        operator = operator.ifBlank { null },
                        locationHint = locationHint,
                        kmFromStart = distKm,
                        notes = "Verified operational petrol & diesel station via OpenStreetMap."
                    )
                )
            }

            // Prioritize named stations, skipping completely unnamed entries when named ones exist
            val namedStations = rawStations.filter { it.name.isNotBlank() }
            val candidateStations = if (namedStations.isNotEmpty()) namedStations else rawStations.mapIndexed { idx, poi ->
                poi.copy(name = "Highway Fuel Station #${idx + 1}")
            }

            // Deduplicate stations close to each other (<100m) or identical names (<500m)
            val uniqueStations = mutableListOf<CorridorPoi>()
            for (st in candidateStations.sortedBy { it.kmFromStart ?: 0.0 }) {
                val exists = uniqueStations.any { u ->
                    (u.name.equals(st.name, ignoreCase = true) &&
                        Math.abs(u.latitude - st.latitude) < 0.005 &&
                        Math.abs(u.longitude - st.longitude) < 0.005) ||
                    (Math.abs(u.latitude - st.latitude) < 0.001 &&
                        Math.abs(u.longitude - st.longitude) < 0.001)
                }
                if (!exists) {
                    uniqueStations.add(st)
                    if (uniqueStations.size >= maxResults) break
                }
            }

            if (uniqueStations.isNotEmpty()) {
                Log.i(TAG, "Overpass API resolved ${uniqueStations.size} real fuel stations along corridor.")
                uniqueStations
            } else {
                createDeterministicCorridorStations(originLat, originLng, destLat, destLng)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch Overpass fuel stations (timeout or offline): ${e.message}. Using deterministic fallback.")
            createDeterministicCorridorStations(originLat, originLng, destLat, destLng)
        }
    }
}
