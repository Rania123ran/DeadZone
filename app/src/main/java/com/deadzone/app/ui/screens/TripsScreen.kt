package com.deadzone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.deadzone.core.domain.model.*
import kotlinx.coroutines.launch

@Composable
fun TripsScreen(
    core: DeadZoneCore,
    tripId: String = "manali-leh-2026"
) {
    val coroutineScope = rememberCoroutineScope()
    val facts by core.observeFacts(tripId).collectAsState(initial = emptyList())
    var isBuildingPack by remember { mutableStateOf(false) }
    var packStatusMessage by remember { mutableStateOf<String?>(null) }

    // Dialog state for adding custom fact
    var showAddFactDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf(Fact.Kind.PACK) }

    val sampleTrip = remember {
        TripData(
            tripId = tripId,
            title = "Manali to Leh Himalayan Traverse",
            transports = listOf(
                TransportEntry(
                    carrier = "HRTC",
                    type = "Morning Express Bus",
                    fromLocation = "Manali ISBT",
                    toLocation = "Keylong",
                    departureTime = "06:00 AM",
                    arrivalTime = "11:30 AM",
                    seatNumber = "14B",
                    bookingReference = "HRTC-88392",
                    notes = "Travels via Atal Tunnel."
                )
            ),
            hotels = listOf(
                HotelEntry(
                    hotelName = "Hotel Dekyid",
                    location = "Keylong",
                    checkInDate = "June 12, 2026",
                    checkInTime = "14:00",
                    checkOutTime = "10:00",
                    bookingReference = "DK-9021",
                    mealPlan = "Breakfast included from 07:00 AM",
                    notes = "Luggage drop permitted from 10:00 AM."
                )
            ),
            itineraryItems = listOf(
                ItineraryEntry(
                    dayNumber = 1,
                    date = "June 12, 2026",
                    activity = "Manali to Keylong bus journey and acclimatization",
                    checkpoint = "Koksar Police Checkpost"
                )
            ),
            emergencyContacts = listOf(
                EmergencyContactEntry(
                    name = "Himachal Disaster Management Authority",
                    roleOrPost = "State Emergency Operations Centre",
                    phoneNumber = "1077",
                    locationHint = "Regional control-room numbers vary by district — verify locally. Last verified: Nov 2026"
                ),
                EmergencyContactEntry(
                    name = "National Emergency Helpline",
                    roleOrPost = "Police & Ambulance Central",
                    phoneNumber = "112",
                    locationHint = "Regional control-room numbers vary by district — verify locally. Last verified: Nov 2026"
                )
            )
        )
    }

    // Auto-seed sample trip facts if Room database is empty
    LaunchedEffect(Unit) {
        if (facts.isEmpty()) {
            core.buildFactsFromTrip(sampleTrip)
        }
    }

    // Add Custom Fact Dialog
    if (showAddFactDialog) {
        AlertDialog(
            onDismissRequest = { showAddFactDialog = false },
            title = { Text("Add Trip Fact / Note", color = LightText, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Title (e.g. Oxygen Cylinder Check)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LightText,
                            unfocusedTextColor = LightText,
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = NavyBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Category:", color = SlateText, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(Fact.Kind.PACK, Fact.Kind.HOTEL, Fact.Kind.TICKET, Fact.Kind.EMERGENCY).forEach { kind ->
                            FilterChip(
                                selected = selectedKind == kind,
                                onClick = { selectedKind = kind },
                                label = { Text(kind.name, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BluePrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        label = { Text("Content / Quote") },
                        placeholder = { Text("Exact details to be indexed by BM25 and verified offline...", color = SlateText, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LightText,
                            unfocusedTextColor = LightText,
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = NavyBorder
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank() && newContent.isNotBlank()) {
                            coroutineScope.launch {
                                core.addFact(tripId, newTitle, selectedKind, newContent)
                                packStatusMessage = "✅ Added '$newTitle' directly to offline Room DB!"
                                newTitle = ""
                                newContent = ""
                                showAddFactDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    enabled = newTitle.isNotBlank() && newContent.isNotBlank()
                ) {
                    Text("Save Fact")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFactDialog = false }) {
                    Text("Cancel", color = SlateText)
                }
            },
            containerColor = Navy800
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy900)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Trip Vault & Pre-Flight",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = LightText
                    )
                    Text(
                        text = "Verified offline facts stored in Room DB",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateText
                    )
                }

                StatusBadge(
                    label = "${facts.size} FACTS",
                    containerColor = EmeraldBg,
                    contentColor = EmeraldGreen
                )
            }
        }

        // Expedition Summary Card
        item {
            AppCard {
                SectionTitle(
                    title = sampleTrip.title,
                    subtitle = "June 12 - 18, 2026 (7 Stages)"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "High-altitude Himalayan route crossing Rohtang / Atal Tunnel, Baralacha La, Tanglang La. Pre-flight packs ensure fuel, medical posts, and permits are cached before entering the dead zone.",
                    color = SlateText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            isBuildingPack = true
                            coroutineScope.launch {
                                try {
                                    val items = core.buildPack(
                                        tripId = tripId,
                                        routeDescription = "Manali to Leh Highway via Atal Tunnel, Keylong, Tandi, Sarchu, Karu"
                                    )
                                    packStatusMessage = "✅ Cached ${items.size} verified route facts into Room database!"
                                } catch (t: Throwable) {
                                    packStatusMessage = "Notice: ${t.message}"
                                } finally {
                                    isBuildingPack = false
                                }
                            }
                        },
                        enabled = !isBuildingPack,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isBuildingPack) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Building Pack...")
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Build Pack")
                        }
                    }

                    Button(
                        onClick = { showAddFactDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Fact")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        coroutineScope.launch {
                            core.buildFactsFromTrip(sampleTrip)
                            packStatusMessage = "Re-initialized base trip documents."
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyBorder)
                ) {
                    Text("Reset Base Docs", color = LightText)
                }

                packStatusMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = EmeraldGreen, fontSize = 12.sp)
                }
            }
        }

        // Room Database Facts List
        item {
            SectionTitle(
                title = "Persisted Offline Facts (${facts.size})",
                subtitle = "Indexed by BM25 for offline keyword & synonym retrieval"
            )
        }

        items(facts, key = { it.id }) { fact ->
            AppCard(
                backgroundColor = Navy800,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val (badgeText, badgeColor, badgeBg) = when (fact.kind) {
                        Fact.Kind.TICKET -> Triple("TICKET", BluePrimary, Color(0xFF1E3A8A))
                        Fact.Kind.HOTEL -> Triple("HOTEL", EmeraldGreen, EmeraldBg)
                        Fact.Kind.TRANSIT -> Triple("TRANSIT", BluePrimary, Color(0xFF1E3A8A))
                        Fact.Kind.ITINERARY -> Triple("ITINERARY", SlateText, Navy700)
                        Fact.Kind.PACK -> Triple("PACK ADVISORY", AmberWarning, AmberBg)
                        Fact.Kind.EMERGENCY -> Triple("EMERGENCY", RedError, RedBg)
                    }

                    StatusBadge(label = badgeText, containerColor = badgeBg, contentColor = badgeColor)
                    Text(text = "ID: ${fact.id}", color = SlateText, fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = fact.title,
                    fontWeight = FontWeight.Bold,
                    color = LightText,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = fact.text,
                    color = SlateText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
