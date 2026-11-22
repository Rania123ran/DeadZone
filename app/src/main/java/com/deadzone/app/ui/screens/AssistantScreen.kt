package com.deadzone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.deadzone.app.ui.components.InferenceSourceChip
import com.deadzone.app.ui.components.StatusBadge
import com.deadzone.app.ui.components.VerbatimCitationCard
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.ConnectivityState
import kotlinx.coroutines.launch

data class UiChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val result: AskResult? = null
)

@Composable
fun AssistantScreen(
    core: DeadZoneCore,
    viewModel: DeadZoneViewModel,
    tripId: String = viewModel.activeTripId.value,
    onOpenOnMap: () -> Unit = {}
) {
    val listState = rememberLazyListState()

    val activeTripId = viewModel.activeTripId.value
    val facts by core.observeFacts(activeTripId).collectAsState(initial = emptyList())
    val activeTripSummary = viewModel.availableTrips.find { it.id == activeTripId }
        ?: viewModel.availableTrips.firstOrNull()

    val origin = activeTripSummary?.origin?.takeIf { it.isNotBlank() } ?: run {
        val t = activeTripSummary?.title.orEmpty()
        if (t.contains(" to ", ignoreCase = true)) t.substringBefore(" to ").trim() else "Origin"
    }
    val destination = activeTripSummary?.destination?.takeIf { it.isNotBlank() } ?: run {
        val t = activeTripSummary?.title.orEmpty()
        if (t.contains(" to ", ignoreCase = true)) t.substringAfter(" to ").substringBefore(" Traverse").trim() else "Destination"
    }

    val routeHeaderLabel = if (activeTripId == "manali-leh-2026") {
        "Manali → Leh (473 km)"
    } else {
        "$origin → $destination"
    }

    val stageSubtitle = if (activeTripId == "manali-leh-2026") {
        val stageIdx = viewModel.currentCheckpointIndex.intValue
        if (stageIdx in viewModel.checkpoints.indices) {
            val cp = viewModel.checkpoints[stageIdx]
            "Stage ${stageIdx + 1}: ${cp.name} (${cp.elevation})"
        } else {
            "Stage 2: Keylong → Sarchu (4,290m)"
        }
    } else {
        val stageIdx = viewModel.currentCheckpointIndex.intValue
        "Stage ${stageIdx + 1}: En Route $origin → $destination"
    }

    var inputQuery by remember { mutableStateOf("") }
    val isThinking = viewModel.isThinking.value

    var onDeviceStatus by remember { mutableStateOf<String?>("CHECKING") }
    var showSosDialog by remember { mutableStateOf(false) }

    val connectivity by core.connectivity.collectAsState(initial = ConnectivityState.OFFLINE)

    LaunchedEffect(Unit) {
        onDeviceStatus = try {
            core.checkOnDeviceStatus()
        } catch (_: Throwable) {
            "UNAVAILABLE"
        }
    }

    val sampleQueries = listOf(
        "Where is my next saved fuel stop?",
        "Where is the nearest saved medical facility along my route?",
        "What is my destination hotel?",
        "What is my next travel stage?",
        "What emergency information do I have saved?",
        "What do I need at the next checkpoint?"
    )

    fun submitQuery(query: String) {
        val q = query.trim()
        if (q.isEmpty() || isThinking) return
        inputQuery = ""
        viewModel.sendQuestion(q, core)
    }

    LaunchedEffect(viewModel.messages.size) {
        if (viewModel.messages.isNotEmpty()) {
            listState.animateScrollToItem(viewModel.messages.size - 1)
        }
    }

    val isNanoAvailable = onDeviceStatus == "AVAILABLE"

    if (showSosDialog) {
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Emergency, contentDescription = null, tint = RedError)
                    Text("Emergency Mountain Protocol", color = LightText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Official National & Himalayan Helplines:",
                        color = SlateText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        color = Color(0xFF0D1318),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("🚨 National Emergency: 112", color = RedError, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("🏔️ HP Disaster Control Room: 1077", color = LightText, fontSize = 12.sp)
                            Text("👮 Leh Police Control Room: 01982-252018", color = LightText, fontSize = 12.sp)
                            Text("🏥 Sarchu Army Transit Post: Hyperbaric chamber & O2 (Km 222)", color = EmeraldGreen, fontSize = 12.sp)
                        }
                    }
                    Text(
                        text = "AMS PROTOCOL: If severe altitude sickness or breathlessness develops, immediate descent by 500-1000m is mandatory.",
                        color = AmberWarning,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showSosDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = RedError)
                ) {
                    Text("Close")
                }
            },
            containerColor = Color(0xFF161F26)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1318))
    ) {
        // Compact Context Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Travel AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LightText
                    )
                    Text(
                        text = "•",
                        color = SlateText,
                        fontSize = 12.sp
                    )
                    Text(
                        text = routeHeaderLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF38BDF8),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stageSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateText,
                    fontSize = 11.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Live connectivity pill
                val (connText, connColor, connBg) = when (connectivity) {
                    ConnectivityState.ONLINE -> Triple("Online", EmeraldGreen, EmeraldBg)
                    ConnectivityState.WEAK -> Triple("Weak", AmberWarning, AmberBg)
                    ConnectivityState.OFFLINE -> Triple("Dead Zone", RedError, RedBg)
                }
                StatusBadge(label = connText, containerColor = connBg, contentColor = connColor)

                // Honest live inference badge
                if (isNanoAvailable) {
                    StatusBadge(
                        label = "Nano · On device",
                        containerColor = EmeraldBg,
                        contentColor = EmeraldGreen
                    )
                } else {
                    StatusBadge(
                        label = "Retrieval Only",
                        containerColor = Color(0xFF1E3A8A),
                        contentColor = BluePrimary
                    )
                }

                // SOS Button
                FilledIconButton(
                    onClick = { showSosDialog = true },
                    modifier = Modifier.size(32.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = RedError)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Emergency SOS",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = Color(0xFF22313D))

        // Messages List or Clean Empty State
        if (viewModel.messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(Color(0xFF161F26), CircleShape)
                            .border(1.dp, Color(0xFF22313D), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (isNanoAvailable) EmeraldGreen else BluePrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "DeadZone Co-Pilot Travel AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LightText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Verified offline knowledge base for the Manali → Leh traverse. Never invents facts in dead zones.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateText,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    // Suggested Questions
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "VERIFIED PROMPT PRESETS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateText
                        )

                        sampleQueries.take(4).forEach { sample ->
                            Surface(
                                onClick = { submitQuery(sample) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF161F26),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22313D)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sample,
                                        color = LightText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowOutward,
                                        contentDescription = null,
                                        tint = SlateText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(viewModel.messages, key = { it.id }) { msg ->
                    if (msg.isUser) {
                        UserMessageBubble(text = msg.text)
                    } else {
                        AssistantMessageBubble(
                            message = msg,
                            core = core,
                            tripId = activeTripId,
                            facts = facts,
                            viewModel = viewModel,
                            onOpenOnMap = onOpenOnMap
                        )
                    }
                }

                if (isThinking) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = BluePrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Retrieving local facts & verifying with AI...",
                                color = SlateText,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // Preset query suggestions bar (6 horizontal chips)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sampleQueries) { sample ->
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF161F26), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF22313D), RoundedCornerShape(8.dp))
                            .clickable { submitQuery(sample) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = sample,
                            color = SlateText,
                            fontSize = 11.sp,
                            softWrap = false,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF121B22))
                .border(width = 1.dp, color = Color(0xFF22313D))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputQuery,
                onValueChange = { inputQuery = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask about fuel, schedule, emergency...", color = SlateText, fontSize = 13.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = LightText,
                    unfocusedTextColor = LightText,
                    focusedBorderColor = BluePrimary,
                    unfocusedBorderColor = Color(0xFF22313D),
                    focusedContainerColor = Color(0xFF0D1318),
                    unfocusedContainerColor = Color(0xFF0D1318)
                ),
                shape = RoundedCornerShape(12.dp),
                maxLines = 3
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = { submitQuery(inputQuery) },
                enabled = inputQuery.isNotBlank() && !isThinking,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = BluePrimary,
                    disabledContainerColor = Color(0xFF161F26)
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun UserMessageBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(BluePrimary, RoundedCornerShape(16.dp, 16.dp, 2.dp, 16.dp))
                .padding(12.dp)
        ) {
            Text(text = text, color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable
fun AssistantMessageBubble(
    message: UiChatMessage,
    core: DeadZoneCore,
    tripId: String,
    facts: List<com.deadzone.core.domain.model.Fact> = emptyList(),
    viewModel: DeadZoneViewModel? = null,
    onOpenOnMap: (() -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    var enqueued by remember { mutableStateOf(false) }

    // Resolve if answer cites or mentions a known waypoint or saved stop
    val citedFact = remember(message, facts) {
        val factId = message.result?.citation?.factId
        if (factId != null) {
            facts.find { it.id == factId }
        } else {
            val ans = message.text
            facts.find { fact ->
                val loc = fact.locationName
                (fact.title.length >= 4 && ans.contains(fact.title, ignoreCase = true)) ||
                (loc != null && loc.length >= 4 && ans.contains(loc, ignoreCase = true))
            } ?: if (ans.contains("fuel", ignoreCase = true) || ans.contains("petrol", ignoreCase = true) || ans.contains("diesel", ignoreCase = true) || ans.contains("pump", ignoreCase = true)) {
                facts.filter { it.category == com.deadzone.core.domain.model.FactCategory.FUEL }
                    .minByOrNull { it.distanceKm ?: Double.MAX_VALUE }
            } else null
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        AppCard(
            modifier = Modifier.widthIn(max = 340.dp),
            backgroundColor = Color(0xFF161F26),
            borderColor = Color(0xFF22313D)
        ) {
            val res = message.result

            if (res != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (res.status) {
                        AskResult.Status.ANSWERED -> {
                            InferenceSourceChip(
                                path = res.path,
                                latencyMs = res.latencyMs,
                                modelName = res.modelName
                            )
                            if (res.guardPassed == true) {
                                StatusBadge(
                                    label = "🛡️ VerbatimGuard: PASSED (Grounding Verified)",
                                    containerColor = EmeraldBg,
                                    contentColor = EmeraldGreen
                                )
                            }
                        }
                        AskResult.Status.REQUIRES_LIVE_CHECK -> {
                            StatusBadge(
                                label = "⚠️ REQUIRES LIVE CHECK (Offline Protection)",
                                containerColor = AmberBg,
                                contentColor = AmberWarning
                            )
                        }
                        AskResult.Status.QUEUED -> {
                            StatusBadge(
                                label = "⚡ OFFLINE QUEUED (${res.queuedId?.take(8) ?: "Pending"})",
                                containerColor = AmberBg,
                                contentColor = AmberWarning
                            )
                        }
                        AskResult.Status.NOT_IN_DOCS -> {
                            StatusBadge(
                                label = "🛡️ VerbatimGuard: BLOCKED (Ungrounded Refusal)",
                                containerColor = RedBg,
                                contentColor = RedError
                            )
                        }
                        AskResult.Status.ERROR -> {
                            StatusBadge(
                                label = "❌ ERROR",
                                containerColor = RedBg,
                                contentColor = RedError
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = message.text,
                color = LightText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            // Verbatim Quote Badge if answered with citation
            res?.citation?.let { citation ->
                Spacer(modifier = Modifier.height(10.dp))
                VerbatimCitationCard(citation = citation)
            }

            // Location Stop Reference & "Open on Map" Button
            if (citedFact != null && viewModel != null && onOpenOnMap != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = Color(0xFF0D1318),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22313D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(24.dp)
                                    .background(Color(0xFF0284C7).copy(alpha = 0.2f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = citedFact.title,
                                    color = LightText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 17.sp,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                val detailsList = listOfNotNull(
                                    citedFact.locationName?.takeIf { it.isNotBlank() },
                                    citedFact.distanceKm?.let { "km ${it.toInt()}" },
                                    if (citedFact.latitude != null && citedFact.longitude != null) {
                                        String.format(java.util.Locale.US, "%.4f, %.4f", citedFact.latitude, citedFact.longitude)
                                    } else null
                                )
                                val subtitleText = detailsList.joinToString(" • ").ifBlank { citedFact.category.name }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitleText,
                                    color = SlateText,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.navigateToMapLocation(
                                    lat = citedFact.latitude,
                                    lng = citedFact.longitude,
                                    title = citedFact.title,
                                    factId = citedFact.id
                                )
                                onOpenOnMap()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Open on Route Map",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Explicit opt-in "Check when connected" action for live condition queries
            if (res?.status == AskResult.Status.REQUIRES_LIVE_CHECK) {
                Spacer(modifier = Modifier.height(12.dp))
                if (enqueued) {
                    StatusBadge(
                        label = "✓ Added to Reconnect Queue",
                        containerColor = EmeraldBg,
                        contentColor = EmeraldGreen
                    )
                } else {
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                core.enqueueForSync(message.text, tripId)
                                enqueued = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Check when connected",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
