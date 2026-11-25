package com.deadzone.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.Paint
import android.location.Location
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Stages", "Stops", "Resources").forEach { section ->
                                FilterChip(
                                    selected = sheetSection == section,
                                    onClick = { sheetSection = section; scope.launch { plan.expand() } },
                                    label = { Text(section) }
                                )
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
                                        Surface(
                                            onClick = {
                                                activeLeg = index
                                                mapFocus = null
                                                scope.launch { plan.partialExpand() }
                                            },
                                            color = if (selected) Color(0xFF153456) else Navy700,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("${index + 1}", color = if (selected) Color(0xFF67E8F9) else SlateText, fontWeight = FontWeight.Bold)
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text("${labels[index]} → ${labels[index + 1]}", fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        listOfNotNull(formatDistance(leg.meters), leg.durationSeconds?.let(::formatDuration)).joinToString(" · "),
                                                        color = SlateText,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                if (selected) Icon(Icons.Default.CheckCircle, "Selected segment", tint = Color(0xFF67E8F9))
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Row {
                                    TextButton(onClick = onNavigateToPack) { Text("View pack") }
                                    TextButton(onClick = { onAskAi("What is my planned itinerary and the order of my stops?") }) { Text("Ask AI") }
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
                        RouteMetric("Stops", stops.size.toString(), Modifier.weight(1f))
                        RouteMetric("OSRM estimate", route?.estimatedDurationSeconds?.let(::formatDuration), Modifier.weight(1.2f))
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    RoadMap(route, stops, resources, activeLeg, mapFocus, canLoadResources, Modifier.fillMaxSize())
                    FilledTonalIconButton(
                        onClick = {
                            if (!fullscreen && plan.targetValue == SheetValue.Expanded) scope.launch { plan.partialExpand() }
                            onFullscreenChange(!fullscreen)
                        },
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Navy800, contentColor = LightText)
                    ) {
                        Icon(
                            if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            if (fullscreen) "Exit full-screen map" else "Full-screen map",
                            tint = LightText
                        )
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
    modifier: Modifier
) {
    val context = LocalContext.current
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

    Box(modifier.clipToBounds()) {
        AndroidView(factory = { map }, modifier = Modifier.matchParentSize().clipToBounds())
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

    LaunchedEffect(map, places, resources) {
        map.overlays.removeAll(markers.toSet())
        markers.clear()
        fun marker(name: String, coordinate: RouteCoordinate) = Marker(map).apply {
            position = GeoPoint(coordinate.latitude, coordinate.longitude)
            title = name
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
        places.forEachIndexed { index, place ->
            val (label, color) = when {
                route != null && index == 0 -> "O" to 0xFF34D399.toInt()
                route != null && index == places.lastIndex -> "D" to 0xFFFBBF24.toInt()
                else -> (if (route == null) index + 1 else index).toString() to 0xFF38BDF8.toInt()
            }
            markers.add(marker(place.shortName, place.coordinate).apply {
                snippet = place.name
                icon = BitmapDrawable(context.resources, waypointIcon(label, color, context.resources.displayMetrics.density))
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            })
        }
        resources.forEach { markers.add(marker(it.name, it.coordinate)) }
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
    val size = (32 * density).toInt().coerceAtLeast(32)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val center = size / 2f
    paint.color = 0xFF0B1220.toInt()
    canvas.drawCircle(center, center, center, paint)
    paint.color = color
    canvas.drawCircle(center, center, center * 0.82f, paint)
    paint.color = 0xFF0B1220.toInt()
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = size * 0.46f
    paint.isFakeBoldText = true
    canvas.drawText(label, center, center - (paint.ascent() + paint.descent()) / 2, paint)
    return bitmap
}

private fun Polyline.applyStageStyle(index: Int, activeLeg: Int?) {
    outlinePaint.color = if (activeLeg == null || activeLeg == index) 0xFF38BDF8.toInt() else 0xFF475569.toInt()
    outlinePaint.strokeWidth = if (activeLeg == index) 9f else 5f
}