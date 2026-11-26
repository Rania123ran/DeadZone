package com.deadzone.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deadzone.app.DebugActivity
import com.deadzone.app.ui.components.AppCard
import com.deadzone.app.ui.components.SectionTitle
import com.deadzone.app.ui.components.StatusBadge
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore

@Composable
fun SettingsScreen(
    core: DeadZoneCore,
    onNavigateBack: (() -> Unit)? = null
) {
    if (onNavigateBack != null) {
        androidx.activity.compose.BackHandler(onBack = onNavigateBack)
    }

    val context = LocalContext.current
    var diagMap by remember { mutableStateOf<Map<String, Any?>>(emptyMap()) }

    LaunchedEffect(Unit) {
        diagMap = core.diagnostics()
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onNavigateBack != null) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LightText)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Column {
                    Text(
                        text = "Settings & Diagnostics",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = LightText
                    )
                    Text(
                        text = "Hardware diagnostics & AI Engine telemetry",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateText
                    )
                }
            }
        }

        // Hardware Diagnostics Entry Point Card
        item {
            AppCard(
                borderColor = BluePrimary,
                backgroundColor = Color(0xFF132238)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        label = "HARDWARE TEST HARNESS",
                        containerColor = Color(0xFF1E3A8A),
                        contentColor = BluePrimary
                    )
                    Icon(Icons.Default.Build, contentDescription = null, tint = BluePrimary)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "5-Step AICore & Gemini Nano Harness",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LightText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Run low-level hardware tests for AICore status, model downloads, GPU warmup, and on-device inference.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateText
                )

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val intent = Intent(context, DebugActivity::class.java)
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Launch Hardware DebugActivity")
                }
            }
        }

        // Active Telemetry & Config Card
        item {
            AppCard(
                backgroundColor = Color(0xFF121B22),
                borderColor = Color(0xFF22313D)
            ) {
                SectionTitle(
                    title = "AI Logic Engine Architecture",
                    subtitle = "Real runtime configuration parameters"
                )
                Spacer(modifier = Modifier.height(12.dp))

                DiagRow("Hybrid Mode", diagMap["hybridMode"]?.toString() ?: "PREFER_ON_DEVICE (Hybrid)")
                DiagRow("On-Device Status", diagMap["onDeviceModelStatus"]?.toString() ?: "Querying...")
                DiagRow("Active Fallback Engine", diagMap["activeFallbackPath"]?.toString() ?: "Cloud AI · gemini-3.8-flash")
                DiagRow("Cloud Model", diagMap["cloudModelName"]?.toString() ?: "gemini-3.8-flash")
                DiagRow("Cloud Fallback", diagMap["fallbackCloudModelName"]?.toString() ?: "gemini-3.8-flash-lite")
                DiagRow("Cloud Grounding", "Google Search & Maps (ONLY_IN_CLOUD)")
                DiagRow("On-Device Option", "PREVIEW_FAST (Gemini Nano 4)")
                DiagRow("App Check Debug Provider", "Enforced (Replay Protected)")
                DiagRow("Google AICore", diagMap["aiCorePackage"]?.toString() ?: "Querying...")
                DiagRow("Offline Vault", "Room SQLite (deadzone_copilot.db)")
            }
        }

        // App Information Card
        item {
            AppCard(
                backgroundColor = Color(0xFF121B22),
                borderColor = Color(0xFF22313D)
            ) {
                SectionTitle(title = "About DeadZone Co-Pilot")
                Spacer(modifier = Modifier.height(10.dp))
                DiagRow("Application", "DeadZone Co-Pilot")
                DiagRow("Version", "1.0.0 (Release Candidate)")
                DiagRow("Target Architecture", "Samsung Galaxy S24 FE (API 35+)")
                DiagRow("License", "Apache License 2.0")
            }
        }
    }
}

@Composable
fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = SlateText, fontSize = 13.sp)
        Text(
            text = value,
            color = LightText,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp
        )
    }
}
