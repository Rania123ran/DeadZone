package com.deadzone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deadzone.app.ui.DeadZoneViewModel
import com.deadzone.app.ui.components.AppCard
import com.deadzone.app.ui.components.SectionTitle
import com.deadzone.app.ui.components.StatusBadge
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.ConnectivityState
import com.deadzone.core.domain.model.Fact

@Composable
fun HomeScreen(
    core: DeadZoneCore,
    viewModel: DeadZoneViewModel,
    onNavigateToAssistant: () -> Unit,
    onNavigateToRoute: () -> Unit,
    onNavigateToTrips: () -> Unit,
    onNavigateToOffline: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val connectivity by core.connectivity.collectAsState(initial = ConnectivityState.OFFLINE)
    val tripId = viewModel.activeTripId.value
    val facts by core.observeFacts(tripId).collectAsState(initial = emptyList())
    val queue by core.observeQueue(tripId).collectAsState(initial = emptyList())

    val scrollState = rememberScrollState()

    // Deterministic readiness checklist computed from real Room facts
    val hasTransport = facts.any { it.kind == Fact.Kind.TICKET || it.kind == Fact.Kind.TRANSIT }
    val hasHotel = facts.any { it.kind == Fact.Kind.HOTEL }
    val hasEmergency = facts.any { it.kind == Fact.Kind.EMERGENCY }
    val hasPack = facts.any { it.kind == Fact.Kind.PACK }

    val readinessScore = listOf(hasTransport, hasHotel, hasEmergency, hasPack, facts.size >= 3).count { it }
    val readinessPercent = (readinessScore / 5f * 100).toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1318))
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App Header with Connectivity State and Direct Access to Sync & Diagnostics
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DeadZone Co-Pilot",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = LightText
                )
                Text(
                    text = "Offline-First Hybrid Travel Companion",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateText
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Sync Queue Shortcut
                IconButton(
                    onClick = onNavigateToOffline,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF161F26), CircleShape)
                        .border(1.dp, Color(0xFF22313D), CircleShape)
                ) {
                    BadgedBox(
                        badge = {
                            if (queue.isNotEmpty()) {
                                Badge(containerColor = AmberWarning) {
                                    Text("${queue.size}", fontSize = 9.sp, color = Color.Black)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sync Queue",
                            tint = if (queue.isNotEmpty()) AmberWarning else SlateText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Diagnostics Shortcut
                IconButton(
                    onClick = onNavigateToSettings,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF161F26), CircleShape)
                        .border(1.dp, Color(0xFF22313D), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings & Diagnostics",
                        tint = SlateText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Live Connectivity Strip
        val (connText, connColor, connBg) = when (connectivity) {
            ConnectivityState.ONLINE -> Triple("ONLINE (Internet Restored)", EmeraldGreen, EmeraldBg)
            ConnectivityState.WEAK -> Triple("WEAK SIGNAL (Probing...)", AmberWarning, AmberBg)
            ConnectivityState.OFFLINE -> Triple("DEAD ZONE (No Signal)", RedError, RedBg)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161F26), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF22313D), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                        .background(connColor, CircleShape)
                )
                Text(
                    text = connText,
                    color = LightText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            StatusBadge(
                label = connectivity.name,
                containerColor = connBg,
                contentColor = connColor
            )
        }

        // Hero Dark-Terrain Trip Card
        val activeTrip = viewModel.availableTrips.find { it.id == tripId }
            ?: viewModel.availableTrips.first()

        AppCard(
            backgroundColor = Color(0xFF121B22),
            borderColor = Color(0xFF22313D)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    label = "ACTIVE EXPEDITION",
                    containerColor = Color(0xFF1E3A8A),
                    contentColor = BluePrimary
                )
                Text(text = activeTrip.dates, color = SlateText, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = activeTrip.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LightText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = activeTrip.description,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateText,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateToAssistant,
                    modifier = Modifier.weight(1.2f),
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ask Travel AI", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onNavigateToRoute,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22313D)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LightText)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldGreen)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Terrain Map")
                }
            }
        }

        // Deterministic Trip Readiness Checklist (Computed from Room Facts)
        AppCard(
            backgroundColor = Color(0xFF121B22),
            borderColor = Color(0xFF22313D)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(
                    title = "Pre-Flight Readiness",
                    subtitle = "Computed from actual Room database facts"
                )
                StatusBadge(
                    label = "$readinessPercent% READY",
                    containerColor = if (readinessPercent >= 80) EmeraldBg else AmberBg,
                    contentColor = if (readinessPercent >= 80) EmeraldGreen else AmberWarning
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { readinessScore / 5f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = if (readinessPercent >= 80) EmeraldGreen else AmberWarning,
                trackColor = Color(0xFF161F26),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadinessCheckItem(
                    label = "Transport tickets & seat numbers cached",
                    isReady = hasTransport
                )
                ReadinessCheckItem(
                    label = "Hotel vouchers & check-in times stored",
                    isReady = hasHotel
                )
                ReadinessCheckItem(
                    label = "Last fuel stop (Tandi) & reserves verified",
                    isReady = hasPack
                )
                ReadinessCheckItem(
                    label = "Official emergency numbers (112, 1077) indexed",
                    isReady = hasEmergency
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onNavigateToTrips,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22313D)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LightText)
            ) {
                Icon(Icons.Default.Luggage, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberWarning)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Manage Travel Pack (${facts.size} Facts)")
            }
        }

        // Pending Sync Queue Card (if any pending)
        if (queue.isNotEmpty()) {
            AppCard(
                backgroundColor = Color(0xFF1E1710),
                borderColor = Color(0xFF78350F)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.HourglassTop, contentDescription = null, tint = AmberWarning)
                        Text(
                            text = "${queue.size} Questions Queued Offline",
                            fontWeight = FontWeight.Bold,
                            color = LightText,
                            fontSize = 14.sp
                        )
                    }
                    Button(
                        onClick = onNavigateToOffline,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Flush Queue", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Questions requiring live telemetry will flush in ONE batched request upon internet reconnection.",
                    color = SlateText,
                    fontSize = 12.sp
                )
            }
        }

        // Next Itinerary Milestone Card
        val currentIndex = viewModel.currentCheckpointIndex.intValue
        val nextCheckpoint = if (currentIndex + 1 < viewModel.checkpoints.size) {
            viewModel.checkpoints[currentIndex + 1]
        } else {
            null
        }

        AppCard(
            backgroundColor = Color(0xFF121B22),
            borderColor = Color(0xFF22313D)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Navigation, contentDescription = null, tint = EmeraldGreen)
                Spacer(modifier = Modifier.width(8.dp))
                SectionTitle(
                    title = "Next Itinerary Milestone",
                    subtitle = if (nextCheckpoint != null) "Stage ${currentIndex + 2} of ${viewModel.checkpoints.size}" else "Expedition Terminus"
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (nextCheckpoint != null) {
                Text(
                    text = "${nextCheckpoint.name} (${nextCheckpoint.elevation}, ${nextCheckpoint.distanceKm})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = LightText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = nextCheckpoint.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateText
                )
            } else {
                Text(
                    text = "All expedition checkpoints traversed successfully! Arrived safely at Leh terminus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldGreen
                )
            }
        }
    }
}

@Composable
private fun ReadinessCheckItem(label: String, isReady: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (isReady) EmeraldGreen else SlateText,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (isReady) LightText else SlateText
        )
    }
}
