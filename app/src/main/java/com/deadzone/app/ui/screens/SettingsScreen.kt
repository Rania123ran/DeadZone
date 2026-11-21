package com.deadzone.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
    core: DeadZoneCore
) {
    val context = LocalContext.current
    var diagMap by remember { mutableStateOf<Map<String, Any?>>(emptyMap()) }

    LaunchedEffect(Unit) {
        diagMap = core.diagnostics()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy900)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings & Diagnostics",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = LightText
            )
            Text(
                text = "Hardware diagnostics & AI Engine configuration",
                style = MaterialTheme.typography.bodySmall,
                color = SlateText
            )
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
                    text = "Direct interactive test suite to Check Status, Stream Download progress, Warm Up the engine, and execute raw on-device and pipeline calls with live logcat telemetry.",
                    color = SlateText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val intent = Intent(context, DebugActivity::class.java)
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Launch Hardware Diagnostics (DebugActivity)")
                }
            }
        }

        // Live Engine Diagnostics Snapshot
        item {
            AppCard {
                SectionTitle(
                    title = "AI Engine Configuration",
                    subtitle = "Firebase AI Logic & On-Device Configuration"
                )
                Spacer(modifier = Modifier.height(12.dp))

                DiagRow("Cloud Model (Fallback)", core.config.cloudModelName)
                DiagRow("Cloud Grounding Model", core.config.cloudGroundingModelName)
                DiagRow("On-Device Option", "PREVIEW_FAST (Gemini Nano 4)")
                DiagRow("App Check Debug Provider", "Enforced (Replay Protected)")
                DiagRow("Google AICore", diagMap["aiCorePackage"]?.toString() ?: "Querying...")
                DiagRow("On-Device Status", diagMap["onDeviceModelStatus"]?.toString() ?: "Querying...")
            }
        }

        // App Information Card
        item {
            AppCard {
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
