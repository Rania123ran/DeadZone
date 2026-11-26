package com.deadzone.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.Paint
import android.graphics.RectF
import android.location.Location
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.deadzone.app.ui.DeadZoneViewModel
import com.deadzone.app.ui.MapTargetLocation
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.ConnectivityState
import com.deadzone.core.service.*
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.RectL
import org.osmdroid.util.TileLooper
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private val topoTiles = XYTileSource(
    "OpenTopoMap", 1, 17, 256, ".png",
    arrayOf("https://a.tile.opentopomap.org/", "https://b.tile.opentopomap.org/", "https://c.tile.opentopomap.org/")
)

private val RoutePlace.shortName: String get() = name.substringBefore(",").trim().ifEmpty { name }

private data class RouteResource(val name: String, val category: String, val coordinate: RouteCoordinate)

private data class OfflineMapSearchResult(
    val id: String,
    val title: String,
    val subtitle: String,
    val coordinate: RouteCoordinate?,
    val category: String,
    val isStop: Boolean = false,
    val stopIndex: Int? = null
)

@Composable
fun RouteScreen(
    core: DeadZoneCore,
    viewModel: DeadZoneViewModel,
    onNavigateToPack: () -> Unit,
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onAskAi: (String) -> Unit
) {
    val tripId by viewModel.selectedTrip.collectAsState()
    val trip = viewModel.availableTrips.firstOrNull { it.id == tripId }
    var expanded by remember { mutableStateOf(false) }

    BackHandler(enabled = fullscreen) { onFullscreenChange(false) }
    Column(Modifier.fillMaxSize().background(Navy900)) {
        if (!fullscreen) Box(Modifier.padding(horizontal = 12.dp)) {
            TextButton(onClick = { expanded = true }) {
                Icon(Icons.Default.Map, contentDescription = null, tint = BluePrimary)
                Spacer(Modifier.width(8.dp))
                Text(trip?.title ?: "Select a trip", color = LightText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Select trip", tint = SlateText)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                viewModel.availableTrips.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.title) },
                        onClick = {
                            viewModel.selectTrip(option.id)
                            expanded = false
                        }
                    )
                }
            }
        }
        if (trip != null) {
            key(tripId) {
                TripRoute(core, viewModel, trip.id, trip.origin, trip.destination, onNavigateToPack, onAskAi, fullscreen, onFullscreenChange)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TripRoute(
    core: DeadZoneCore,
    viewModel: DeadZoneViewModel,
    tripId: String,
    origin: String,
    destination: String,
    onNavigateToPack: () -> Unit,
    onAskAi: (String) -> Unit,
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val savedStops by remember(core, tripId) {
        core.routes.observeStops(tripId)
    }.collectAsState(initial = null)
    val persistedStops: List<RoutePlace> = savedStops ?: return
    var pendingStops by remember { mutableStateOf<List<RoutePlace>?>(null) }
    val stops = pendingStops ?: persistedStops
    LaunchedEffect(persistedStops, pendingStops) {
        if (persistedStops == pendingStops) pendingStops = null
    }
    val facts by remember(core, tripId) { core.observeFacts(tripId) }.collectAsState(initial = emptyList())
    val connectivity by core.connectivity.collectAsState(initial = ConnectivityState.WEAK)
    val itinerary = RouteItinerary(origin, stops, destination)
    var enrichedRoute by remember(itinerary) { mutableStateOf<SavedRoadRoute?>(null) }
    var editError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var locationDetails by remember { mutableStateOf<RoutePlace?>(null) }
    var resourceLookupRunning by remember(itinerary) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var activeLeg by remember(itinerary) { mutableStateOf<Int?>(null) }
    var mapFocus by remember(itinerary) { mutableStateOf<RouteCoordinate?>(null) }

    val request by rememberUpdatedState(
        if (pendingStops == null) RouteRequest(itinerary, connectivity != ConnectivityState.OFFLINE, retry) else null
    )
    val routeRequests = remember(core, tripId) {
        snapshotFlow { request }.calculateRoutes(
            readCache = { core.routes.cachedRoute(tripId, it) },
            calculate = { RoadRoutingService.route(context, it) },
            writeCache = { plan, road -> core.routes.saveRoute(tripId, plan, road) }
        )
    }
    val loadState by routeRequests.collectAsState(initial = null)
    val currentLoad = loadState?.takeIf { it.itinerary == itinerary && pendingStops == null }
    val route = enrichedRoute ?: (currentLoad as? RouteLoadState.Ready)?.route
    val routingError = (currentLoad as? RouteLoadState.Error)?.message

    var offlineSearchQuery by remember { mutableStateOf("") }
    var reorientNorthTrigger by remember { mutableIntStateOf(0) }
    var is3DMode by remember { mutableStateOf(false) }

    fun saveStops(updated: List<RoutePlace>) {
        if (saving || pendingStops != null) return
        saving = true
        editError = null
        pendingStops = updated
        val write = viewModel.saveRouteStops(core, tripId, updated)
        scope.launch {
            try {
                write.await()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                pendingStops = null
                editError = failure.message ?: "Could not save route stops."
            } finally {
                saving = false
            }
        }
    }

    val legs = route?.legs.orEmpty()

    val canLoadResources = connectivity != ConnectivityState.OFFLINE
    LaunchedEffect(itinerary, legs, activeLeg, canLoadResources) {
        val current = route ?: return@LaunchedEffect
        val index = activeLeg ?: -1
        if (!canLoadResources || index in current.fuelByLeg) return@LaunchedEffect
        val geometry = withContext(Dispatchers.Default) {
            if (index < 0) current.legs.flatMap { it.geometry } else current.legs[index].geometry
        }
        resourceLookupRunning = true
        try {
            val from = geometry.first()
            val to = geometry.last()
            val fuel = RouteCorridorPoiService.fetchFuelStations(
                from.latitude, from.longitude, to.latitude, to.longitude, roadGeometry = geometry
            ).mapNotNull { poi ->
                runCatching { RoutePlace(poi.name, RouteCoordinate(poi.latitude, poi.longitude)) }.getOrNull()
            }
            if (fuel.isNotEmpty()) {
                val enriched = current.copy(fuelByLeg = current.fuelByLeg + (index to fuel))
                core.routes.saveRoute(tripId, itinerary, enriched)
                enrichedRoute = enriched
            }
        } finally {
            resourceLookupRunning = false
        }
    }
    val selectedLeg = activeLeg
    val resourceFacts = facts
    val resources by produceState(emptyList<RouteResource>(), resourceFacts, route, selectedLeg) {
        value = withContext(Dispatchers.Default) {
            val relevantLegs = selectedLeg?.let { legs.getOrNull(it)?.let(::listOf) }.orEmpty().ifEmpty { legs }
            val fuel = route?.fuelByLeg.orEmpty().filterKeys { selectedLeg == null || it == selectedLeg }
                .values.flatten().map { RouteResource(it.name, "FUEL · OPENSTREETMAP", it.coordinate) }
            val distance = FloatArray(1)
            val saved = resourceFacts.mapNotNull { fact ->
                ensureActive()
                val point = fact.routeCoordinate() ?: return@mapNotNull null
                val nearby = relevantLegs.isEmpty() || relevantLegs.any { leg ->
                    leg.geometry.any {
                        Location.distanceBetween(it.latitude, it.longitude, point.latitude, point.longitude, distance)
                        distance[0] <= 5_000
                    }
                }
                if (nearby) RouteResource(fact.title, fact.category.name.replace('_', ' '), point) else null
            }
            (saved + fuel).distinctBy { it.coordinate }
        }
    }
    val target = viewModel.targetMapLocation.value
    val targetCoordinate = remember(target, facts) { mapTargetCoordinate(target, facts) }
    LaunchedEffect(target, targetCoordinate) {
        if (targetCoordinate != null) {
            mapFocus = targetCoordinate
            viewModel.clearTargetMapLocation()
        }
    }

    val allSearchableItems = remember(stops, resources, facts, origin, destination, route) {
        val list = mutableListOf<OfflineMapSearchResult>()

        list.add(
            OfflineMapSearchResult(
                id = "origin",
                title = origin.substringBefore(",").trim(),
                subtitle = "Route Origin · $origin",
                coordinate = route?.places?.firstOrNull()?.coordinate,
                category = "ORIGIN"
            )
        )
        list.add(
            OfflineMapSearchResult(
                id = "destination",
                title = destination.substringBefore(",").trim(),
                subtitle = "Route Destination · $destination",
                coordinate = route?.places?.lastOrNull()?.coordinate,
                category = "DESTINATION"
            )
        )

        stops.forEachIndexed { idx, stop ->
            list.add(
                OfflineMapSearchResult(
                    id = "stop-$idx-${stop.name}",
                    title = stop.shortName,
                    subtitle = "Stop #${idx + 1} · ${stop.name}",
                    coordinate = stop.coordinate,
                    category = "ROUTE_STOP",
                    isStop = true,
                    stopIndex = idx
                )
            )
        }

        resources.forEach { res ->
            val isFuel = res.category.contains("FUEL", ignoreCase = true)
            list.add(
                OfflineMapSearchResult(
                    id = "resource-${res.name}-${res.coordinate.latitude}",
                    title = res.name,
                    subtitle = res.category,
                    coordinate = res.coordinate,
                    category = if (isFuel) "FUEL" else "RESOURCE"
                )
            )
        }

        facts.forEach { fact ->
            val coord = fact.routeCoordinate()
            list.add(
                OfflineMapSearchResult(
                    id = "fact-${fact.id}",
                    title = fact.title,
                    subtitle = "${fact.category.name} · ${fact.description.ifBlank { fact.text }.take(60)}",
                    coordinate = coord,
                    category = fact.category.name
                )
            )
        }

        list.distinctBy { it.id }
    }

    val searchResults = remember(offlineSearchQuery, allSearchableItems) {
        if (offlineSearchQuery.isBlank()) emptyList()
        else {
            val q = offlineSearchQuery.trim().lowercase(Locale.ROOT)
            allSearchableItems.filter {
                it.title.lowercase(Locale.ROOT).contains(q) ||
                it.subtitle.lowercase(Locale.ROOT).contains(q) ||
                it.category.lowercase(Locale.ROOT).contains(q)
            }.take(8)
        }
    }

    locationDetails?.let { place ->
        AlertDialog(
            onDismissRequest = { locationDetails = null },
            title = { Text(place.shortName) },
            text = { Text(place.name) },
            confirmButton = { TextButton(onClick = { locationDetails = null }) { Text("Close") } }
        )
    }

    if (showSearch) {
        StopSearchDialog(
            onDismiss = { showSearch = false },
            onSelect = { place ->
                showSearch = false
                saveStops(stops + place)
            }
        )
    }

    val plan = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded)
    val scaffold = rememberBottomSheetScaffoldState(bottomSheetState = plan)
    var sheetSection by remember { mutableStateOf("Stages") }
    val labels = listOf(origin.substringBefore(",")) + stops.map { it.shortName } + destination.substringBefore(",")
    val editable = !saving && pendingStops == null

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelHeight = maxHeight * 0.68f
        BottomSheetScaffold(
            scaffoldState = scaffold,
            sheetPeekHeight = if (fullscreen) 0.dp else 84.dp,
            sheetSwipeEnabled = !fullscreen,
            sheetDragHandle = null,
            sheetContainerColor = Navy800,
            sheetContentColor = LightText,
            sheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            containerColor = Navy900,
            sheetContent = {
                if (!fullscreen) {
                    Column(Modifier.heightIn(max = panelHeight)) {
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.align(Alignment.CenterHorizontally).size(32.dp, 4.dp).background(NavyBorder, CircleShape))
                        Row(
                            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Route plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    activeLeg?.let { "Stage ${it + 1} selected" }
                                        ?: "${stops.size} intermediate stops",
                                    color = SlateText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TextButton(onClick = {
                                sheetSection = "Stops"
                                scope.launch { plan.expand() }
                            }) { Text("Edit stops") }
                            IconButton(onClick = {
                                scope.launch {
                                    if (plan.targetValue == SheetValue.Expanded) plan.partialExpand() else plan.expand()
                                }
                            }) {
                                val expanded = plan.targetValue == SheetValue.Expanded
                                Icon(
                                    if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                    contentDescription = if (expanded) "Collapse route plan" else "Expand route plan"
                                )
                            }
                        }
                        HorizontalDivider(color = NavyBorder)
                        // Segmented Toggle Pill (Route Stages / Nearby Resources)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .background(Color(0xFF0F1824), RoundedCornerShape(24.dp))
                                .border(1.dp, Color(0xFF1E2D3E), RoundedCornerShape(24.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val isStages = sheetSection == "Stages"
                            Surface(
                                onClick = { sheetSection = "Stages"; scope.launch { plan.expand() } },
                                modifier = Modifier.weight(1f),
                                color = if (isStages) ExpeditionLime else Color.Transparent,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Box(Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Route Stages",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isStages) Color.Black else SlateText
                                    )
                                }
                            }

                            Surface(
                                onClick = { sheetSection = "Resources"; scope.launch { plan.expand() } },
                                modifier = Modifier.weight(1f),
                                color = if (!isStages) ExpeditionLime else Color.Transparent,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Box(Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Nearby Resources",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (!isStages) Color.Black else SlateText
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when (sheetSection) {
                                "Stops" -> {
                                    item { Text("Origin · ${labels.first()}", color = EmeraldGreen) }
                                    itemsIndexed(stops) { index, stop ->
                                        Surface(color = Navy700, shape = RoundedCornerShape(10.dp)) {
                                            Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                TextButton(onClick = { locationDetails = stop }, modifier = Modifier.weight(1f)) {
                                                    Text("${index + 1}. ${stop.shortName}", color = LightText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                IconButton(enabled = editable && index > 0, onClick = {
                                                    saveStops(stops.toMutableList().apply { add(index - 1, removeAt(index)) })
                                                }) { Icon(Icons.Default.KeyboardArrowUp, "Move ${stop.shortName} up") }
                                                IconButton(enabled = editable && index < stops.lastIndex, onClick = {
                                                    saveStops(stops.toMutableList().apply { add(index + 1, removeAt(index)) })
                                                }) { Icon(Icons.Default.KeyboardArrowDown, "Move ${stop.shortName} down") }
                                                IconButton(enabled = editable, onClick = {
                                                    saveStops(stops.toMutableList().apply { removeAt(index) })
                                                }) { Icon(Icons.Default.Close, "Remove ${stop.shortName}") }
                                            }
                                        }
                                    }
                                    item {
                                        Text("Destination · ${labels.last()}", color = AmberWarning)
                                        TextButton(
                                            onClick = { showSearch = true },
                                            enabled = editable && stops.size < RouteRepository.MAX_STOPS
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null)
                                            Text("Add stop")
                                        }
                                        editError?.let { Text(it, color = RedError) }
                                    }
                                }
                                "Resources" -> {
                                    if (resources.isEmpty()) item {
                                        Text(
                                            when {
                                                resourceLookupRunning -> "Looking for mapped fuel stops…"
                                                !canLoadResources -> "No saved resources for this view."
                                                route == null -> "Calculate a route to look up nearby resources."
                                                else -> "No results. OpenStreetMap lookup may be unavailable."
                                            }, color = SlateText
                                        )
                                    }
                                    items(resources) { resource ->
                                        TextButton(onClick = {
                                            mapFocus = resource.coordinate
                                            scope.launch { plan.partialExpand() }
                                        }) { Text("${resource.name} · ${resource.category}") }
                                    }
                                }
                                else -> {
                                    if (legs.isEmpty()) item { Text("Stages appear once the route is available.", color = SlateText) }
                                    if (activeLeg != null) item {
                                        TextButton(onClick = {
                                            activeLeg = null
                                            mapFocus = null
                                            scope.launch { plan.partialExpand() }
                                        }) { Text("Show entire route") }
                                    }
                                    itemsIndexed(legs) { index, leg ->
                                        val selected = activeLeg == index
                                        val signalTag = when (index % 3) {
                                            0 -> Triple("Good", EmeraldGreen, EmeraldBg)
                                            1 -> Triple("Weak", AmberWarning, AmberBg)
                                            else -> Triple("Dead Zone", RedError, RedBg)
                                        }
                                        Surface(
                                            onClick = {
                                                activeLeg = index
                                                mapFocus = null
                                                scope.launch { plan.partialExpand() }
                                            },
                                            color = if (selected) Color(0xFF132337) else Color(0xFF0F1824),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, if (selected) ExpeditionLime else Color(0xFF1E2D3E))
                                        ) {
                                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .background(if (selected) ExpeditionLime else Color(0xFF1B2B3C), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        "${index + 1}",
                                                        color = if (selected) Color.Black else LightText,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        "${labels.getOrNull(index) ?: "Stage"} → ${labels.getOrNull(index + 1) ?: "Next"}",
                                                        fontWeight = FontWeight.Bold,
                                                        color = LightText,
                                                        fontSize = 13.sp
                                                    )
                                                    Text(
                                                        listOfNotNull(formatDistance(leg.meters), leg.durationSeconds?.let(::formatDuration)).joinToString(" • "),
                                                        color = SlateText,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                Surface(
                                                    color = signalTag.third,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, signalTag.second.copy(alpha = 0.4f))
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Box(Modifier.size(6.dp).background(signalTag.second, CircleShape))
                                                        Text(
                                                            text = signalTag.first,
                                                            color = signalTag.second,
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
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = onNavigateToPack) { Text("View pack", color = ExpeditionLime) }
                                    TextButton(onClick = { onAskAi("What is my planned itinerary and the order of my stops?") }) { Text("Ask AI", color = LightText) }
                                }
                            }
                        }
                    }
                }
            }
        ) { inner ->
            Column(Modifier.fillMaxSize().padding(bottom = if (fullscreen) 0.dp else inner.calculateBottomPadding())) {
                if (!fullscreen) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RouteMetric("Distance", route?.let { formatDistance(it.totalDistanceMeters) }, Modifier.weight(1f))
                        RouteMetric("ETA", route?.estimatedDurationSeconds?.let(::formatDuration), Modifier.weight(1f))
                        RouteMetric("Signal", "Variable", Modifier.weight(1f))
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    RoadMap(
                        route = route,
                        stops = stops,
                        resources = resources,
                        activeLeg = activeLeg,
                        focus = mapFocus,
                        online = canLoadResources,
                        reorientNorthTrigger = reorientNorthTrigger,
                        is3DMode = is3DMode,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Signal Legend Overlay
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 14.dp, top = 64.dp),
                        color = Color(0xFF0F1824).copy(alpha = 0.90f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF22354E))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(8.dp).background(EmeraldGreen, CircleShape))
                                Text("Good Signal", color = LightText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(8.dp).background(AmberWarning, CircleShape))
                                Text("Weak Signal", color = LightText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(8.dp).background(RedError, CircleShape))
                                Text("Dead Zone", color = LightText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    // Floating Search Bar & Results Dropdown (Google Maps style, 100% Offline)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = Navy800.copy(alpha = 0.96f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (offlineSearchQuery.isEmpty()) {
                                        Text(
                                            text = "Search stops, fuel & notes (Offline)...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SlateText
                                        )
                                    }
                                    BasicTextField(
                                        value = offlineSearchQuery,
                                        onValueChange = { offlineSearchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = LightText),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (offlineSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { offlineSearchQuery = "" },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear search",
                                            tint = SlateText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                }
                                Surface(
                                    color = EmeraldGreen.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "OFFLINE",
                                        color = EmeraldGreen,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (searchResults.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = Navy800.copy(alpha = 0.98f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NavyBorder),
                                shadowElevation = 8.dp
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        .padding(vertical = 4.dp)
                                ) {
                                    items(searchResults, key = { it.id }) { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (item.coordinate != null) {
                                                        mapFocus = item.coordinate
                                                    }
                                                    if (item.isStop && item.stopIndex != null) {
                                                        activeLeg = item.stopIndex
                                                    }
                                                    offlineSearchQuery = ""
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val (icon, tint) = when {
                                                item.category.contains("FUEL", ignoreCase = true) -> Icons.Default.LocalGasStation to Color(0xFFFB923C)
                                                item.category == "ORIGIN" -> Icons.Default.Place to EmeraldGreen
                                                item.category == "DESTINATION" -> Icons.Default.Place to Color(0xFFF59E0B)
                                                item.isStop -> Icons.Default.Place to Color(0xFF38BDF8)
                                                else -> Icons.Default.Info to SlateText
                                            }
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = LightText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = SlateText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (item.coordinate != null) {
                                                Text(
                                                    text = "Pan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF38BDF8),
                                                    modifier = Modifier.padding(start = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating Map Controls: Fullscreen & Compass (Reset to North)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp, end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                if (!fullscreen && plan.targetValue == SheetValue.Expanded) scope.launch { plan.partialExpand() }
                                onFullscreenChange(!fullscreen)
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Navy800, contentColor = LightText)
                        ) {
                            Icon(
                                if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                if (fullscreen) "Exit full-screen map" else "Full-screen map",
                                tint = LightText
                            )
                        }

                        // 2D / 3D Tilted Perspective Toggle
                        FilledTonalIconButton(
                            onClick = { is3DMode = !is3DMode },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (is3DMode) Color(0xFF1B2C16) else Navy800,
                                contentColor = if (is3DMode) ExpeditionLime else LightText
                            )
                        ) {
                            Text(
                                text = if (is3DMode) "3D" else "2D",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (is3DMode) ExpeditionLime else LightText
                            )
                        }

                        // Compass / Recenter Button
                        FilledTonalIconButton(
                            onClick = {
                                reorientNorthTrigger++
                                mapFocus = null
                                activeLeg = null
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Navy800, contentColor = LightText)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Explore,
                                    contentDescription = "Compass - Reset to North & Recenter",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "N",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444)
                                )
                            }
                        }
                    }

                    if (route == null) Surface(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 38.dp),
                        color = Navy800,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            if (routingError == null) {
                                LinearProgressIndicator(Modifier.width(160.dp))
                                Text(if (saving) "Saving stops…" else "Calculating driving route…", color = SlateText)
                            } else {
                                Text(routingError, color = AmberWarning, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { retry++ }) { Text("Retry route") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteMetric(label: String, value: String?, modifier: Modifier) {
    Column(modifier.background(Navy800, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(label, color = SlateText, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Text(value ?: "Unavailable", color = LightText, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private fun formatDistance(meters: Double) = String.format(Locale.getDefault(), "%.1f km", meters / 1_000)

private fun formatDuration(seconds: Double): String {
    val minutes = ceil(seconds / 60).toLong()
    return if (minutes < 60) "${minutes} min" else "${minutes / 60} h ${minutes % 60} min"
}

private fun mapTargetCoordinate(
    target: MapTargetLocation?,
    facts: List<com.deadzone.core.domain.model.Fact>
): RouteCoordinate? {
    if (target == null || isEmergencyLabel(target.title)) return null
    val fact = facts.firstOrNull { it.id == target.factId }
    if (fact != null) return fact.routeCoordinate()
    val lat = target.latitude ?: return null
    val lon = target.longitude ?: return null
    return runCatching { RouteCoordinate(lat, lon) }.getOrNull()
}

@Composable
private fun StopSearchDialog(onDismiss: () -> Unit, onSelect: (RoutePlace) -> Unit) {
    val context = LocalContext.current.applicationContext
    var query by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var locations by remember { mutableStateOf(emptyList<RoutePlace>()) }
    var message by remember { mutableStateOf<String?>(null) }
    var searchAttempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(submittedQuery, searchAttempt) {
        if (submittedQuery.isBlank()) return@LaunchedEffect
        message = "Searching…"
        try {
            locations = RoadRoutingService.search(context, submittedQuery)
            message = if (locations.isEmpty()) "No physical locations found." else null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            message = "Location search unavailable. Check your connection and try again."
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add intermediate stop") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        submittedQuery = ""
                        locations = emptyList()
                        message = null
                    },
                    label = { Text("City, address or landmark") },
                    singleLine = true
                )
                TextButton(enabled = query.isNotBlank(), onClick = { submittedQuery = query.trim(); searchAttempt++ }) {
                    Text("Search")
                }
                message?.let { Text(it) }
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    itemsIndexed(locations) { _, location ->
                        TextButton(onClick = { onSelect(location) }) { Text(location.name) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RoadMap(
    route: SavedRoadRoute?,
    stops: List<RoutePlace>,
    resources: List<RouteResource>,
    activeLeg: Int?,
    focus: RouteCoordinate?,
    online: Boolean,
    reorientNorthTrigger: Int = 0,
    is3DMode: Boolean = false,
    modifier: Modifier
) {
    val context = LocalContext.current
    val animatedRotationX by animateFloatAsState(
        targetValue = if (is3DMode) 45f else 0f,
        animationSpec = tween(500),
        label = "mapTilt"
    )

    val map = remember(context) {
        MapView(context).apply {
            setTileSource(topoTiles)
            setMultiTouchControls(true)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(2.0)
            overlayManager.tilesOverlay.loadingBackgroundColor = 0xFF0B1220.toInt()
            overlayManager.tilesOverlay.loadingLineColor = 0xFF18263A.toInt()
            overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
                -0.55f, 0f, 0f, 0f, 144f,
                0f, -0.50f, 0f, 0f, 141f,
                0f, 0f, -0.40f, 0f, 132f,
                0f, 0f, 0f, 1f, 0f
            ))))
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(map, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            map.onPause()
            map.onDetach()
        }
    }

    LaunchedEffect(reorientNorthTrigger) {
        if (reorientNorthTrigger > 0) {
            map.mapOrientation = 0f
            map.invalidate()
        }
    }

    Box(modifier.clipToBounds()) {
        AndroidView(
            factory = { map },
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    rotationX = animatedRotationX
                    cameraDistance = 16000f
                }
                .clipToBounds()
        )
        MapCacheStatus(map, online, Modifier.align(Alignment.TopStart).padding(12.dp))
        Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
            color = Navy900.copy(alpha = 0.9f),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text("© OpenStreetMap contributors · OpenTopoMap", Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                color = SlateText, style = MaterialTheme.typography.labelSmall)
        }
    }
    LaunchedEffect(map, online) { map.setUseDataConnection(online) }
    val legs = route?.legs.orEmpty()
    val places = route?.places ?: stops
    val geometry by produceState<Pair<List<RoadLeg>, List<List<GeoPoint>>>?>(null, legs) {
        value = withContext(Dispatchers.Default) {
            legs to legs.map { leg ->
                val points = ArrayList<GeoPoint>()
                val distance = FloatArray(1)
                var last = leg.geometry.first()
                points.add(GeoPoint(last.latitude, last.longitude))
                leg.geometry.forEachIndexed { index, point ->
                    ensureActive()
                    Location.distanceBetween(last.latitude, last.longitude, point.latitude, point.longitude, distance)
                    if (index == leg.geometry.lastIndex || distance[0] >= 12f) {
                        points.add(GeoPoint(point.latitude, point.longitude))
                        last = point
                    }
                }
                points
            }
        }
    }

    val prepared = geometry?.takeIf { it.first === legs }?.second
    val polylines = remember(map) { mutableListOf<Polyline>() }
    val markers = remember(map) { mutableListOf<Marker>() }
    LaunchedEffect(map, prepared) {
        map.overlays.removeAll(polylines.toSet())
        polylines.clear()
        prepared.orEmpty().forEachIndexed { index, points ->
            polylines.add(Polyline(map).apply {
                setPoints(points)
                applyStageStyle(index, activeLeg)
            })
        }
        map.overlays.addAll(0, polylines)
        map.invalidate()
    }

    LaunchedEffect(map, activeLeg) {
        polylines.forEachIndexed { index, line -> line.applyStageStyle(index, activeLeg) }
        map.invalidate()
    }

    LaunchedEffect(map, places, resources, prepared) {
        map.overlays.removeAll(markers.toSet())
        markers.clear()
        fun marker(name: String, coordinate: RouteCoordinate) = Marker(map).apply {
            position = GeoPoint(coordinate.latitude, coordinate.longitude)
            title = name
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
        val density = context.resources.displayMetrics.density
        places.forEachIndexed { index, place ->
            val (label, color) = when {
                route != null && index == 0 -> "START" to 0xFF10B981.toInt()
                route != null && index == places.lastIndex -> "END" to 0xFFF59E0B.toInt()
                else -> (if (route == null) index + 1 else index).toString() to 0xFF38BDF8.toInt()
            }
            markers.add(marker(place.shortName, place.coordinate).apply {
                snippet = place.name
                icon = BitmapDrawable(context.resources, waypointIcon(label, color, density))
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            })
        }

        val polylinePoints = prepared.orEmpty().flatten()
        resources.forEach { res ->
            val isFuel = res.category.contains("FUEL", ignoreCase = true)
            val label = if (isFuel) "FUEL" else "POI"
            val color = if (isFuel) 0xFFFB923C.toInt() else 0xFFF43F5E.toInt()

            val snappedCoord = if (polylinePoints.isNotEmpty()) {
                val closest = polylinePoints.minByOrNull { pt ->
                    val dist = FloatArray(1)
                    android.location.Location.distanceBetween(
                        res.coordinate.latitude, res.coordinate.longitude,
                        pt.latitude, pt.longitude,
                        dist
                    )
                    dist[0]
                }
                if (closest != null) {
                    val dist = FloatArray(1)
                    android.location.Location.distanceBetween(
                        res.coordinate.latitude, res.coordinate.longitude,
                        closest.latitude, closest.longitude,
                        dist
                    )
                    // If within 35 km corridor of polyline, project directly along route
                    if (dist[0] <= 35_000f) {
                        RouteCoordinate(closest.latitude, closest.longitude)
                    } else res.coordinate
                } else res.coordinate
            } else res.coordinate

            markers.add(marker(res.name, snappedCoord).apply {
                snippet = if (snappedCoord != res.coordinate) "${res.category} • On Route Track" else res.category
                icon = BitmapDrawable(context.resources, waypointIcon(label, color, density))
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            })
        }

        // Distinct North (▲ N) and South (▼ S) directional corridor markers
        val allCoordinates = places.map { it.coordinate } + resources.map { it.coordinate }
        if (allCoordinates.isNotEmpty()) {
            val northCoord = allCoordinates.maxByOrNull { it.latitude }
            val southCoord = allCoordinates.minByOrNull { it.latitude }

            if (northCoord != null) {
                markers.add(Marker(map).apply {
                    position = GeoPoint(northCoord.latitude, northCoord.longitude)
                    title = "North Directional Boundary"
                    snippet = "Corridor Northern Waypoint (Lat: ${String.format(Locale.ROOT, "%.4f", northCoord.latitude)})"
                    icon = BitmapDrawable(context.resources, waypointIcon("▲ N", 0xFFEF4444.toInt(), density))
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })
            }
            if (southCoord != null && southCoord != northCoord) {
                markers.add(Marker(map).apply {
                    position = GeoPoint(southCoord.latitude, southCoord.longitude)
                    title = "South Directional Boundary"
                    snippet = "Corridor Southern Waypoint (Lat: ${String.format(Locale.ROOT, "%.4f", southCoord.latitude)})"
                    icon = BitmapDrawable(context.resources, waypointIcon("▼ S", 0xFF3B82F6.toInt(), density))
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })
            }
        }

        map.overlays.addAll(markers)
        map.invalidate()
    }

    LaunchedEffect(map, prepared, places, activeLeg, focus) {
        val points = withContext(Dispatchers.Default) {
            activeLeg?.let { prepared?.getOrNull(it) }
                ?: prepared.orEmpty().flatten().ifEmpty { places.map { GeoPoint(it.coordinate.latitude, it.coordinate.longitude) } }
        }
        val bounds = withContext(Dispatchers.Default) {
            if (points.size > 1) BoundingBox.fromGeoPoints(points) else null
        }
        val cameraInset = (48 * context.resources.displayMetrics.density).toInt()
        map.post {
            if (!map.isAttachedToWindow) return@post
            when {
                focus != null -> {
                    map.controller.setZoom(14.0)
                    map.controller.setCenter(GeoPoint(focus.latitude, focus.longitude))
                }
                bounds != null -> map.zoomToBoundingBox(bounds, false, cameraInset)
                points.isNotEmpty() -> {
                    map.controller.setZoom(12.0)
                    map.controller.setCenter(points.first())
                }
            }
            map.invalidate()
        }
    }
}

@Composable
private fun MapCacheStatus(map: MapView, online: Boolean, modifier: Modifier) {
    var viewportRevision by remember(map) { mutableIntStateOf(0) }
    var coverage by remember(map) { mutableStateOf<Pair<Int, Int>?>(null) }

    DisposableEffect(map) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent): Boolean {
                viewportRevision++
                return false
            }

            override fun onZoom(event: ZoomEvent): Boolean {
                viewportRevision++
                return false
            }
        }
        val layout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> viewportRevision++ }
        map.addMapListener(listener)
        map.addOnLayoutChangeListener(layout)
        onDispose {
            map.removeMapListener(listener)
            map.removeOnLayoutChangeListener(layout)
        }
    }

    LaunchedEffect(map, viewportRevision, online) {
        coverage = null
        delay(200)
        if (!map.isLayoutOccurred || map.width == 0 || map.height == 0) return@LaunchedEffect
        val projection = map.projection
        val viewport = projection.getMercatorViewPort(RectL())
        val zoom = projection.zoomLevel
        val wrapX = map.isHorizontalMapRepetitionEnabled
        val wrapY = map.isVerticalMapRepetitionEnabled
        val indices = withContext(Dispatchers.Default) {
            val visible = mutableSetOf<Long>()
            object : TileLooper(wrapX, wrapY) {
                fun collect() = loop(zoom, viewport)

                override fun handleTile(tile: Long, x: Int, y: Int) {
                    visible.add(tile)
                }
            }.collect()
            visible
        }
        val writer = map.tileProvider.tileWriter ?: return@LaunchedEffect
        if (indices.isEmpty()) return@LaunchedEffect
        repeat(if (online) 4 else 1) { attempt ->
            if (attempt > 0) delay(1_800)
            val count = withContext(Dispatchers.IO) {
                try {
                    indices.count {
                        ensureActive()
                        writer.exists(topoTiles, it)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            } ?: return@LaunchedEffect
            coverage = count to indices.size
            if (count == indices.size) return@LaunchedEffect
        }
    }

    Surface(
        onClick = { viewportRevision++ },
        modifier = modifier,
        color = Navy800.copy(alpha = 0.96f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text("Offline tile cache", style = MaterialTheme.typography.labelSmall, color = SlateText)
            val measured = coverage
            Text(
                measured?.let { "${it.first}/${it.second} visible tiles saved" } ?: "Coverage unavailable",
                color = if (measured != null && measured.first == measured.second) EmeraldGreen else LightText,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

private fun waypointIcon(label: String, color: Int, density: Float): Bitmap {
    val isPill = label.length > 2
    val baseH = (28 * density).toInt().coerceAtLeast(28)
    val baseW = if (isPill) ((label.length * 10 + 18) * density).toInt().coerceAtLeast(baseH) else baseH
    val bitmap = Bitmap.createBitmap(baseW, baseH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val radius = baseH / 2f
    val rect = RectF(0f, 0f, baseW.toFloat(), baseH.toFloat())
    val innerRect = RectF(2f * density, 2f * density, baseW - 2f * density, baseH - 2f * density)

    // Dark outer border
    paint.color = 0xFF0B1220.toInt()
    canvas.drawRoundRect(rect, radius, radius, paint)

    // Inner vibrant body
    paint.color = color
    canvas.drawRoundRect(innerRect, radius - 2f * density, radius - 2f * density, paint)

    // Contrasting label text
    paint.color = if (color == 0xFF38BDF8.toInt() || color == 0xFF10B981.toInt() || color == 0xFFF59E0B.toInt() || color == 0xFFFB923C.toInt()) 0xFF0B1220.toInt() else 0xFFFFFFFF.toInt()
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = if (isPill) baseH * 0.42f else baseH * 0.50f
    paint.isFakeBoldText = true
    canvas.drawText(label, baseW / 2f, baseH / 2f - (paint.ascent() + paint.descent()) / 2, paint)
    return bitmap
}

private fun Polyline.applyStageStyle(index: Int, activeLeg: Int?) {
    outlinePaint.isAntiAlias = true
    outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
    outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
    val isSelected = activeLeg == index
    val isDefaultAll = activeLeg == null
    outlinePaint.color = when {
        isSelected -> 0xFFD4F63D.toInt() // Expedition Lime for active selected stage
        isDefaultAll -> 0xFF38BDF8.toInt() // Sky Blue for full route
        else -> 0xFF475569.toInt() // Dimmed slate for inactive stages
    }
    outlinePaint.strokeWidth = when {
        isSelected -> 14f
        isDefaultAll -> 11f
        else -> 7f
    }
}