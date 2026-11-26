package com.deadzone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.deadzone.core.domain.model.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TravelKitCategory(val label: String, val badgeColor: Color) {
    ALL("All Facts", Color(0xFF38BDF8)),
    TRANSPORT("Transport", BluePrimary),
    ACCOMMODATION("Accommodation", EmeraldGreen),
    FUEL_SERVICES("Fuel & Services", AmberWarning),
    MEDICAL("Medical", RedError),
    EMERGENCY("Emergency", RedError),
    ROUTE("Route & permits", Color(0xFFA855F7)),
    PREPARATION("Weather & preparation", Color(0xFF38BDF8))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(
    core: DeadZoneCore,
    createTripRequested: Boolean = false,
    onCreateTripRequestHandled: () -> Unit = {},
    viewModel: DeadZoneViewModel
) {
    val coroutineScope = rememberCoroutineScope()
    val tripId by viewModel.selectedTrip.collectAsState()
    val facts by remember(core, tripId) { core.observeFacts(tripId) }.collectAsState(initial = emptyList())
    var isBuildingPack by remember { mutableStateOf(false) }
    var packStatusMessage by remember { mutableStateOf<String?>(null) }
    var packError by remember { mutableStateOf(false) }
    var confirmReset by remember(tripId) { mutableStateOf(false) }

    // Search & Multi-Select Category Filter State
    var searchQuery by remember { mutableStateOf("") }
    var selectedKitCategories by remember { mutableStateOf(setOf<String>()) }

    // Provenance Fact Inspector State
    var inspectedFact by remember { mutableStateOf<Fact?>(null) }

    // Dialog state for adding custom fact
    var showAddFactDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf(Fact.Kind.PACK) }

    // Streamlined 5-field Trip Creation Form Dialog
    var showNewTripDialog by remember { mutableStateOf(false) }
    LaunchedEffect(createTripRequested) {
        if (createTripRequested) {
            showNewTripDialog = true
            onCreateTripRequestHandled()
        }
    }
    var tripOrigin by remember { mutableStateOf("") }
    var tripDestination by remember { mutableStateOf("") }
    var tripTravelDate by remember { mutableStateOf("") }
    var tripTravelMode by remember { mutableStateOf("") }
    var tripPreferences by remember { mutableStateOf("") }
    var selectedPreferences by remember { mutableStateOf(setOf<String>()) }

    val defaultPreferenceChips = remember {
        listOf(
            "Oxygen Clinics",
            "Last Petrol Pumps",
            "Permit Checkposts",
            "Transit Camps",
            "Emergency SOS",
            "ATMs & Cash"
        )
    }

    val sampleTrip = remember {
        TripData(
            tripId = "manali-leh-2026",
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

    // Auto-seed sample trip facts if Manali-Leh Room database is empty
    LaunchedEffect(tripId) {
        if (tripId == "manali-leh-2026" && facts.isEmpty()) {
            core.buildFactsFromTrip(sampleTrip)
        }
    }

    // Filter facts by search query and travel-kit multi-category selection
    val filteredFacts = remember(facts, searchQuery, selectedKitCategories) {
        facts.filter { fact ->
            if (fact.category == FactCategory.EMERGENCY && fact.sourceType == FactSourceType.AI_ROUTE_RESEARCH) {
                return@filter false
            }
            val matchesSearch = searchQuery.isBlank() ||
                fact.title.contains(searchQuery, ignoreCase = true) ||
                fact.text.contains(searchQuery, ignoreCase = true) ||
                fact.description.contains(searchQuery, ignoreCase = true) ||
                (fact.locationName?.contains(searchQuery, ignoreCase = true) == true)

            val matchesCategory = if (selectedKitCategories.isEmpty()) {
                true
            } else {
                selectedKitCategories.any { catKey ->
                    when (catKey) {
                        TravelKitCategory.TRANSPORT.name -> fact.category == FactCategory.TRANSPORT || fact.kind == Fact.Kind.TICKET || fact.kind == Fact.Kind.TRANSIT
                        TravelKitCategory.ACCOMMODATION.name -> fact.category == FactCategory.ACCOMMODATION || fact.kind == Fact.Kind.HOTEL
                        TravelKitCategory.FUEL_SERVICES.name -> fact.category in setOf(FactCategory.FUEL, FactCategory.ATM_SERVICES)
                        TravelKitCategory.MEDICAL.name -> fact.category == FactCategory.MEDICAL
                        TravelKitCategory.EMERGENCY.name -> fact.category == FactCategory.EMERGENCY || fact.kind == Fact.Kind.EMERGENCY
                        TravelKitCategory.ROUTE.name -> fact.category in setOf(FactCategory.PERMITS, FactCategory.ROUTE_WAYPOINT)
                        TravelKitCategory.PREPARATION.name -> fact.category in setOf(FactCategory.WEATHER_PREP, FactCategory.FAQ)
                        else -> true
                    }
                }
            }

            matchesSearch && matchesCategory
        }
    }

    // Fact Provenance Modal
    if (inspectedFact != null) {
        androidx.activity.compose.BackHandler { inspectedFact = null }
        val f = inspectedFact!!
        val provenanceText = f.provenance()
        val dateFormatted = remember(f.lastVerifiedAt, f.retrievedAt) {
            val ts = f.retrievedAt ?: f.updatedAt
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(ts))
        }

        AlertDialog(
            onDismissRequest = { inspectedFact = null },
            title = {
                Text(
                    text = "Fact Provenance & Grounding",
                    color = LightText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            label = f.category.name,
                            containerColor = Color(0xFF1E3A8A),
                            contentColor = BluePrimary
                        )
                        if (f.isVerifiedBooking) {
                            StatusBadge(label = "VERIFIED BOOKING", containerColor = EmeraldBg, contentColor = EmeraldGreen)
                        } else {
                            StatusBadge(label = "RESEARCH ADVISORY", containerColor = AmberBg, contentColor = AmberWarning)
                        }
                    }

                    Text(
                        text = f.title,
                        fontWeight = FontWeight.Bold,
                        color = LightText,
                        fontSize = 15.sp
                    )

                    Surface(
                        color = Color(0xFF0D1318),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "\"${f.description.ifEmpty { f.text }}\"",
                            color = LightText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    HorizontalDivider(color = Color(0xFF22313D))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("PROVENANCE METRICS", color = SlateText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("• Origin: $provenanceText", color = EmeraldGreen, fontSize = 12.sp)
                        f.distanceKm?.let { Text("• Route Distance: $it km from origin", color = LightText, fontSize = 12.sp) }
                        Text("• Saved or retrieved: $dateFormatted", color = LightText, fontSize = 12.sp)
                        Text("• Trip ID: ${f.tripId}", color = SlateText, fontSize = 12.sp)
                        Text("• Stored locally for citation", color = Color(0xFF38BDF8), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (f.sourceType == FactSourceType.AI_ROUTE_RESEARCH) {
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    val updated = core.confirmFactAsBooking(f.id, !f.isVerifiedBooking)
                                    inspectedFact = updated
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (f.isVerifiedBooking) AmberWarning else EmeraldGreen
                            )
                        ) {
                            Text(if (f.isVerifiedBooking) "Unmark Booking" else "Confirm Booking")
                        }
                    }
                    Button(
                        onClick = { inspectedFact = null },
                        colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                    ) {
                        Text("Close")
                    }
                }
            },
            containerColor = Color(0xFF161F26)
        )
    }

    // Add Custom Fact Dialog
    if (showAddFactDialog) {
        androidx.activity.compose.BackHandler { showAddFactDialog = false }
        AlertDialog(
            onDismissRequest = { showAddFactDialog = false },
            title = { Text("Add Trip Fact / Note", color = LightText, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Title (e.g. Oxygen Cylinder Check)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LightText,
                            unfocusedTextColor = LightText,
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = Color(0xFF22313D),
                            focusedContainerColor = Color(0xFF0D1318),
                            unfocusedContainerColor = Color(0xFF0D1318)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Category:", color = SlateText, fontSize = 12.sp)

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf(Fact.Kind.PACK, Fact.Kind.HOTEL, Fact.Kind.TICKET, Fact.Kind.EMERGENCY)) { kind ->
                            FilterChip(
                                selected = selectedKind == kind,
                                onClick = { selectedKind = kind },
                                label = {
                                    Text(
                                        text = kind.name,
                                        fontSize = 11.sp,
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                },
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
                            unfocusedBorderColor = Color(0xFF22313D),
                            focusedContainerColor = Color(0xFF0D1318),
                            unfocusedContainerColor = Color(0xFF0D1318)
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
                                core.addFact(tripId, newTitle, selectedKind, newContent, Fact.Source.USER)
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
            containerColor = Color(0xFF161F26)
        )
    }

    // Streamlined 5-Field Trip Creation Form Dialog
    if (showNewTripDialog) {
        androidx.activity.compose.BackHandler { showNewTripDialog = false }
        AlertDialog(
            onDismissRequest = { showNewTripDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Explore, contentDescription = null, tint = Color(0xFF38BDF8))
                    Text("New AI-Assisted Expedition", color = LightText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                var modeDropdownExpanded by remember { mutableStateOf(false) }
                val travelModes = listOf(
                    "Car / SUV",
                    "Motorcycle / Bike",
                    "Bus / Public Transit",
                    "Expedition 4x4",
                    "Bicycle / Cycling",
                    "Walking / Trekking"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Fill 5 quick inputs to initialize expedition and build an offline route pack:",
                        color = SlateText,
                        fontSize = 12.sp
                    )

                    OutlinedTextField(
                        value = tripOrigin,
                        onValueChange = { tripOrigin = it },
                        label = { Text("1. Origin") },
                        placeholder = { Text("e.g. Manali ISBT", color = SlateText, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LightText,
                            unfocusedTextColor = LightText,
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = Color(0xFF22313D),
                            focusedContainerColor = Color(0xFF0D1318),
                            unfocusedContainerColor = Color(0xFF0D1318)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = tripDestination,
                        onValueChange = { tripDestination = it },
                        label = { Text("2. Destination") },
                        placeholder = { Text("e.g. Leh Main Bazaar", color = SlateText, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LightText,
                            unfocusedTextColor = LightText,
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = Color(0xFF22313D),
                            focusedContainerColor = Color(0xFF0D1318),
                            unfocusedContainerColor = Color(0xFF0D1318)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = tripTravelDate,
                        onValueChange = { tripTravelDate = it },
                        label = { Text("3. Travel Date") },
                        placeholder = { Text("e.g. June 15, 2026", color = SlateText, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LightText,
                            unfocusedTextColor = LightText,
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = Color(0xFF22313D),
                            focusedContainerColor = Color(0xFF0D1318),
                            unfocusedContainerColor = Color(0xFF0D1318)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = tripTravelMode,
                            onValueChange = { tripTravelMode = it },
                            label = { Text("4. Travel Mode / Vehicle") },
                            placeholder = { Text("e.g. Car / SUV or Royal Enfield 450", color = SlateText, fontSize = 12.sp) },
                            trailingIcon = {
                                IconButton(onClick = { modeDropdownExpanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Mode", tint = SlateText)
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = LightText,
                                unfocusedTextColor = LightText,
                                focusedBorderColor = BluePrimary,
                                unfocusedBorderColor = Color(0xFF22313D),
                                focusedContainerColor = Color(0xFF0D1318),
                                unfocusedContainerColor = Color(0xFF0D1318)
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        DropdownMenu(
                            expanded = modeDropdownExpanded,
                            onDismissRequest = { modeDropdownExpanded = false }
                        ) {
                            travelModes.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode) },
                                    onClick = {
                                        tripTravelMode = mode
                                        modeDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Text("5. Preferences (Multi-Select):", color = SlateText, fontSize = 12.sp)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(defaultPreferenceChips, key = { it }) { pref ->
                            val isSelected = pref in selectedPreferences
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedPreferences = if (isSelected) selectedPreferences - pref else selectedPreferences + pref
                                },
                                label = { Text(pref, fontSize = 11.sp, softWrap = false, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BluePrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = tripPreferences,
                        onValueChange = { tripPreferences = it },
                        label = { Text("Custom Preferences (Optional)") },
                        placeholder = { Text("e.g. Oxygen clinics, last petrol pumps, camera spots", color = SlateText, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LightText,
                            unfocusedTextColor = LightText,
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = Color(0xFF22313D),
                            focusedContainerColor = Color(0xFF0D1318),
                            unfocusedContainerColor = Color(0xFF0D1318)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val origin = tripOrigin.ifBlank { "Manali" }
                        val dest = tripDestination.ifBlank { "Leh" }
                        val date = tripTravelDate.ifBlank { "Date not set" }
                        val vehicle = tripTravelMode.ifBlank { "Travel mode not set" }
                        val combinedPrefList = selectedPreferences + listOfNotNull(tripPreferences.takeIf { it.isNotBlank() })
                        val pref = combinedPrefList.joinToString(", ").ifBlank { "No preferences set" }

                        val title = "$origin to $dest Traverse"
                        val desc = "Expedition via $vehicle from $origin to $dest on $date. Preferences: $pref."
                        val newTripId = viewModel.addTrip(core, origin, dest, date, vehicle, pref)
                        isBuildingPack = true
                        packError = false
                        packStatusMessage = "Trip created. Preparing the route pack…"

                        coroutineScope.launch {
                            try {
                                core.buildPack(newTripId, desc, origin, dest)
                                packStatusMessage = "Trip created and route pack saved."
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                packError = true
                                packStatusMessage = "Trip created. ${failure.message ?: "Route pack generation failed."}"
                            } finally {
                                isBuildingPack = false
                            }
                        }

                        tripOrigin = ""
                        tripDestination = ""
                        tripTravelDate = ""
                        tripTravelMode = ""
                        tripPreferences = ""
                        selectedPreferences = emptySet()
                        showNewTripDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Trip")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewTripDialog = false }) {
                    Text("Cancel", color = SlateText)
                }
            },
            containerColor = Color(0xFF161F26)
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset base documents?") },
            text = { Text("This replaces the saved demo documents with the original demo data.") },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    coroutineScope.launch {
                        try {
                            core.buildFactsFromTrip(sampleTrip)
                            packError = false
                            packStatusMessage = "Base demo documents restored."
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            packError = true
                            packStatusMessage = "Could not reset base documents."
                        }
                    }
                }) { Text("Reset") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1318))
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
                        text = "Travel Pack & Offline Vault",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = LightText
                    )
                    Text(
                        text = "Trip facts saved for offline use",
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

        // Available Expeditions Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var tripDropdownExpanded by remember { mutableStateOf(false) }

                    Box {
                        TextButton(onClick = { tripDropdownExpanded = true }) {
                            Text("Active Expedition:", color = SlateText, fontSize = 12.sp)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Trip", tint = SlateText, modifier = Modifier.size(18.dp))
                        }

                        DropdownMenu(
                            expanded = tripDropdownExpanded,
                            onDismissRequest = { tripDropdownExpanded = false }
                        ) {
                            viewModel.availableTrips.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.title) },
                                    onClick = {
                                        viewModel.selectTrip(option.id)
                                        tripDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    TextButton(onClick = { showNewTripDialog = true }) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = BluePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ Plan Trip", color = BluePrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(viewModel.availableTrips) { t ->
                        val isSelected = t.id == tripId
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.selectTrip(t.id) },
                            label = { Text(t.title, fontSize = 12.sp, softWrap = false, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BluePrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Active Expedition Summary Card
        val activeTripSummary = viewModel.availableTrips.find { it.id == tripId }
            ?: viewModel.availableTrips.first()

        item {
            AppCard(
                backgroundColor = Color(0xFF121B22),
                borderColor = Color(0xFF22313D)
            ) {
                SectionTitle(
                    title = activeTripSummary.title,
                    subtitle = activeTripSummary.dates
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = activeTripSummary.description,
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
                            packError = false
                            packStatusMessage = null
                            coroutineScope.launch {
                                try {
                                    val items = core.buildPack(
                                        tripId = tripId,
                                        routeDescription = activeTripSummary.description
                                    )
                                    packStatusMessage = "Saved ${items.size} route facts for offline use."
                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                    throw cancelled
                                } catch (failure: Exception) {
                                    packError = true
                                    packStatusMessage = failure.message ?: "Could not generate the route pack."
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
                            Text("Building...")
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Route Pack")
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
                        Text("+ Add Note")
                    }
                }

                if (tripId == "manali-leh-2026") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22313D)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LightText)
                    ) {
                        Text("Reset Base Docs")
                    }
                }

                packStatusMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = if (packError) RedError else EmeraldGreen, fontSize = 12.sp)
                }
            }
        }

        // Offline Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search offline facts (e.g. bus, petrol, hotel)...", color = SlateText, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = SlateText)
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = SlateText)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = LightText,
                    unfocusedTextColor = LightText,
                    focusedBorderColor = BluePrimary,
                    unfocusedBorderColor = Color(0xFF22313D),
                    focusedContainerColor = Color(0xFF161F26),
                    unfocusedContainerColor = Color(0xFF161F26)
                ),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )
        }

        // Travel Kit Category Filter Chips (Multi-Select with Set toggle)
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TravelKitCategory.entries, key = { it.name }) { cat ->
                    val isSelected = if (cat == TravelKitCategory.ALL) {
                        selectedKitCategories.isEmpty()
                    } else {
                        cat.name in selectedKitCategories
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedKitCategories = if (cat == TravelKitCategory.ALL) {
                                emptySet()
                            } else {
                                if (cat.name in selectedKitCategories) {
                                    selectedKitCategories - cat.name
                                } else {
                                    selectedKitCategories + cat.name
                                }
                            }
                        },
                        label = {
                            Text(
                                text = cat.label,
                                fontSize = 11.sp,
                                softWrap = false,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cat.badgeColor.copy(alpha = 0.25f),
                            selectedLabelColor = LightText
                        )
                    )
                }
            }
        }

        // Room Database Facts Header
        val categoryLabel = if (selectedKitCategories.isEmpty()) {
            "All Facts"
        } else {
            selectedKitCategories.mapNotNull { key ->
                try { TravelKitCategory.valueOf(key).label } catch (_: Exception) { null }
            }.joinToString(", ")
        }
        item {
            SectionTitle(
                title = "$categoryLabel (${filteredFacts.size})",
                subtitle = "Tap a fact for its source and date"
            )
        }

        if (filteredFacts.isEmpty()) {
            item {
                AppCard(backgroundColor = Color(0xFF161F26), borderColor = Color(0xFF22313D)) {
                    Text(
                        text = if (searchQuery.isNotBlank())
                            "No facts match \"$searchQuery\" in this category."
                        else
                            "No offline facts cached in this travel-kit category yet. Tap '+ Add Note' or 'AI Route Pack' above.",
                        color = SlateText,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(filteredFacts, key = { it.id }) { fact ->
                Surface(
                    onClick = { inspectedFact = fact },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF161F26),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22313D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val (badgeText, badgeColor, badgeBg) = when (fact.category) {
                                    FactCategory.TRANSPORT -> Triple("TRANSPORT", BluePrimary, Color(0xFF1E3A8A))
                                    FactCategory.ACCOMMODATION -> Triple("HOTEL", EmeraldGreen, EmeraldBg)
                                    FactCategory.ROUTE_WAYPOINT -> Triple("WAYPOINT", SlateText, Navy700)
                                    FactCategory.FUEL -> Triple("FUEL PUMP", AmberWarning, AmberBg)
                                    FactCategory.MEDICAL -> Triple("MEDICAL", RedError, RedBg)
                                    FactCategory.ATM_SERVICES -> Triple("ATM / CASH", Color(0xFF38BDF8), Color(0xFF1E3A8A))
                                    FactCategory.PERMITS -> Triple("PERMIT / CHECK", Color(0xFFA855F7), Color(0xFF3B0764))
                                    FactCategory.EMERGENCY -> Triple("EMERGENCY", RedError, RedBg)
                                    FactCategory.WEATHER_PREP -> Triple("WEATHER", Color(0xFF38BDF8), Color(0xFF1E3A8A))
                                    FactCategory.FAQ -> Triple("FAQ", SlateText, Navy700)
                                }

                                StatusBadge(label = badgeText, containerColor = badgeBg, contentColor = badgeColor)

                                if (fact.isVerifiedBooking) {
                                    StatusBadge(label = "BOOKED", containerColor = EmeraldBg, contentColor = EmeraldGreen)
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                fact.distanceKm?.let {
                                    Text(text = "${it.toInt()} km", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Icon(Icons.Default.Info, contentDescription = "Inspect", tint = SlateText, modifier = Modifier.size(14.dp))
                            }
                        }

                        Text(
                            text = fact.title,
                            fontWeight = FontWeight.Bold,
                            color = LightText,
                            fontSize = 14.sp
                        )

                        Text(
                            text = fact.description.ifEmpty { fact.text },
                            color = SlateText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )

                        // Quick Toggle to confirm research item as booking
                        Text(
                            "${fact.provenance()} · ${java.text.DateFormat.getDateInstance().format(java.util.Date(fact.retrievedAt ?: fact.updatedAt))}",
                            color = SlateText,
                            fontSize = 11.sp
                        )
                        if (fact.sourceType == FactSourceType.AI_ROUTE_RESEARCH) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            core.confirmFactAsBooking(fact.id, !fact.isVerifiedBooking)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (fact.isVerifiedBooking) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (fact.isVerifiedBooking) EmeraldGreen else SlateText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (fact.isVerifiedBooking) "Confirmed Booking" else "Mark as Confirmed",
                                        color = if (fact.isVerifiedBooking) EmeraldGreen else SlateText,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Fact.provenance(): String = sourceLabel?.takeIf { it.isNotBlank() && it != "AI Route Research" && it != "Gemini Cloud · Route research" } ?: when (sourceType) {
    FactSourceType.USER_CONFIRMED -> "User supplied"
    FactSourceType.AI_ROUTE_RESEARCH -> if (sourceLabel == "Gemini Cloud · Route research") {
        "Gemini Cloud · unverified research"
    } else {
        "Earlier route research · source unverified"
    }
    FactSourceType.OFFICIAL_STATIC -> "Saved reference"
}