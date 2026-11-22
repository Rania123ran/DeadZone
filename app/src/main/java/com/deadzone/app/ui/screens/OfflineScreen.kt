package com.deadzone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.deadzone.core.domain.model.QueuedQuestion
import kotlinx.coroutines.launch

@Composable
fun OfflineScreen(
    core: DeadZoneCore,
    tripId: String = "manali-leh-2026",
    onNavigateBack: (() -> Unit)? = null
) {
    if (onNavigateBack != null) {
        androidx.activity.compose.BackHandler(onBack = onNavigateBack)
    }

    val coroutineScope = rememberCoroutineScope()
    val connectivity by core.connectivity.collectAsState(initial = ConnectivityState.OFFLINE)
    val queuedItems by core.observeQueue(tripId).collectAsState(initial = emptyList())

    var isFlushing by remember { mutableStateOf(false) }
    var flushFeedback by remember { mutableStateOf<String?>(null) }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LightText)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Column {
                        Text(
                            text = "Offline Center",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = LightText
                        )
                        Text(
                            text = "Real-time Room queue & signal probe",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateText
                        )
                    }
                }

                StatusBadge(
                    label = "${queuedItems.size} IN QUEUE",
                    containerColor = if (queuedItems.isEmpty()) Navy700 else AmberBg,
                    contentColor = if (queuedItems.isEmpty()) SlateText else AmberWarning
                )
            }
        }

        // Live Connectivity Card
        item {
            AppCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val (connText, connColor, connBg) = when (connectivity) {
                        ConnectivityState.ONLINE -> Triple("ONLINE (Internet Verified)", EmeraldGreen, EmeraldBg)
                        ConnectivityState.WEAK -> Triple("WEAK SIGNAL (Probing...)", AmberWarning, AmberBg)
                        ConnectivityState.OFFLINE -> Triple("DEAD ZONE (No Connectivity)", RedError, RedBg)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(connColor, CircleShape)
                        )
                        Text(
                            text = connText,
                            color = LightText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    StatusBadge(
                        label = connectivity.name,
                        containerColor = connBg,
                        contentColor = connColor
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (connectivity == ConnectivityState.ONLINE)
                        "Signal restored. Queued questions can now be flushed in ONE batched cloud request."
                    else
                        "You are in an offline dead zone. Questions requiring live info (traffic, real-time passes, petrol prices) are persisted in Room and will automatically flush on reconnect.",
                    color = SlateText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        isFlushing = true
                        coroutineScope.launch {
                            try {
                                val result = core.flushQueue(tripId)
                                flushFeedback = "✅ Flushed ${result.answers.size} answers & ${result.patches.size} patches (${result.bytesReceived} bytes received)."
                            } catch (t: Throwable) {
                                val msg = t.message.orEmpty()
                                flushFeedback = if (msg.contains("quota", ignoreCase = true) ||
                                    msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                                    msg.contains("429") ||
                                    msg.contains("rate", ignoreCase = true)) {
                                    "⚠️ Cloud sync temporarily rate-limited — your questions remain safely queued offline."
                                } else if (msg.contains("offline", ignoreCase = true) ||
                                    msg.contains("network", ignoreCase = true) ||
                                    msg.contains("Unable to resolve host", ignoreCase = true)) {
                                    "📡 Still in dead zone — questions preserved in Room DB until connection restored."
                                } else {
                                    "Cloud sync temporarily unavailable — your questions remain safely queued offline."
                                }
                            } finally {
                                isFlushing = false
                            }
                        }
                    },
                    enabled = !isFlushing && queuedItems.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isFlushing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Syncing with Cloud...")
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync / Flush Queue Now")
                    }
                }

                flushFeedback?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    val isSuccess = it.startsWith("✅")
                    Text(
                        text = it,
                        color = if (isSuccess) EmeraldGreen else AmberWarning,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Emergency SOS & Disclaimers Card
        item {
            AppCard(
                borderColor = Color(0xFF7F1D1D),
                backgroundColor = Color(0xFF200E11)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = RedError)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Official Emergency Contacts",
                        fontWeight = FontWeight.Bold,
                        color = RedError,
                        fontSize = 15.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• National All-India Emergency: 112 (Police, Fire, Medical 24x7)\n" +
                           "• Himachal Disaster Helpline: 1077\n" +
                           "• Leh Ladakh Disaster Management: 01982-255530\n" +
                           "• BRO Snow Clearance Project Himank: Channel Radio VHF\n" +
                           "• Keylong District Hospital Emergency: 01900-222225",
                    color = LightText,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }

        // Pending Room Queue Items
        item {
            SectionTitle(
                title = "Offline Question Queue (${queuedItems.size})",
                subtitle = "Stored locally in deadzone_copilot.db"
            )
        }

        if (queuedItems.isEmpty()) {
            item {
                AppCard {
                    Text(
                        text = "No questions currently pending in offline queue. When you ask live questions like 'Is Rohtang Pass open right now?', they will appear here.",
                        color = SlateText,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(queuedItems, key = { it.id }) { item ->
                AppCard(
                    backgroundColor = Navy800,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isPending = item.status == QueuedQuestion.QueueStatus.PENDING || item.status == QueuedQuestion.QueueStatus.QUEUED
                        StatusBadge(
                            label = item.status.name,
                            containerColor = if (isPending) AmberBg else EmeraldBg,
                            contentColor = if (isPending) AmberWarning else EmeraldGreen
                        )
                        Text(text = "ID: ${item.id.take(8)}", color = SlateText, fontSize = 11.sp)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = item.question,
                        fontWeight = FontWeight.Bold,
                        color = LightText,
                        fontSize = 14.sp
                    )

                    item.answer?.let { ans ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Answer: $ans",
                            color = EmeraldGreen,
                            fontSize = 13.sp
                        )
                    }

                    item.citationQuote?.let { quote ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Citation: \"$quote\"",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    }
                }
            }
        }
    }
}
