package com.deadzone.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.deadzone.app.ui.DeadZoneViewModel
import com.deadzone.app.ui.screens.*
import com.deadzone.app.ui.theme.*

enum class AppTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    ROUTE("Route", Icons.Default.Map),
    TRAVEL_AI("Travel AI", Icons.Default.AutoAwesome),
    TRAVEL_PACK("Travel Pack", Icons.Default.Luggage)
}

enum class ActiveScreen {
    TABS,
    OFFLINE_CENTER,
    SETTINGS_DIAGNOSTICS
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val core = (application as DeadZoneApp).core

        setContent {
            DeadZoneTheme {
                val deadZoneViewModel: DeadZoneViewModel = viewModel()
                LaunchedEffect(core) {
                    deadZoneViewModel.initTripsSync(core)
                }

                var openCreateTrip by remember { mutableStateOf(false) }
                val selectedTripId by deadZoneViewModel.selectedTrip.collectAsState()
                var selectedTab by remember { mutableStateOf(AppTab.HOME) }
                var fullscreenRoute by remember { mutableStateOf(false) }
                var activeScreen by remember { mutableStateOf(ActiveScreen.TABS) }

                when (activeScreen) {
                    ActiveScreen.OFFLINE_CENTER -> {
                        BackHandler { activeScreen = ActiveScreen.TABS }
                        OfflineScreen(
                            core = core,
                            tripId = selectedTripId,
                            onNavigateBack = { activeScreen = ActiveScreen.TABS }
                        )
                    }

                    ActiveScreen.SETTINGS_DIAGNOSTICS -> {
                        BackHandler { activeScreen = ActiveScreen.TABS }
                        SettingsScreen(
                            core = core,
                            onNavigateBack = { activeScreen = ActiveScreen.TABS }
                        )
                    }

                    ActiveScreen.TABS -> {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Navy900,
                            bottomBar = {
                                if (selectedTab != AppTab.ROUTE || !fullscreenRoute) NavigationBar(
                                    containerColor = Color(0xFF0B1320),
                                    contentColor = SlateText,
                                    tonalElevation = 6.dp
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { selectedTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = tab.icon,
                                                    contentDescription = tab.title,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.title,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 11.sp
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ExpeditionLime,
                                                selectedTextColor = ExpeditionLime,
                                                indicatorColor = ExpeditionLime.copy(alpha = 0.16f),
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
                                        viewModel = deadZoneViewModel,
                                        onNavigateToAssistant = { selectedTab = AppTab.TRAVEL_AI },
                                        onNavigateToRoute = { selectedTab = AppTab.ROUTE },
                                        onNavigateToTrips = { selectedTab = AppTab.TRAVEL_PACK },
                                        onCreateTrip = {
                                            openCreateTrip = true
                                            selectedTab = AppTab.TRAVEL_PACK
                                        },
                                        onNavigateToOffline = { activeScreen = ActiveScreen.OFFLINE_CENTER },
                                        onNavigateToSettings = { activeScreen = ActiveScreen.SETTINGS_DIAGNOSTICS }
                                    )
                                    AppTab.ROUTE -> RouteScreen(
                                        core = core,
                                        viewModel = deadZoneViewModel,
                                        onNavigateToPack = { selectedTab = AppTab.TRAVEL_PACK },
                                        fullscreen = fullscreenRoute,
                                        onFullscreenChange = { fullscreenRoute = it },
                                        onAskAi = { prompt ->
                                            deadZoneViewModel.sendQuestion(prompt, core)
                                            selectedTab = AppTab.TRAVEL_AI
                                        }
                                    )
                                    AppTab.TRAVEL_AI -> AssistantScreen(
                                        core = core,
                                        viewModel = deadZoneViewModel,
                                        onOpenOnMap = { selectedTab = AppTab.ROUTE },
                                        onNavigateBack = { selectedTab = AppTab.HOME }
                                    )
                                    AppTab.TRAVEL_PACK -> TripsScreen(
                                        core = core,
                                        createTripRequested = openCreateTrip,
                                        onCreateTripRequestHandled = { openCreateTrip = false },
                                        viewModel = deadZoneViewModel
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
