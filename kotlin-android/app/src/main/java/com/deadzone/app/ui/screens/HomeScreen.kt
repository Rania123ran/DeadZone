package com.deadzone.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deadzone.app.ui.DeadZoneViewModel
import com.deadzone.app.ui.components.AppCard
import com.deadzone.app.ui.components.SectionTitle
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.ConnectivityState
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.domain.model.FactCategory

@Composable
fun HomeScreen(
    core: DeadZoneCore,
    viewModel: DeadZoneViewModel,
    onNavigateToAssistant: () -> Unit,
    onNavigateToRoute: () -> Unit,
    onNavigateToTrips: () -> Unit,
    onCreateTrip: () -> Unit,
    onNavigateToOffline: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val connectivity by core.connectivity.collectAsState(initial = ConnectivityState.OFFLINE)
    val tripId by viewModel.selectedTrip.collectAsState()
    val tripEntities by core.observeTrips().collectAsState(initial = emptyList())
    val tripEntity = tripEntities.firstOrNull { it.id == tripId }
    val tripMode = tripEntity?.travelMode?.ifBlank { "Bike" } ?: "Bike"
    val facts by remember(core, tripId) { core.observeFacts(tripId) }.collectAsState(initial = emptyList())
    val queue by core.observeQueue(tripId).collectAsState(initial = emptyList())
    val stops by remember(core, tripId) { core.routes.observeStops(tripId) }.collectAsState(initial = emptyList())

    val scrollState = rememberScrollState()

    // Real category counts computed dynamically from Room facts & stops
    val transportCount = remember(facts) {
        facts.count { it.category == FactCategory.TRANSPORT || it.kind == Fact.Kind.TICKET || it.kind == Fact.Kind.TRANSIT }
    }
    val hotelCount = remember(facts) {
        facts.count { it.category == FactCategory.ACCOMMODATION || it.kind == Fact.Kind.HOTEL }
    }
    val routeStopsCount = remember(facts, stops) {
        val waypointFacts = facts.count { it.category == FactCategory.ROUTE_WAYPOINT || it.kind == Fact.Kind.ITINERARY }
        maxOf(waypointFacts, stops.size)
    }
    val fuelCount = remember(facts) {
        facts.count { it.category == FactCategory.FUEL }
    }
    val medicalCount = remember(facts) {
        facts.count { it.category == FactCategory.MEDICAL || it.category == FactCategory.EMERGENCY || it.kind == Fact.Kind.EMERGENCY }
    }

    val hasTransport = transportCount > 0
    val hasHotel = hotelCount > 0
    val hasFuel = fuelCount > 0
    val hasRoute = routeStopsCount > 0 || stops.isNotEmpty()

    val readinessPercentage = remember(facts, stops, hasTransport, hasHotel, hasFuel) {
        var score = 0
        if (facts.isNotEmpty()) score += 30
        if (hasTransport || hasHotel) score += 25
        if (hasFuel || medicalCount > 0) score += 25
        if (hasRoute) score += 20
        score.coerceIn(0, 100)
    }

    val activeTrip = viewModel.availableTrips.find { it.id == tripId }
        ?: viewModel.availableTrips.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy900)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. BRAND HEADER: Dual-Color "DeadZone Co-Pilot" + Bell with Red Dot & Settings Gear
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DeadZoneMountainLogo(modifier = Modifier.size(38.dp, 34.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "DeadZone ",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Co-Pilot",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ExpeditionLime
                        )
                    }
                    Text(
                        text = "Offline-First Hybrid Travel Companion",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText,
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Bell with Red Dot for Queued questions / Alerts
                IconButton(
                    onClick = onNavigateToOffline,
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color(0xFF131D2A), CircleShape)
                        .border(1.dp, Color(0xFF22354E), CircleShape)
                ) {
                    BadgedBox(
                        badge = {
                            if (queue.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(RedError, CircleShape)
                                )
                            }
                        }
                    ) {
                        NotificationBellIcon(modifier = Modifier.size(18.dp), tint = Color.White)
                    }
                }

                // Settings Gear
                IconButton(
                    onClick = onNavigateToSettings,
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color(0xFF131D2A), CircleShape)
                        .border(1.dp, Color(0xFF22354E), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 2. CONNECTIVITY PILL: "Online • Ready to Sync" with Cellular Bars & Chevron
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigateToOffline() },
            color = Color(0xFF101B26),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                1.dp,
                if (connectivity == ConnectivityState.ONLINE) ExpeditionLime.copy(alpha = 0.35f) else Color(0xFF22354E)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                if (connectivity == ConnectivityState.ONLINE) ExpeditionLime else RedError,
                                CircleShape
                            )
                    )
                    Text(
                        text = if (connectivity == ConnectivityState.ONLINE) "Online • Ready to Sync" else "Offline • Dead Zone Active",
                        color = if (connectivity == ConnectivityState.ONLINE) ExpeditionLime else LightText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SignalBars(
                        bars = if (connectivity == ConnectivityState.ONLINE) 3 else 0,
                        color = if (connectivity == ConnectivityState.ONLINE) ExpeditionLime else SlateText
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SlateText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 3. ACTIVE TRIP HERO CARD (Mountain & Motorcycle Imagery with Dark Scrim)
        if (activeTrip != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF111A29))
                    .border(1.dp, Color(0xFF22354E), RoundedCornerShape(18.dp))
            ) {
                // Realistic Scenic Mountain Terrain Background with Dark Gradient Scrim
                MountainHighwayBackground(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(18.dp))
                )

                // Foreground Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    var tripDropdownExpanded by remember { mutableStateOf(false) }

                    // "+ Active Trip" Green Pill Badge
                    Surface(
                        color = Color(0xFF173822),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ExpeditionLime.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = ExpeditionLime,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Active Trip",
                                color = ExpeditionLime,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Large Trip Title "Manali → Leh" with Switcher Dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { tripDropdownExpanded = true }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val routeDisplay = listOf(activeTrip.origin, activeTrip.destination)
                                .filter { it.isNotBlank() }
                                .joinToString(" → ")
                                .ifBlank { activeTrip.title }

                            Text(
                                text = routeDisplay,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Switch Trip",
                                tint = ExpeditionLime,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = tripDropdownExpanded,
                            onDismissRequest = { tripDropdownExpanded = false }
                        ) {
                            viewModel.availableTrips.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.title,
                                            fontWeight = if (option.id == tripId) FontWeight.Bold else FontWeight.Normal,
                                            color = if (option.id == tripId) ExpeditionLime else Color.Unspecified
                                        )
                                    },
                                    onClick = {
                                        viewModel.selectTrip(option.id)
                                        tripDropdownExpanded = false
                                    }
                                )
                            }
                            HorizontalDivider(color = Color(0xFF22354E))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "+ Create New Trip",
                                        fontWeight = FontWeight.Bold,
                                        color = ExpeditionLime
                                    )
                                },
                                onClick = {
                                    tripDropdownExpanded = false
                                    onCreateTrip()
                                }
                            )
                        }
                    }

                    // Dates & Vehicle Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = SlateText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = activeTrip.dates,
                                color = SlateText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = SlateText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = tripMode,
                                color = SlateText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Readiness Check Lines: "Trip Pack Ready" and "Offline AI Ready"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = ExpeditionLime,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Trip Pack Ready",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = "${facts.size} facts",
                            color = SlateText,
                            fontSize = 12.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = ExpeditionLime,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Offline AI Ready",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Surface(
                            color = Color(0xFF173822),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ExpeditionLime.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "On Device",
                                color = ExpeditionLime,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Primary (Ask Travel AI) and Secondary (View Route) CTAs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onNavigateToAssistant,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(44.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ExpeditionLime,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ask Travel AI",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.Black,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.Black
                            )
                        }

                        Button(
                            onClick = onNavigateToRoute,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1B2838).copy(alpha = 0.90f),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color(0xFF2C3E55)),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "View Route",
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // 4. TRAVEL PACK OVERVIEW CARD: Luggage Icon, "12 facts saved" & 6 Horizontal Mini Tiles
        AppCard(
            backgroundColor = Color(0xFF111A29),
            borderColor = Color(0xFF22354E)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Luggage,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Travel Pack Overview",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
                Text(
                    text = "${facts.size} facts saved",
                    color = ExpeditionLime,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { onNavigateToTrips() }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Single Row of 6 Mini Icon Tiles matching the design
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TravelPackMiniTile(
                    label = "Transport",
                    icon = Icons.Default.Luggage,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToTrips
                )
                TravelPackMiniTile(
                    label = "Hotels",
                    icon = Icons.Default.Home,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToTrips
                )
                TravelPackMiniTile(
                    label = "Route",
                    icon = Icons.Default.Place,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToRoute
                )
                TravelPackMiniTile(
                    label = "Fuel",
                    icon = Icons.Default.LocalGasStation,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToRoute
                )
                TravelPackMiniTile(
                    label = "Medical",
                    icon = Icons.Default.Emergency,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToTrips
                )
                TravelPackMiniTile(
                    label = "More",
                    icon = Icons.Default.Info,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToTrips
                )
            }
        }

        // 5. ALERT BANNER: Queued Questions (shown dynamically when queue has items)
        if (queue.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF271A0B),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF92400E))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "${queue.size} questions waiting for connection",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Will be checked when internet returns",
                                color = SlateText,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Button(
                        onClick = onNavigateToOffline,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color(0xFFF59E0B)
                        ),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("View Queue", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 6. YOUR READINESS CHECKLIST CARD: Circular Gauge + 4 Checklist Items
        AppCard(
            backgroundColor = Color(0xFF111A29),
            borderColor = Color(0xFF22354E)
        ) {
            Text(
                text = "Your Readiness Checklist",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Neon Lime Circular Progress Gauge
                CircularReadinessGauge(percentage = readinessPercentage)

                // 4 Real Checklist Items matching design
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ChecklistRowItem(label = "Trip information saved", checked = facts.isNotEmpty())
                    ChecklistRowItem(label = "Offline pack prepared", checked = readinessPercentage >= 50)
                    ChecklistRowItem(label = "Emergency contacts added", checked = medicalCount > 0)
                    ChecklistRowItem(label = "Route intelligence ready", checked = hasRoute)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun ChecklistRowItem(label: String, checked: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (checked) ExpeditionLime else SlateText.copy(alpha = 0.45f),
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (checked) LightText else SlateText,
            fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal
        )
    }
}

@Composable
private fun TravelPackMiniTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = Color(0xFF152130),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF22354E))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = LightText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = SlateText,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CircularReadinessGauge(
    percentage: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(68.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 6.dp.toPx()
            val radius = (size.minDimension - strokeW) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Background Track
            drawCircle(
                color = Color(0xFF1E2D3D),
                radius = radius,
                center = center,
                style = Stroke(width = strokeW)
            )

            // Active Neon Lime Progress Arc
            val sweepAngle = 360f * (percentage / 100f)
            drawArc(
                brush = Brush.sweepGradient(listOf(ExpeditionLime, Color(0xFF10B981), ExpeditionLime)),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$percentage%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
    }
}

@Composable
private fun SignalBars(bars: Int = 3, color: Color = ExpeditionLime, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(Modifier.width(3.dp).height(5.dp).background(if (bars >= 1) color else SlateText.copy(alpha = 0.3f), RoundedCornerShape(1.dp)))
        Box(Modifier.width(3.dp).height(8.dp).background(if (bars >= 2) color else SlateText.copy(alpha = 0.3f), RoundedCornerShape(1.dp)))
        Box(Modifier.width(3.dp).height(12.dp).background(if (bars >= 3) color else SlateText.copy(alpha = 0.3f), RoundedCornerShape(1.dp)))
    }
}

@Composable
private fun DeadZoneMountainLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Outer white mountain outline
        val whiteMountain = Path().apply {
            moveTo(w * 0.05f, h * 0.90f)
            lineTo(w * 0.35f, h * 0.15f)
            lineTo(w * 0.65f, h * 0.90f)
        }
        drawPath(
            path = whiteMountain,
            color = Color.White,
            style = Stroke(width = 3f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Green peak overlay
        val greenPeak = Path().apply {
            moveTo(w * 0.40f, h * 0.90f)
            lineTo(w * 0.68f, h * 0.35f)
            lineTo(w * 0.95f, h * 0.90f)
        }
        drawPath(
            path = greenPeak,
            color = ExpeditionLime,
            style = Stroke(width = 3f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Center snow ridge line
        val ridge = Path().apply {
            moveTo(w * 0.35f, h * 0.15f)
            lineTo(w * 0.38f, h * 0.65f)
        }
        drawPath(
            path = ridge,
            color = Color.White.copy(alpha = 0.6f),
            style = Stroke(width = 2f * density, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun NotificationBellIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Bell Body
        val bell = Path().apply {
            moveTo(w * 0.5f, h * 0.15f)
            cubicTo(w * 0.35f, h * 0.25f, w * 0.25f, h * 0.45f, w * 0.25f, h * 0.65f)
            lineTo(w * 0.18f, h * 0.78f)
            lineTo(w * 0.82f, h * 0.78f)
            lineTo(w * 0.75f, h * 0.65f)
            cubicTo(w * 0.75f, h * 0.45f, w * 0.65f, h * 0.25f, w * 0.5f, h * 0.15f)
            close()
        }
        drawPath(path = bell, color = tint, style = Stroke(width = 1.8f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Clapper
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.42f, h * 0.80f),
            size = Size(w * 0.16f, h * 0.12f)
        )
    }
}

@Composable
private fun MountainHighwayBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Deep blue sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF162942),
                    Color(0xFF0F1B2B),
                    Color(0xFF0A111C)
                )
            )
        )

        // Distant Majestic Mountain Peaks
        val distantPeaks = Path().apply {
            moveTo(0f, h * 0.65f)
            lineTo(w * 0.18f, h * 0.40f)
            lineTo(w * 0.36f, h * 0.55f)
            lineTo(w * 0.60f, h * 0.25f)
            lineTo(w * 0.78f, h * 0.48f)
            lineTo(w * 0.92f, h * 0.35f)
            lineTo(w, h * 0.50f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = distantPeaks,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF2A486C).copy(alpha = 0.50f),
                    Color(0xFF132030).copy(alpha = 0.85f)
                )
            )
        )

        // Foreground rugged ridgeline
        val foregroundRidge = Path().apply {
            moveTo(0f, h * 0.78f)
            lineTo(w * 0.25f, h * 0.48f)
            lineTo(w * 0.46f, h * 0.64f)
            lineTo(w * 0.70f, h * 0.38f)
            lineTo(w * 0.85f, h * 0.58f)
            lineTo(w, h * 0.44f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = foregroundRidge,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF3B6394).copy(alpha = 0.35f),
                    Color(0xFF0B121C).copy(alpha = 0.95f)
                )
            )
        )

        // Subtle winding road perspective curve
        val road = Path().apply {
            moveTo(w * 0.52f, h * 0.68f)
            quadraticTo(w * 0.60f, h * 0.82f, w * 0.75f, h)
            lineTo(w * 0.88f, h)
            quadraticTo(w * 0.68f, h * 0.82f, w * 0.58f, h * 0.68f)
            close()
        }
        drawPath(
            path = road,
            color = Color(0xFF1B2A3B).copy(alpha = 0.40f)
        )

        // Dark expedition scrim overlay for crisp high contrast
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0B1220).copy(alpha = 0.60f),
                    Color(0xFF0B1220).copy(alpha = 0.30f),
                    Color(0xFF0B1220).copy(alpha = 0.94f)
                )
            )
        )
    }
}
