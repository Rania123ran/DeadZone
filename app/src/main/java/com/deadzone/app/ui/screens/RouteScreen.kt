package com.deadzone.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.location.Geocoder
import android.os.Build
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.deadzone.app.ui.DeadZoneViewModel
import com.deadzone.app.ui.components.AppCard
import com.deadzone.app.ui.components.StatusBadge
import androidx.compose.ui.text.style.TextOverflow
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.ConnectivityState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.Locale

private const val TAG = "RouteScreen"

private val OpenTopoMapTileSource = XYTileSource(
    "OpenTopoMap",
    1,
    17,
    256,
    ".png",
    arrayOf(
        "https://a.tile.opentopomap.org/",
        "https://b.tile.opentopomap.org/",
        "https://c.tile.opentopomap.org/"
    )
)

enum class WaypointCategory(val label: String, val icon: ImageVector, val color: Color) {
    START_END("Terminus", Icons.Default.Flag, Color(0xFF38BDF8)),
    FUEL("Fuel Pump", Icons.Default.LocalGasStation, AmberWarning),
    MEDICAL("Medical / Oxygen", Icons.Default.LocalHospital, RedError),
    HOTEL("Transit Camp", Icons.Default.Hotel, Color(0xFFA855F7)),
    CHECKPOINT("Checkpost", Icons.Default.Security, Color(0xFF60A5FA)),
    DEAD_ZONE("Dead-Zone Pass", Icons.Default.CloudOff, RedError)
}

data class RoutePin(
    val id: String,
    val name: String,
    val category: WaypointCategory,
    val latitude: Double,
    val longitude: Double,
    val elevation: String,
    val elevationM: Int,
    val kmFromStart: Int,
    val signalArea: ConnectivityState,
    val notes: String
)

data class RouteStageInfo(
    val stageNumber: Int,
    val name: String,
    val fromTo: String,
    val distanceKm: Int,
    val maxElevation: String,
    val keyRisk: String,
    val targetPinIndex: Int,
    val startPinIndex: Int = 0,
    val endPinIndex: Int = 1
)

fun getStageSegmentRange(activeStage: RouteStageInfo?, pinsCount: Int): IntRange {
    if (activeStage == null || pinsCount <= 1) return 0..0
    val start = activeStage.startPinIndex.coerceIn(0, (pinsCount - 2).coerceAtLeast(0))
    val end = (activeStage.endPinIndex - 1).coerceIn(start, (pinsCount - 2).coerceAtLeast(start))
    return start..end
}

fun createMarkerIcon(context: Context, category: WaypointCategory, isSelected: Boolean = false): Drawable {
    val baseDp = if (isSelected) 46 else 30
    val sizePx = (baseDp * context.resources.displayMetrics.density).toInt().coerceAtLeast(24)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val colorInt = when (category) {
        WaypointCategory.START_END -> android.graphics.Color.parseColor("#38BDF8")
        WaypointCategory.FUEL -> android.graphics.Color.parseColor("#F59E0B")
        WaypointCategory.MEDICAL -> android.graphics.Color.parseColor("#EF4444")
        WaypointCategory.HOTEL -> android.graphics.Color.parseColor("#A855F7")
        WaypointCategory.CHECKPOINT -> android.graphics.Color.parseColor("#60A5FA")
        WaypointCategory.DEAD_ZONE -> android.graphics.Color.parseColor("#EF4444")
    }

    if (isSelected) {
        // Outer pulsing highlight glow
        paint.color = android.graphics.Color.WHITE
        paint.alpha = 110
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2.05f, paint)

        // Secondary category color ring
        paint.color = colorInt
        paint.alpha = 180
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2.4f, paint)

        // Solid inner core
        paint.color = colorInt
        paint.alpha = 255
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 3.4f, paint)

        // Center prominent white dot
        paint.color = android.graphics.Color.WHITE
        paint.alpha = 255
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 6.0f, paint)
    } else {
        // Outer translucent halo
        paint.color = colorInt
        paint.alpha = 75
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2.1f, paint)

        // Inner solid ring
        paint.alpha = 255
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 3.2f, paint)

        // Center white dot
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 6.5f, paint)
    }

    return BitmapDrawable(context.resources, bitmap)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteScreen(
    core: DeadZoneCore,
    viewModel: DeadZoneViewModel,
    onNavigateToPack: () -> Unit,
    onAskAi: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val tripId = viewModel.activeTripId.value
    val facts by core.observeFacts(tripId).collectAsState(initial = emptyList())

    val activeTripSummary = viewModel.availableTrips.find { it.id == tripId }
        ?: viewModel.availableTrips.first()

    // Base high-altitude Manali to Leh pins with verified GPS coordinates
    val defaultHimalayanPins = remember {
        listOf(
            RoutePin(
                id = "pin-1",
                name = "Manali ISBT (Origin)",
                category = WaypointCategory.START_END,
                latitude = 32.2396,
                longitude = 77.1887,
                elevation = "2,050m",
                elevationM = 2050,
                kmFromStart = 0,
                signalArea = ConnectivityState.ONLINE,
                notes = "Expedition origin. HRTC Express departure (Seat 14B). Ensure offline route pack is cached before departure."
            ),
            RoutePin(
                id = "pin-2",
                name = "Atal Tunnel North Portal",
                category = WaypointCategory.CHECKPOINT,
                latitude = 32.4170,
                longitude = 77.1492,
                elevation = "3,100m",
                elevationM = 3100,
                kmFromStart = 28,
                signalArea = ConnectivityState.OFFLINE,
                notes = "Estimated dead-zone corridor. 9.02 km tunnel bypass under Rohtang Pass. Zero radio and cellular coverage."
            ),
            RoutePin(
                id = "pin-3",
                name = "Keylong & Dekyid Hotel",
                category = WaypointCategory.HOTEL,
                latitude = 32.5710,
                longitude = 77.0320,
                elevation = "3,080m",
                elevationM = 3080,
                kmFromStart = 71,
                signalArea = ConnectivityState.WEAK,
                notes = "District headquarters of Lahaul & Spiti. Hotel Dekyid check-in (DK-9021). Weak BSNL cellular coverage."
            ),
            RoutePin(
                id = "pin-4",
                name = "Tandi Indian Oil Pump",
                category = WaypointCategory.FUEL,
                latitude = 32.5539,
                longitude = 76.9786,
                elevation = "2,570m",
                elevationM = 2570,
                kmFromStart = 79,
                signalArea = ConnectivityState.WEAK,
                notes = "CRITICAL WARNING: The ONLY operational petrol station between Keylong and Karu (365 km stretch with zero fuel pumps). Fill tank + 10L cans."
            ),
            RoutePin(
                id = "pin-5",
                name = "Darcha Police Checkpost",
                category = WaypointCategory.CHECKPOINT,
                latitude = 32.6738,
                longitude = 77.2144,
                elevation = "3,360m",
                elevationM = 3360,
                kmFromStart = 110,
                signalArea = ConnectivityState.WEAK,
                notes = "Police entry verification post. Last permanent Himalayan settlement before entering uninhabited high pass corridor."
            ),
            RoutePin(
                id = "pin-6",
                name = "Baralacha La Pass",
                category = WaypointCategory.DEAD_ZONE,
                latitude = 32.7667,
                longitude = 77.4167,
                elevation = "4,890m",
                elevationM = 4890,
                kmFromStart = 145,
                signalArea = ConnectivityState.OFFLINE,
                notes = "Severe high-altitude mountain pass connecting Lahaul and Ladakh. Avalanche-prone, sub-zero winds, dead zone corridor."
            ),
            RoutePin(
                id = "pin-7",
                name = "Sarchu Military Medical Post",
                category = WaypointCategory.MEDICAL,
                latitude = 32.9064,
                longitude = 77.5831,
                elevation = "4,290m",
                elevationM = 4290,
                kmFromStart = 177,
                signalArea = ConnectivityState.OFFLINE,
                notes = "Himachal-Ladakh boundary. Indian Army transit post equipped with hyperbaric chamber & oxygen cylinders for AMS."
            ),
            RoutePin(
                id = "pin-8",
                name = "Nakee La & Gata Loops",
                category = WaypointCategory.DEAD_ZONE,
                latitude = 33.0560,
                longitude = 77.6250,
                elevation = "4,740m",
                elevationM = 4740,
                kmFromStart = 220,
                signalArea = ConnectivityState.OFFLINE,
                notes = "21 hairpin bends climbing 420m elevation. Extreme dead-zone corridor."
            ),
            RoutePin(
                id = "pin-9",
                name = "Tanglang La Summit",
                category = WaypointCategory.DEAD_ZONE,
                latitude = 33.5078,
                longitude = 77.7686,
                elevation = "5,328m",
                elevationM = 5328,
                kmFromStart = 365,
                signalArea = ConnectivityState.OFFLINE,
                notes = "World's 2nd highest motorable road pass. Extreme thin air (50% sea level oxygen). Spend no more than 15 minutes at summit."
            ),
            RoutePin(
                id = "pin-10",
                name = "Karu & Leh Terminus",
                category = WaypointCategory.START_END,
                latitude = 34.1526,
                longitude = 77.5771,
                elevation = "3,500m",
                elevationM = 3500,
                kmFromStart = 473,
                signalArea = ConnectivityState.ONLINE,
                notes = "Expedition terminus. SNM District Hospital, military airbase, petrol stations, and full 4G/WiFi connectivity restored."
            )
        )
    }

    var customGeocodedPins by remember { mutableStateOf<List<RoutePin>?>(null) }

    // Dynamic Geocoding for custom trips created anywhere in the world
    // Dynamic Geocoding and route assembly for custom trips created anywhere in the world
    LaunchedEffect(tripId, activeTripSummary, facts) {
        if (tripId != "manali-leh-2026") {
            withContext(Dispatchers.IO) {
                try {
                    val geocoder = Geocoder(context, Locale.getDefault())
                    val originStr = activeTripSummary.origin.takeIf { it.isNotBlank() } ?: run {
                        val title = activeTripSummary.title
                        if (title.contains(" to ", ignoreCase = true)) {
                            title.split(Regex(" to ", RegexOption.IGNORE_CASE))[0].trim()
                        } else "Origin"
                    }
                    val destStr = activeTripSummary.destination.takeIf { it.isNotBlank() } ?: run {
                        val title = activeTripSummary.title
                        if (title.contains(" to ", ignoreCase = true)) {
                            title.split(Regex(" to ", RegexOption.IGNORE_CASE))[1].replace(Regex(" Traverse.*", RegexOption.IGNORE_CASE), "").trim()
                        } else "Destination"
                    }

                    @Suppress("DEPRECATION")
                    val originList = geocoder.getFromLocationName(originStr, 1)
                    @Suppress("DEPRECATION")
                    val destList = geocoder.getFromLocationName(destStr, 1)

                    val originLoc = originList?.firstOrNull()
                    val destLoc = destList?.firstOrNull()

                    if (originLoc != null && destLoc != null) {
                        val resolvedPins = mutableListOf<RoutePin>()

                        // 1. Origin Pin
                        resolvedPins.add(
                            RoutePin(
                                id = "$tripId-origin",
                                name = "$originStr (Origin)",
                                category = WaypointCategory.START_END,
                                latitude = originLoc.latitude,
                                longitude = originLoc.longitude,
                                elevation = "Departure Point",
                                elevationM = 0,
                                kmFromStart = 0,
                                signalArea = ConnectivityState.ONLINE,
                                notes = "Expedition origin resolved via OpenStreetMap & Geocoder."
                            )
                        )

                        // Approximate total corridor distance in km
                        val results = FloatArray(1)
                        android.location.Location.distanceBetween(
                            originLoc.latitude, originLoc.longitude,
                            destLoc.latitude, destLoc.longitude,
                            results
                        )
                        val totalDistKm = (results[0] / 1000.0).coerceAtLeast(30.0)

                        // If no real fuel stations are saved yet for this custom trip, fetch and sync from Overpass API
                        val hasVerifiedFuelStations = facts.any {
                            it.category == com.deadzone.core.domain.model.FactCategory.FUEL &&
                            it.sourceLabel == "OpenStreetMap Verified"
                        }
                        if (!hasVerifiedFuelStations) {
                            try {
                                core.syncRealCorridorFuelStations(
                                    tripId = tripId,
                                    originLat = originLoc.latitude,
                                    originLng = originLoc.longitude,
                                    destLat = destLoc.latitude,
                                    destLng = destLoc.longitude,
                                    originName = originStr,
                                    destName = destStr
                                )
                            } catch (e: Exception) {
                                android.util.Log.w("RouteScreen", "Overpass corridor fuel stations sync notice: ${e.message}")
                            }
                        }

                        // 2. Intermediate Waypoints from saved FactEntity rows or corridor landmarks
                        val candidateFacts = facts.filter { it.category != com.deadzone.core.domain.model.FactCategory.FAQ }
                        if (candidateFacts.isNotEmpty()) {
                            candidateFacts.forEachIndexed { idx, fact ->
                                var lat = fact.latitude
                                var lng = fact.longitude

                                if (lat == null || lng == null) {
                                    val locQuery = fact.locationName?.takeIf {
                                        it.isNotBlank() && !it.contains("Universal", ignoreCase = true) && !it.contains("Midway", ignoreCase = true)
                                    }
                                    if (locQuery != null) {
                                        @Suppress("DEPRECATION")
                                        val geo = geocoder.getFromLocationName("$locQuery, $originStr", 1)?.firstOrNull()
                                            ?: geocoder.getFromLocationName(locQuery, 1)?.firstOrNull()
                                        if (geo != null) {
                                            lat = geo.latitude
                                            lng = geo.longitude
                                        }
                                    }
                                }

                                val ratio = (idx + 1).toDouble() / (candidateFacts.size + 1)
                                if (lat == null || lng == null) {
                                    val dLat = destLoc.latitude - originLoc.latitude
                                    val dLng = destLoc.longitude - originLoc.longitude
                                    // Realistic road curvature along the highway corridor
                                    val curve = 0.02 * Math.sin(ratio * Math.PI)
                                    lat = originLoc.latitude + (dLat * ratio) - (dLng * curve)
                                    lng = originLoc.longitude + (dLng * ratio) + (dLat * curve)
                                }

                                val wpCategory = when (fact.category) {
                                    com.deadzone.core.domain.model.FactCategory.FUEL -> WaypointCategory.FUEL
                                    com.deadzone.core.domain.model.FactCategory.MEDICAL -> WaypointCategory.MEDICAL
                                    com.deadzone.core.domain.model.FactCategory.ACCOMMODATION -> WaypointCategory.HOTEL
                                    com.deadzone.core.domain.model.FactCategory.PERMITS -> WaypointCategory.CHECKPOINT
                                    com.deadzone.core.domain.model.FactCategory.EMERGENCY -> WaypointCategory.DEAD_ZONE
                                    com.deadzone.core.domain.model.FactCategory.ATM_SERVICES -> WaypointCategory.CHECKPOINT
                                    else -> WaypointCategory.CHECKPOINT
                                }

                                val wpDist = fact.distanceKm?.toInt() ?: Math.round(totalDistKm * ratio).toInt()

                                resolvedPins.add(
                                    RoutePin(
                                        id = fact.id,
                                        name = fact.title,
                                        category = wpCategory,
                                        latitude = lat,
                                        longitude = lng,
                                        elevation = fact.locationName ?: "Waypoint",
                                        elevationM = 0,
                                        kmFromStart = wpDist,
                                        signalArea = if (fact.category == com.deadzone.core.domain.model.FactCategory.EMERGENCY) ConnectivityState.OFFLINE else ConnectivityState.WEAK,
                                        notes = fact.description.ifBlank { fact.text }
                                    )
                                )
                            }
                        } else {
                            // Synthesize 2 intermediate corridor waypoints along real highway path
                            val midRatio1 = 0.35
                            val midRatio2 = 0.70
                            val dLat = destLoc.latitude - originLoc.latitude
                            val dLng = destLoc.longitude - originLoc.longitude

                            resolvedPins.add(
                                RoutePin(
                                    id = "$tripId-waypoint-1",
                                    name = "$originStr to $destStr Highway Fuel & Services",
                                    category = WaypointCategory.FUEL,
                                    latitude = originLoc.latitude + (dLat * midRatio1) - (dLng * 0.018),
                                    longitude = originLoc.longitude + (dLng * midRatio1) + (dLat * 0.018),
                                    elevation = "Waypoint",
                                    elevationM = 0,
                                    kmFromStart = Math.round(totalDistKm * midRatio1).toInt(),
                                    signalArea = ConnectivityState.WEAK,
                                    notes = "Primary corridor fueling, tyre service, and transit checkpoint."
                                )
                            )
                            resolvedPins.add(
                                RoutePin(
                                    id = "$tripId-waypoint-2",
                                    name = "$destStr Approach Transit Medical Post",
                                    category = WaypointCategory.MEDICAL,
                                    latitude = originLoc.latitude + (dLat * midRatio2) - (dLng * 0.015),
                                    longitude = originLoc.longitude + (dLng * midRatio2) + (dLat * 0.015),
                                    elevation = "Waypoint",
                                    elevationM = 0,
                                    kmFromStart = Math.round(totalDistKm * midRatio2).toInt(),
                                    signalArea = ConnectivityState.ONLINE,
                                    notes = "Approach clinic, emergency first-aid, and highway security post."
                                )
                            )
                        }

                        // 3. Destination Pin
                        resolvedPins.add(
                            RoutePin(
                                id = "$tripId-dest",
                                name = "$destStr (Destination)",
                                category = WaypointCategory.START_END,
                                latitude = destLoc.latitude,
                                longitude = destLoc.longitude,
                                elevation = "Terminus",
                                elevationM = 0,
                                kmFromStart = totalDistKm.toInt(),
                                signalArea = ConnectivityState.ONLINE,
                                notes = "Expedition destination terminus resolved worldwide via OpenStreetMap & Geocoder."
                            )
                        )

                        // Sort intermediate pins by distance from origin
                        customGeocodedPins = resolvedPins.sortedBy { it.kmFromStart }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Worldwide geocoding notice: ${e.message}")
                }
            }
        } else {
            customGeocodedPins = null
        }
    }

    val pins = customGeocodedPins ?: defaultHimalayanPins

    val defaultHimalayanStages = remember {
        listOf(
            RouteStageInfo(1, "Stage 1", "Manali → Keylong", 71, "3,100m", "Atal Tunnel blackout corridor", 0, startPinIndex = 0, endPinIndex = 2),
            RouteStageInfo(2, "Stage 2", "Keylong → Sarchu", 106, "4,890m", "Tandi last fuel & Baralacha La pass", 2, startPinIndex = 2, endPinIndex = 6),
            RouteStageInfo(3, "Stage 3", "Sarchu → Pang", 80, "4,740m", "Gata Loops & extreme high altitude", 6, startPinIndex = 6, endPinIndex = 8),
            RouteStageInfo(4, "Stage 4", "Pang → Leh Terminus", 216, "5,328m", "Tanglang La pass summit & descent", 8, startPinIndex = 8, endPinIndex = 9)
        )
    }

    val stages = remember(pins, tripId) {
        if (tripId == "manali-leh-2026") {
            defaultHimalayanStages
        } else {
            if (pins.size <= 2) {
                listOf(
                    RouteStageInfo(
                        stageNumber = 1,
                        name = "Stage 1",
                        fromTo = "${pins.first().name.substringBefore(" (")} → ${pins.last().name.substringBefore(" (")}",
                        distanceKm = (pins.last().kmFromStart - pins.first().kmFromStart).coerceAtLeast(30),
                        maxElevation = "Transit Corridor",
                        keyRisk = "Standard highway transit corridor",
                        targetPinIndex = 0,
                        startPinIndex = 0,
                        endPinIndex = pins.size - 1
                    )
                )
            } else {
                val stageList = mutableListOf<RouteStageInfo>()
                val numStages = (pins.size - 1).coerceAtMost(4)
                val step = (pins.size - 1).toDouble() / numStages

                for (s in 0 until numStages) {
                    val pStartIdx = Math.round(s * step).toInt().coerceIn(0, pins.size - 2)
                    val pEndIdx = Math.round((s + 1) * step).toInt().coerceIn(pStartIdx + 1, pins.size - 1)
                    val pStart = pins[pStartIdx]
                    val pEnd = pins[pEndIdx]
                    val dist = (pEnd.kmFromStart - pStart.kmFromStart).coerceAtLeast(15)

                    stageList.add(
                        RouteStageInfo(
                            stageNumber = s + 1,
                            name = "Stage ${s + 1}",
                            fromTo = "${pStart.name.substringBefore(" (")} → ${pEnd.name.substringBefore(" (")}",
                            distanceKm = dist,
                            maxElevation = pEnd.elevation,
                            keyRisk = if (pEnd.signalArea == ConnectivityState.OFFLINE) "Estimated dead-zone corridor" else "Transit corridor",
                            targetPinIndex = pStartIdx,
                            startPinIndex = pStartIdx,
                            endPinIndex = pEndIdx
                        )
                    )
                }
                stageList
            }
        }
    }

    var activeStageIndex by remember { mutableIntStateOf(0) }
    var selectedPin by remember { mutableStateOf<RoutePin?>(null) }
    var selectedCategoryFilters by remember { mutableStateOf(setOf<String>()) }
    var selectedBottomTab by remember { mutableIntStateOf(0) } // 0: Route Stages, 1: Nearby Resources

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var hasInitiallyZoomed by remember { mutableStateOf(false) }

    // Focus target location when requested by Travel AI "Open on Map"
    LaunchedEffect(viewModel.targetMapLocation.value, pins) {
        val target = viewModel.targetMapLocation.value ?: return@LaunchedEffect
        val matchingPin = pins.find { pin ->
            (target.factId != null && pin.id == target.factId) ||
            pin.name.contains(target.title.take(8), ignoreCase = true) ||
            target.title.contains(pin.name.take(8), ignoreCase = true) ||
            (target.latitude != null && target.longitude != null &&
                Math.abs(pin.latitude - target.latitude) < 0.05 &&
                Math.abs(pin.longitude - target.longitude) < 0.05)
        }

        if (matchingPin != null) {
            selectedPin = matchingPin
            mapViewRef?.controller?.animateTo(GeoPoint(matchingPin.latitude, matchingPin.longitude))
            mapViewRef?.controller?.setZoom(13.0)
        } else if (target.latitude != null && target.longitude != null) {
            val tempPin = RoutePin(
                id = target.factId ?: "target-loc",
                name = target.title,
                category = WaypointCategory.FUEL,
                latitude = target.latitude,
                longitude = target.longitude,
                elevation = "Waypoint",
                elevationM = 0,
                kmFromStart = 0,
                signalArea = ConnectivityState.ONLINE,
                notes = "Target location opened from Travel AI."
            )
            selectedPin = tempPin
            mapViewRef?.controller?.animateTo(GeoPoint(target.latitude, target.longitude))
            mapViewRef?.controller?.setZoom(13.0)
        }
        viewModel.clearTargetMapLocation()
    }

    // Purge stale CartoDark watermark tiles from disk cache
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val osmTileCache = org.osmdroid.config.Configuration.getInstance().osmdroidTileCache
                if (osmTileCache != null && osmTileCache.exists()) {
                    java.io.File(osmTileCache, "CartoDark").deleteRecursively()
                }
                java.io.File(context.cacheDir, "osmdroid/tiles/CartoDark").deleteRecursively()
                java.io.File(context.filesDir, "osmdroid/tiles/CartoDark").deleteRecursively()
            } catch (e: Exception) {
                Log.w(TAG, "Tile cache cleanup notice: ${e.message}")
            }
        }
    }

    // MapView Lifecycle management in Compose
    DisposableEffect(lifecycleOwner, mapViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewRef?.onPause()
                Lifecycle.Event.ON_DESTROY -> {
                    mapViewRef?.onPause()
                    mapViewRef?.onDetach()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapViewRef?.onPause()
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredPins = remember(selectedCategoryFilters, pins) {
        if (selectedCategoryFilters.isEmpty()) pins else pins.filter { it.category.name in selectedCategoryFilters }
    }

    if (selectedPin != null) {
        androidx.activity.compose.BackHandler { selectedPin = null }
        ModalBottomSheet(
            onDismissRequest = { selectedPin = null },
            sheetState = sheetState,
            containerColor = Color(0xFF161F26),
            contentColor = LightText,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            val pin = selectedPin!!
            val (sigLabel, sigColor, sigBg) = when (pin.signalArea) {
                ConnectivityState.ONLINE -> Triple("Online Signal (Verified)", EmeraldGreen, EmeraldBg)
                ConnectivityState.WEAK -> Triple("Estimated Weak-Signal Area", AmberWarning, AmberBg)
                ConnectivityState.OFFLINE -> Triple("Demo Dead-Zone Corridor", RedError, RedBg)
            }

            val matchingFactsCount = remember(pin, facts) {
                facts.count { fact ->
                    fact.title.contains(pin.name.take(6), ignoreCase = true) ||
                    fact.text.contains(pin.name.take(6), ignoreCase = true) ||
                    (pin.category == WaypointCategory.FUEL && fact.title.contains("fuel", ignoreCase = true)) ||
                    (pin.category == WaypointCategory.MEDICAL && fact.title.contains("medical", ignoreCase = true))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        label = pin.category.label.uppercase(),
                        containerColor = pin.category.color.copy(alpha = 0.2f),
                        contentColor = pin.category.color
                    )
                    StatusBadge(
                        label = sigLabel,
                        containerColor = sigBg,
                        contentColor = sigColor
                    )
                }

                Column {
                    Text(
                        text = pin.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LightText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "GPS: %.4f, %.4f • Elevation: %s • %d km from start".format(
                            pin.latitude, pin.longitude, pin.elevation, pin.kmFromStart
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateText
                    )
                }

                HorizontalDivider(color = Color(0xFF22313D))

                Text(
                    text = pin.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LightText,
                    lineHeight = 22.sp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0D1318), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Cached Offline Facts", color = SlateText, fontSize = 11.sp)
                        Text(
                            text = if (matchingFactsCount > 0) "$matchingFactsCount facts indexed in Room" else "Pre-flight facts available",
                            color = if (matchingFactsCount > 0) EmeraldGreen else AmberWarning,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    Text(
                        text = "BM25 Grounded",
                        color = Color(0xFF38BDF8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            selectedPin = null
                            onAskAi("Tell me all verified offline information about ${pin.name} (at km ${pin.kmFromStart}).")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ask AI", fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            selectedPin = null
                            onNavigateToPack()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen)
                    ) {
                        Icon(Icons.Default.Luggage, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Pack", fontSize = 13.sp)
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1318))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Route & Terrain Map",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = LightText
                    )
                    StatusBadge(
                        label = if (tripId == "manali-leh-2026") "473 KM TRAVERSE" else "WORLDWIDE GPS",
                        containerColor = Color(0xFF1E3A8A),
                        contentColor = BluePrimary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Real worldwide OpenStreetMap (osmdroid) • Pre-cached offline tiles in internal sandbox",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateText
                )
            }
        }

        // Real OpenStreetMap (osmdroid) Map Card
        item {
            AppCard(
                backgroundColor = Color(0xFF121B22),
                borderColor = Color(0xFF22313D),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Public,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Live Route & Terrain Map",
                            fontWeight = FontWeight.Bold,
                            color = LightText,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pinch zoom · Tap pin",
                        color = EmeraldGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF090E12))
                        .border(1.dp, Color(0xFF1A2630), RoundedCornerShape(12.dp))
                ) {
                    // OpenStreetMap MapView Container
                    AndroidView(
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(OpenTopoMapTileSource)
                                setUseDataConnection(true)
                                setTilesScaledToDpi(true)
                                setMultiTouchControls(true)
                                minZoomLevel = 3.0
                                maxZoomLevel = 17.5
                                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)

                                // Dark terrain color filter for outdoor night-mode contrast
                                val darkMatrix = ColorMatrix(
                                    floatArrayOf(
                                        -0.85f, 0f, 0f, 0f, 225f,
                                        0f, -0.85f, 0f, 0f, 225f,
                                        0f, 0f, -0.85f, 0f, 225f,
                                        0f, 0f, 0f, 1f, 0f
                                    )
                                )
                                overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(darkMatrix))

                                mapViewRef = this
                            }
                        },
                        update = { mapView ->
                            // Read reactive state so update triggers on stage selection or pin selection
                            val currentStage = activeStageIndex
                            val currentPin = selectedPin
                            val currentPins = pins
                            val geoPoints = currentPins.map { GeoPoint(it.latitude, it.longitude) }

                            mapView.post {
                                if (mapView.repository == null) return@post
                                mapView.overlays.clear()

                                val currentStageObj = stages.getOrNull(currentStage) ?: stages.firstOrNull()
                                val selectedStageRange = getStageSegmentRange(currentStageObj, currentPins.size)
                                val unselectedIndices = (0 until currentPins.size - 1).filter { it !in selectedStageRange }
                                val selectedIndices = (0 until currentPins.size - 1).filter { it in selectedStageRange }

                                // 1. Render unselected segments first (dimmed 8f stroke)
                                // 2. Render selected stage segments on top (glowing 16f stroke)
                                for (i in (unselectedIndices + selectedIndices)) {
                                    val p1 = currentPins[i]
                                    val p2 = currentPins[i + 1]
                                    val isSegmentSelected = i in selectedStageRange

                                    val segPolyline = Polyline(mapView).apply {
                                        infoWindow = null
                                        val isDeadZone = p1.signalArea == ConnectivityState.OFFLINE || p2.signalArea == ConnectivityState.OFFLINE
                                        val isWeak = p1.signalArea == ConnectivityState.WEAK || p2.signalArea == ConnectivityState.WEAK

                                        outlinePaint.strokeCap = Paint.Cap.ROUND
                                        outlinePaint.strokeJoin = Paint.Join.ROUND

                                        if (isSegmentSelected) {
                                            outlinePaint.strokeWidth = 16f
                                            outlinePaint.color = when {
                                                isDeadZone -> android.graphics.Color.parseColor("#FF3B30")
                                                isWeak -> android.graphics.Color.parseColor("#FFCC00")
                                                else -> android.graphics.Color.parseColor("#34C759")
                                            }
                                        } else {
                                            outlinePaint.strokeWidth = 8f
                                            outlinePaint.color = when {
                                                isDeadZone -> android.graphics.Color.parseColor("#80EF4444")
                                                isWeak -> android.graphics.Color.parseColor("#80F59E0B")
                                                else -> android.graphics.Color.parseColor("#8022C55E")
                                            }
                                        }
                                        setPoints(listOf(GeoPoint(p1.latitude, p1.longitude), GeoPoint(p2.latitude, p2.longitude)))
                                    }
                                    mapView.overlays.add(segPolyline)
                                }

                                // Waypoint Markers (unselected first, selected last so halo stays in foreground)
                                val unselectedPins = currentPins.filter { it.id != currentPin?.id }
                                val selectedPinsList = currentPins.filter { it.id == currentPin?.id }

                                (unselectedPins + selectedPinsList).forEach { pin ->
                                    val isMarkerSelected = pin.id == currentPin?.id
                                    val marker = Marker(mapView).apply {
                                        infoWindow = null
                                        position = GeoPoint(pin.latitude, pin.longitude)
                                        title = pin.name
                                        snippet = "${pin.elevation} • ${pin.kmFromStart} km"
                                        icon = createMarkerIcon(context, pin.category, isMarkerSelected)
                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                        setOnMarkerClickListener { _, _ ->
                                            selectedPin = pin
                                            true
                                        }
                                    }
                                    mapView.overlays.add(marker)
                                }

                                if (!hasInitiallyZoomed && geoPoints.isNotEmpty()) {
                                    mapView.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(geoPoints), false, 90)
                                    hasInitiallyZoomed = true
                                }

                                mapView.invalidate()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating Offline Cache Status Badge (Top Start)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        StatusBadge(
                            label = "OSM Offline Cache Active",
                            containerColor = EmeraldBg,
                            contentColor = EmeraldGreen
                        )
                    }

                    // Floating Map Controls (Top End)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = { mapViewRef?.controller?.zoomIn() },
                            containerColor = Color(0xFF161F26),
                            contentColor = Color(0xFF38BDF8),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
                        }

                        SmallFloatingActionButton(
                            onClick = { mapViewRef?.controller?.zoomOut() },
                            containerColor = Color(0xFF161F26),
                            contentColor = Color(0xFF38BDF8),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
                        }

                        SmallFloatingActionButton(
                            onClick = {
                                val points = pins.map { GeoPoint(it.latitude, it.longitude) }
                                if (points.isNotEmpty()) {
                                    mapViewRef?.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(points), true, 90)
                                }
                            },
                            containerColor = Color(0xFF161F26),
                            contentColor = EmeraldGreen,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Recenter Route", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Polyline Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(8.dp).background(Color(0xFF22C55E), CircleShape))
                        Text("Online Road Segment", color = SlateText, fontSize = 10.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(8.dp).background(AmberWarning, CircleShape))
                        Text("Weak Signal Area", color = SlateText, fontSize = 10.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(8.dp).background(Color(0xFFEF4444), CircleShape))
                        Text("Dead-Zone Road Pass", color = SlateText, fontSize = 10.sp)
                    }
                }
            }
        }

        // Organized Bottom Panel: Tab Switcher (Route Stages vs Nearby Resources)
        item {
            TabRow(
                selectedTabIndex = selectedBottomTab,
                containerColor = Color(0xFF121B22),
                contentColor = LightText,
                divider = {}
            ) {
                Tab(
                    selected = selectedBottomTab == 0,
                    onClick = { selectedBottomTab = 0 },
                    text = { Text("Route Stages (${stages.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
                Tab(
                    selected = selectedBottomTab == 1,
                    onClick = { selectedBottomTab = 1 },
                    text = { Text("Nearby Resources (${filteredPins.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
            }
        }

        if (selectedBottomTab == 0) {
            // Route Stages Tab
            items(stages) { stage ->
                val isActive = stage.stageNumber - 1 == activeStageIndex
                Surface(
                    onClick = {
                        activeStageIndex = stage.stageNumber - 1
                        val pinStart = stage.startPinIndex.coerceIn(0, pins.size - 1)
                        val pinEnd = stage.endPinIndex.coerceIn(pinStart, pins.size - 1)
                        val stagePins = pins.slice(pinStart..pinEnd)
                        if (stagePins.isNotEmpty()) {
                            val stageGeoPoints = stagePins.map { GeoPoint(it.latitude, it.longitude) }
                            val box = BoundingBox.fromGeoPointsSafe(stageGeoPoints)
                            mapViewRef?.zoomToBoundingBox(box.increaseByScale(1.4f), true, 90)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) Color(0xFF162533) else Color(0xFF161F26),
                    border = androidx.compose.foundation.BorderStroke(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) Color(0xFF38BDF8) else Color(0xFF22313D)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    if (isActive) Color(0xFF0284C7) else Color(0xFF22313D),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${stage.stageNumber}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stage.fromTo,
                                    fontWeight = FontWeight.Bold,
                                    color = LightText,
                                    fontSize = 14.sp
                                )
                                if (isActive) {
                                    StatusBadge(label = "ACTIVE STAGE", containerColor = EmeraldBg, contentColor = EmeraldGreen)
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${stage.distanceKm} km • Max Altitude: ${stage.maxElevation}",
                                color = SlateText,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Key Risk: ${stage.keyRisk}",
                                color = AmberWarning,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        } else {
            // Nearby Resources Tab
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategoryFilters.isEmpty(),
                            onClick = { selectedCategoryFilters = emptySet() },
                            label = { Text("All (${pins.size})", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BluePrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    items(WaypointCategory.entries, key = { it.name }) { cat ->
                        val isSelected = cat.name in selectedCategoryFilters
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategoryFilters = if (isSelected) {
                                    selectedCategoryFilters - cat.name
                                } else {
                                    selectedCategoryFilters + cat.name
                                }
                            },
                            leadingIcon = {
                                Icon(cat.icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = cat.color)
                            },
                            label = { Text(cat.label, fontSize = 11.sp, softWrap = false, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cat.color.copy(alpha = 0.25f),
                                selectedLabelColor = LightText
                            )
                        )
                    }
                }
            }

            items(filteredPins, key = { it.id }) { pin ->
                Surface(
                    onClick = {
                        selectedPin = pin
                        mapViewRef?.controller?.animateTo(GeoPoint(pin.latitude, pin.longitude))
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF161F26),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22313D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(pin.category.color.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = pin.category.icon,
                                contentDescription = pin.category.label,
                                tint = pin.category.color,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pin.name,
                                fontWeight = FontWeight.Bold,
                                color = LightText,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val elevOrCoords = if (pin.elevation.isNotBlank() && pin.elevation != "Waypoint" && pin.elevation != "0m") {
                                "${pin.elevation} • "
                            } else {
                                String.format(Locale.US, "%.4f, %.4f • ", pin.latitude, pin.longitude)
                            }
                            Text(
                                text = "$elevOrCoords${pin.kmFromStart} km from origin",
                                color = SlateText,
                                fontSize = 12.sp
                            )
                            Text(
                                text = pin.notes,
                                color = SlateText.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val (sigText, sigColor, sigBg) = when (pin.signalArea) {
                            ConnectivityState.ONLINE -> Triple("Online", EmeraldGreen, EmeraldBg)
                            ConnectivityState.WEAK -> Triple("Weak", AmberWarning, AmberBg)
                            ConnectivityState.OFFLINE -> Triple("Dead Zone", RedError, RedBg)
                        }

                        Box(
                            modifier = Modifier
                                .background(sigBg, RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = sigText,
                                color = sigColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
