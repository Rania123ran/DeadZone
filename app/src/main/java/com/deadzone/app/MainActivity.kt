package com.deadzone.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.deadzone.app.ui.screens.*
import com.deadzone.app.ui.theme.*

enum class AppTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    ASSISTANT("Co-Pilot", Icons.Default.QuestionAnswer),
    TRIPS("Trips", Icons.Default.Luggage),
    OFFLINE("Offline", Icons.Default.CloudOff),
    SETTINGS("Settings", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val core = (application as DeadZoneApp).core

        setContent {
            DeadZoneTheme {
                var selectedTab by remember { mutableStateOf(AppTab.HOME) }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Navy900,
                    bottomBar = {
                        NavigationBar(
                            containerColor = Navy800,
                            contentColor = SlateText
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.title
                                        )
                                    },
                                    label = { Text(tab.title) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = LightText,
                                        selectedTextColor = LightText,
                                        indicatorColor = BlueAccent,
                                        unselectedIconColor = SlateText,
                                        unselectedTextColor = SlateText
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        color = Navy900
                    ) {
                        when (selectedTab) {
                            AppTab.HOME -> HomeScreen(
                                core = core,
                                onNavigateToAssistant = { selectedTab = AppTab.ASSISTANT },
                                onNavigateToTrips = { selectedTab = AppTab.TRIPS },
                                onNavigateToOffline = { selectedTab = AppTab.OFFLINE }
                            )
                            AppTab.ASSISTANT -> AssistantScreen(core = core)
                            AppTab.TRIPS -> TripsScreen(core = core)
                            AppTab.OFFLINE -> OfflineScreen(core = core)
                            AppTab.SETTINGS -> SettingsScreen(core = core)
                        }
                    }
                }
            }
        }
    }
}
