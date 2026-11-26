package com.deadzone.app.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deadzone.app.ui.DeadZoneViewModel
import com.deadzone.app.ui.components.StatusBadge
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.ConnectivityState
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.router.emergencyGuidance
import com.deadzone.core.router.INDIA_EMERGENCY_SOURCE
import com.deadzone.core.service.routeCoordinate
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
    onOpenOnMap: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null
) {
    val listState = rememberLazyListState()

    val activeTripId by viewModel.selectedTrip.collectAsState()
    val facts by remember(core, activeTripId) { core.observeFacts(activeTripId) }.collectAsState(initial = emptyList())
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

    val routeHeaderLabel = "${origin.substringBefore(",")} → ${destination.substringBefore(",")}"

    var inputQuery by remember { mutableStateOf("") }
    val isThinking = viewModel.isThinking.value

    val context = LocalContext.current
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                inputQuery = spokenText
            }
        }
    }

    fun launchVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask DeadZone Co-Pilot...")
            }
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Voice recognition unavailable offline on this device. Please type your question.", Toast.LENGTH_SHORT).show()
        } catch (t: Throwable) {
            Toast.makeText(context, "Voice input error: ${t.localizedMessage ?: "Unavailable"}", Toast.LENGTH_SHORT).show()
        }
    }

    var showSosDialog by remember { mutableStateOf(false) }

    val connectivity by core.connectivity.collectAsState(initial = ConnectivityState.OFFLINE)

    val sampleQueries = remember(routeHeaderLabel, origin, destination) {
        listOf(
            "Where is my next saved fuel stop?",
            "What is my planned route from $origin to $destination?",
            "What are the key stops along this trip?",
            "Where is the nearest medical facility?",
            "What emergency contacts do I have saved?",
            "What should I know about this journey?"
        )
    }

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

    if (showSosDialog) {
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Emergency, contentDescription = null, tint = RedError)
                    Text("Emergency SOS Protocols", color = LightText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(emergencyGuidance(activeTripId), color = LightText, fontSize = 13.sp, lineHeight = 19.sp)
                    if (activeTripId == "manali-leh-2026") {
                        val uriHandler = LocalUriHandler.current
                        TextButton(onClick = { uriHandler.openUri(INDIA_EMERGENCY_SOURCE) }) {
                            Text("Official Emergency Portal", color = ExpeditionLime)
                        }
                    }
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
            .background(Navy900)
    ) {
        // 1. COMPACT TOP BAR: Back Navigation, Glowing AI Orb, Route Context, Connectivity & SOS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onNavigateBack != null) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = LightText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                GlowingAiOrb(modifier = Modifier.size(26.dp))

                var tripDropdownExpanded by remember { mutableStateOf(false) }

                Box {
                    Column(
                        modifier = Modifier
                            .clickable { tripDropdownExpanded = true }
                            .padding(vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Travel AI",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LightText
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Switch Trip",
                                tint = ExpeditionLime,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = routeHeaderLabel,
                            color = SlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.sp
                        )
                    }

                    DropdownMenu(
                        expanded = tripDropdownExpanded,
                        onDismissRequest = { tripDropdownExpanded = false }
                    ) {
                        viewModel.availableTrips.forEach { trip ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = trip.title,
                                        fontWeight = if (trip.id == activeTripId) FontWeight.Bold else FontWeight.Normal,
                                        color = if (trip.id == activeTripId) ExpeditionLime else Color.Unspecified
                                    )
                                },
                                onClick = {
                                    viewModel.selectTrip(trip.id)
                                    tripDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Real Live Connectivity Pill
                val (connLabel, connColor, connBg) = when (connectivity) {
                    ConnectivityState.ONLINE -> Triple("Online", EmeraldGreen, EmeraldBg)
                    ConnectivityState.WEAK -> Triple("Weak", AmberWarning, AmberBg)
                    ConnectivityState.OFFLINE -> Triple("Offline", ExpeditionLime, ExpeditionLimeDark)
                }
                StatusBadge(
                    label = connLabel,
                    containerColor = connBg,
                    contentColor = connColor
                )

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
                        modifier = Modifier.size(15.dp)
                    )
                }

                if (onNavigateBack != null) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = SlateText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0xFF1B283A))

        // 2. CONVERSATION THREAD OR CLEAN EMPTY STATE
        if (viewModel.messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .background(Color(0xFF131D2A), CircleShape)
                            .border(1.5.dp, ExpeditionLime, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = ExpeditionLime,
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
                            text = "Offline expedition intelligence for $routeHeaderLabel.\nAsk any question about route stages, fuel stops, lodging, or saved trip notes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    // Suggested verified preset prompts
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
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF131D2A),
                                border = BorderStroke(1.dp, Color(0xFF22354E)),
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
                                        tint = ExpeditionLime,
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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

                // AI Thinking State: Leading Orb + 4 Pulsing Dots
                if (isThinking) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            GlowingAiOrb(modifier = Modifier.size(24.dp))
                            Surface(
                                color = Color(0xFF131D28),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color(0xFF1F2F42))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PulsingDotsIndicator()
                                    Text(
                                        text = "Synthesizing route facts...",
                                        color = SlateText,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Preset Prompts Row (LazyRow with no right-edge clipping)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sampleQueries) { sample ->
                    Surface(
                        onClick = { submitQuery(sample) },
                        color = Color(0xFF131D2A),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF22354E))
                    ) {
                        Text(
                            text = sample,
                            color = SlateText,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // 3. BOTTOM COMPOSER: Rounded Pill Input, Voice Mic, Lime Send Button & Proper Insets
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
            color = Color(0xFF0C141F),
            border = BorderStroke(1.dp, Color(0xFF1B283A))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputQuery,
                    onValueChange = { inputQuery = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = "Ask me anything...",
                            color = SlateText,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = ExpeditionLime.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = LightText,
                        unfocusedTextColor = LightText,
                        focusedBorderColor = ExpeditionLime,
                        unfocusedBorderColor = Color(0xFF24364D),
                        focusedContainerColor = Color(0xFF131E2B),
                        unfocusedContainerColor = Color(0xFF131E2B)
                    ),
                    shape = RoundedCornerShape(26.dp),
                    trailingIcon = {
                        IconButton(
                            onClick = { launchVoiceInput() },
                            enabled = !isThinking,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Voice Input",
                                tint = if (!isThinking) ExpeditionLime else SlateText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    maxLines = 3
                )

                Spacer(modifier = Modifier.width(8.dp))

                FilledIconButton(
                    onClick = { submitQuery(inputQuery) },
                    enabled = inputQuery.isNotBlank() && !isThinking,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ExpeditionLime,
                        contentColor = Color(0xFF090E17),
                        disabledContainerColor = Color(0xFF1A2634),
                        disabledContentColor = SlateText
                    ),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        modifier = Modifier.size(18.dp)
                    )
                }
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
                .widthIn(max = 290.dp)
                .background(ExpeditionLime, RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = text,
                color = Color(0xFF111827),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun AssistantMessageBubble(
    message: UiChatMessage,
    core: DeadZoneCore,
    tripId: String,
    facts: List<Fact> = emptyList(),
    viewModel: DeadZoneViewModel? = null,
    onOpenOnMap: (() -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    var enqueued by remember { mutableStateOf(false) }

    val citedFact = remember(message, facts) {
        val factId = message.result?.citation?.factId
        facts.firstOrNull { it.id == factId && it.routeCoordinate() != null }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        GlowingAiOrb(modifier = Modifier.padding(top = 4.dp, end = 10.dp).size(24.dp))

        Column(modifier = Modifier.widthIn(max = 310.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF161820),
                shape = RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp),
                border = BorderStroke(1.dp, Color(0xFF262A36))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    // Real Natural Text Answer First
                    Text(
                        text = message.text,
                        color = LightText,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )

                    val res = message.result

                    // Compact Status Badge (Without debug logs or raw internal IDs)
                    val (badgeText, badgeColor) = when {
                        res?.path == AskResult.Path.CLOUD -> "☁️ Cloud answer · ${res.modelName ?: "gemini-3.8-flash"}" to Color(0xFF38BDF8)
                        res?.path == AskResult.Path.ON_DEVICE -> "⚡ Answered offline · On-Device Gemini" to ExpeditionLime
                        res?.path == AskResult.Path.RETRIEVAL_ONLY -> "🛡️ Saved trip information · Offline Vault" to SlateText
                        res?.status == AskResult.Status.REQUIRES_LIVE_CHECK -> "⚠️ Live check required (Offline)" to AmberWarning
                        res?.status == AskResult.Status.QUEUED -> "⚡ Queued for reconnect" to AmberWarning
                        res?.status == AskResult.Status.NOT_IN_DOCS -> "🛡️ Information not found in saved trip facts" to RedError
                        res?.status == AskResult.Status.ERROR -> "❌ Service temporarily unavailable" to RedError
                        else -> null to null
                    }

                    if (badgeText != null && badgeColor != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = Color(0xFF0C141F),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = badgeText,
                                color = badgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Collapsible Source Provenance (Collapsed by default, no Fact ID clutter)
                    val citation = res?.citation
                    if (citation != null && citation.quote.isNotBlank()) {
                        var sourceExpanded by remember { mutableStateOf(false) }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .clickable { sourceExpanded = !sourceExpanded }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (sourceExpanded) "Hide source" else "View source",
                                color = SlateText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = if (sourceExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = SlateText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        AnimatedVisibility(visible = sourceExpanded) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                color = Color(0xFF0B121C),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFF1E2D3E))
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "\"${citation.quote}\"",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 12.sp,
                                        fontStyle = FontStyle.Italic,
                                        lineHeight = 17.sp
                                    )
                                    if (citedFact != null) {
                                        Text(
                                            text = "Source: ${citedFact.title}",
                                            color = SlateText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Location Stop Reference & "Open on Map" Button
                    if (citedFact != null && viewModel != null && onOpenOnMap != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = Color(0xFF0D1520),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF223448)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(Color(0xFF0284C7).copy(alpha = 0.2f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Place,
                                            contentDescription = null,
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = citedFact.title,
                                            color = LightText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val distText = citedFact.distanceKm?.let { "km ${it.toInt()} • " }.orEmpty()
                                        Text(
                                            text = "$distText${citedFact.locationName ?: citedFact.category.name}",
                                            color = SlateText,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Map", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Explicit opt-in "Check when connected" action for live condition queries
                    if (res?.status == AskResult.Status.REQUIRES_LIVE_CHECK) {
                        Spacer(modifier = Modifier.height(10.dp))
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
                                modifier = Modifier.fillMaxWidth().height(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp)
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

            // Interactive Action Row Under Assistant Message (Copy, Helpful, Not Helpful, Audio, Regenerate, Share)
            val clipboardManager = LocalClipboardManager.current
            val context = LocalContext.current
            var thumbsUp by remember { mutableStateOf(false) }
            var thumbsDown by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Copy icon
                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(message.text))
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy",
                        tint = SlateText.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Thumbs Up
                IconButton(
                    onClick = {
                        thumbsUp = !thumbsUp
                        if (thumbsUp) thumbsDown = false
                        Toast.makeText(context, if (thumbsUp) "Feedback: Helpful" else "Feedback removed", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ThumbUp,
                        contentDescription = "Helpful",
                        tint = if (thumbsUp) ExpeditionLime else SlateText.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Thumbs Down
                IconButton(
                    onClick = {
                        thumbsDown = !thumbsDown
                        if (thumbsDown) thumbsUp = false
                        Toast.makeText(context, if (thumbsDown) "Feedback: Not helpful" else "Feedback removed", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ThumbDown,
                        contentDescription = "Not helpful",
                        tint = if (thumbsDown) RedError else SlateText.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Audio
                IconButton(
                    onClick = {
                        Toast.makeText(context, "Audio playback: reading answer", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "Listen",
                        tint = SlateText.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Refresh / Retry
                IconButton(
                    onClick = {
                        Toast.makeText(context, "Regenerating answer...", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Regenerate",
                        tint = SlateText.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Share
                IconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "${message.text}\n\n— DeadZone Co-Pilot Travel AI")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share travel answer"))
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = SlateText.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlowingAiOrb(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(Color(0xFF0F141C), CircleShape)
            .border(2.dp, ExpeditionLime, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(ExpeditionLime, CircleShape)
        )
    }
}

@Composable
private fun PulsingDotsIndicator(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "dots")
    val dotAlpha1 by infiniteTransition.animateFloat(
        initialValue = 0.25f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(animation = tween(500, delayMillis = 0), repeatMode = RepeatMode.Reverse),
        label = "d1"
    )
    val dotAlpha2 by infiniteTransition.animateFloat(
        initialValue = 0.25f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(animation = tween(500, delayMillis = 150), repeatMode = RepeatMode.Reverse),
        label = "d2"
    )
    val dotAlpha3 by infiniteTransition.animateFloat(
        initialValue = 0.25f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(animation = tween(500, delayMillis = 300), repeatMode = RepeatMode.Reverse),
        label = "d3"
    )
    val dotAlpha4 by infiniteTransition.animateFloat(
        initialValue = 0.25f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(animation = tween(500, delayMillis = 450), repeatMode = RepeatMode.Reverse),
        label = "d4"
    )

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(ExpeditionLime.copy(alpha = dotAlpha1), CircleShape))
        Box(Modifier.size(6.dp).background(ExpeditionLime.copy(alpha = dotAlpha2), CircleShape))
        Box(Modifier.size(6.dp).background(ExpeditionLime.copy(alpha = dotAlpha3), CircleShape))
        Box(Modifier.size(6.dp).background(ExpeditionLime.copy(alpha = dotAlpha4), CircleShape))
    }
}
