package com.deadzone.app.ui.screens

import androidx.compose.foundation.background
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
import com.deadzone.app.ui.components.AppCard
import com.deadzone.app.ui.components.SectionTitle
import com.deadzone.app.ui.components.StatusBadge
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.ConnectivityState

@Composable
fun HomeScreen(
    core: DeadZoneCore,
    onNavigateToAssistant: () -> Unit,
    onNavigateToTrips: () -> Unit,
    onNavigateToOffline: () -> Unit
) {
    val connectivity by core.connectivity.collectAsState(initial = ConnectivityState.OFFLINE)
    val tripId = "manali-leh-2026"
    val facts by core.observeFacts(tripId).collectAsState(initial = emptyList())
    val queue by core.observeQueue(tripId).collectAsState(initial = emptyList())

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App Header with Connectivity State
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

            // Real Connectivity Badge from core probe
            val (connText, connColor, connBg) = when (connectivity) {
                ConnectivityState.ONLINE -> Triple("Online", EmeraldGreen, EmeraldBg)
                ConnectivityState.WEAK -> Triple("Weak Signal", AmberWarning, AmberBg)
                ConnectivityState.OFFLINE -> Triple("Dead Zone", RedError, RedBg)
            }

            Row(
                modifier = Modifier
                    .background(connBg, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(connColor, CircleShape)
                )
                Text(
                    text = connText,
                    color = connColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Active Trip Card
        AppCard {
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
                Text(text = "June 12 - 18, 2026", color = SlateText, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Manali to Leh Himalayan Traverse",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LightText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Manali ISBT → Atal Tunnel → Keylong → Sarchu → Karu → Leh",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateText
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onNavigateToAssistant,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.QuestionAnswer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ask Co-Pilot")
                }
                OutlinedButton(
                    onClick = onNavigateToTrips,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyBorder)
                ) {
                    Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Trip Details", color = LightText)
                }
            }
        }

        // Offline Readiness Snapshot
        AppCard {
            SectionTitle(
                title = "Dead-Zone Readiness",
                subtitle = "Pre-flight facts and offline verification"
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Verified Facts in DB", color = SlateText, fontSize = 12.sp)
                    Text(
                        text = "${facts.size} facts",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (facts.isNotEmpty()) EmeraldGreen else AmberWarning
                    )
                }
                Column {
                    Text("Queued Questions", color = SlateText, fontSize = 12.sp)
                    Text(
                        text = "${queue.size} pending",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (queue.isEmpty()) SlateText else AmberWarning
                    )
                }
                Column {
                    Text("Engine Mode", color = SlateText, fontSize = 12.sp)
                    Text(
                        text = "Hybrid Nano 4",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BluePrimary
                    )
                }
            }
        }

        // Next Milestone / Step
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Navigation, contentDescription = null, tint = EmeraldGreen)
                Spacer(modifier = Modifier.width(8.dp))
                SectionTitle(
                    title = "Next Itinerary Milestone",
                    subtitle = "Day 1 Departure"
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "HRTC Morning Express Bus departs 06:00 AM from Manali ISBT (Seat 14B) via Atal Tunnel to Keylong.",
                style = MaterialTheme.typography.bodyMedium,
                color = LightText
            )
        }

        // Quick Actions Grid
        SectionTitle(title = "Quick Actions")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = onNavigateToAssistant,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Navy700)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Icon(Icons.Default.QuestionAnswer, contentDescription = null, tint = BluePrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Ask Co-Pilot", color = LightText, fontSize = 12.sp)
                }
            }

            FilledTonalButton(
                onClick = onNavigateToOffline,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Navy700)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, tint = EmeraldGreen)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Offline Center", color = LightText, fontSize = 12.sp)
                }
            }

            FilledTonalButton(
                onClick = onNavigateToTrips,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Navy700)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Luggage, contentDescription = null, tint = AmberWarning)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Pre-Flight Pack", color = LightText, fontSize = 12.sp)
                }
            }
        }
    }
}
