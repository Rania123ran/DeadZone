package com.deadzone.app.ui

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deadzone.app.ui.screens.UiChatMessage
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.ConnectivityState
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import com.deadzone.core.service.RoutePlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExpeditionCheckpoint(
    val id: String,
    val name: String,
    val elevation: String,
    val distanceKm: String,
    val predictedSignal: ConnectivityState,
    val description: String
)

data class MapTargetLocation(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val title: String,
    val factId: String? = null
)

data class TripSummary(
    val id: String,
    val title: String,
    val dates: String,
    val description: String,
    val origin: String = "",
    val destination: String = ""
)

class DeadZoneViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs: SharedPreferences = application.getSharedPreferences("deadzone_copilot_prefs", Context.MODE_PRIVATE)

    private val _selectedTrip = MutableStateFlow(prefs.getString("active_trip_id", "manali-leh-2026") ?: "manali-leh-2026")
    val selectedTrip = _selectedTrip.asStateFlow()
    val targetMapLocation = mutableStateOf<MapTargetLocation?>(null)

    fun navigateToMapLocation(lat: Double?, lng: Double?, title: String, factId: String?) {
        targetMapLocation.value = MapTargetLocation(lat, lng, title, factId)
    }

    fun clearTargetMapLocation() {
        targetMapLocation.value = null
    }

    val availableTrips = mutableStateListOf(
        TripSummary(
            id = "manali-leh-2026",
            title = "Manali to Leh Himalayan Traverse",
            dates = "June 12 - 18, 2026",
            description = "High-altitude Himalayan route crossing Atal Tunnel, Baralacha La, Tanglang La.",
            origin = "Manali",
            destination = "Leh"
        )
    )

    fun initTripsSync(core: DeadZoneCore) {
        viewModelScope.launch {
            core.observeTrips().collect { tripEntities ->
                if (tripEntities.isNotEmpty()) {
                    availableTrips.clear()
                    tripEntities.forEach { te ->
                        availableTrips.add(
                            TripSummary(
                                id = te.id,
                                title = te.title,
                                dates = te.travelDate,
                                description = te.description,
                                origin = te.origin,
                                destination = te.destination
                            )
                        )
                    }
                    if (availableTrips.none { it.id == selectedTrip.value }) {
                        val fallbackId = availableTrips.first().id
                        selectTrip(fallbackId)
                    }
                }
            }
        }
    }

    val checkpoints = mutableStateListOf(
        ExpeditionCheckpoint(
            id = "cp-1",
            name = "Manali ISBT",
            elevation = "2,050m",
            distanceKm = "0 km",
            predictedSignal = ConnectivityState.ONLINE,
            description = "HRTC Morning Express Bus departure point (Seat 14B)."
        ),
        ExpeditionCheckpoint(
            id = "cp-2",
            name = "Atal Tunnel North Portal",
            elevation = "3,100m",
            distanceKm = "28 km",
            predictedSignal = ConnectivityState.OFFLINE,
            description = "Entering dead-zone corridor. Radio blackout inside tunnel."
        ),
        ExpeditionCheckpoint(
            id = "cp-3",
            name = "Keylong",
            elevation = "3,080m",
            distanceKm = "71 km",
            predictedSignal = ConnectivityState.WEAK,
            description = "District headquarters. Hotel Dekyid check-in, intermittent BSNL/Jio."
        ),
        ExpeditionCheckpoint(
            id = "cp-4",
            name = "Tandi Fuel Station",
            elevation = "2,570m",
            distanceKm = "79 km",
            predictedSignal = ConnectivityState.WEAK,
            description = "CRITICAL: Last petrol pump before Karu (365 km with zero fuel stations)."
        ),
        ExpeditionCheckpoint(
            id = "cp-5",
            name = "Baralacha La Pass",
            elevation = "4,890m",
            distanceKm = "145 km",
            predictedSignal = ConnectivityState.OFFLINE,
            description = "Severe altitude pass. Snow corridor, complete dead zone."
        ),
        ExpeditionCheckpoint(
            id = "cp-6",
            name = "Sarchu Camp Checkpoint",
            elevation = "4,290m",
            distanceKm = "177 km",
            predictedSignal = ConnectivityState.OFFLINE,
            description = "HP-Ladakh boundary. Seasonal transit tents, police checkpost."
        ),
        ExpeditionCheckpoint(
            id = "cp-7",
            name = "Tanglang La Pass",
            elevation = "5,328m",
            distanceKm = "365 km",
            predictedSignal = ConnectivityState.OFFLINE,
            description = "Second highest motorable pass in the world. Oxygen depletion zone."
        ),
        ExpeditionCheckpoint(
            id = "cp-8",
            name = "Karu & Leh",
            elevation = "3,500m",
            distanceKm = "473 km",
            predictedSignal = ConnectivityState.ONLINE,
            description = "Expedition terminus. Fuel, medical centers, and full 4G/WiFi connectivity restored."
        )
    )

    val currentCheckpointIndex = mutableIntStateOf(0)

    val messages = mutableStateListOf<UiChatMessage>()

    val isThinking = mutableStateOf(false)

    fun markCurrentStage(index: Int) {
        if (index in 0 until checkpoints.size) {
            currentCheckpointIndex.intValue = index
        }
    }

    fun addTrip(
        core: DeadZoneCore,
        origin: String,
        destination: String,
        travelDate: String,
        travelMode: String,
        preferences: String
    ): String {
        val newId = "trip-${System.currentTimeMillis()}"
        val title = "$origin to $destination Traverse"
        val desc = "Expedition via $travelMode from $origin to $destination on $travelDate. Preferences: $preferences."

        availableTrips.add(
            TripSummary(
                id = newId,
                title = title,
                dates = travelDate,
                description = desc,
                origin = origin,
                destination = destination
            )
        )
        selectTrip(newId)

        viewModelScope.launch {
            core.saveTrip(
                id = newId,
                title = title,
                origin = origin,
                destination = destination,
                travelDate = travelDate,
                travelMode = travelMode,
                preferences = preferences,
                description = desc,
                isDemoTrip = false
            )
        }
        return newId
    }

    fun addTrip(title: String, dates: String, description: String): String {
        val newId = "trip-${System.currentTimeMillis()}"
        availableTrips.add(
            TripSummary(
                id = newId,
                title = title,
                dates = dates,
                description = description
            )
        )
        selectTrip(newId)
        return newId
    }

    fun saveRouteStops(core: DeadZoneCore, tripId: String, stops: List<RoutePlace>) = viewModelScope.async {
        core.routes.saveStops(tripId, stops)
    }

    fun selectTrip(id: String) {
        if (id == selectedTrip.value) return
        if (availableTrips.none { it.id == id }) return
        currentCheckpointIndex.intValue = 0
        clearTargetMapLocation()
        messages.clear()
        _selectedTrip.value = id
        prefs.edit().putString("active_trip_id", id).apply()
    }

    fun sendQuestion(query: String, core: DeadZoneCore) {
        val q = query.trim()
        if (q.isEmpty() || isThinking.value) return

        val questionTripId = selectedTrip.value
        messages.add(UiChatMessage(isUser = true, text = q))
        isThinking.value = true

        viewModelScope.launch {
            try {
                val askResult = core.ask(q, questionTripId)
                if (selectedTrip.value != questionTripId) return@launch
                val responseText = when (askResult.status) {
                    AskResult.Status.ANSWERED -> askResult.answer ?: "Answer verified against offline documents."
                    AskResult.Status.REQUIRES_LIVE_CHECK -> askResult.answer ?: "I have saved route and checkpoint info, but I cannot verify live road/weather conditions without internet. Connect to a network to check the latest status."
                    AskResult.Status.QUEUED -> askResult.answer ?: "Question queued for live reconnect."
                    AskResult.Status.NOT_IN_DOCS -> "This query is not covered in your verified offline travel documents. To prevent hallucinations in the dead zone, no answer is invented."
                    AskResult.Status.ERROR -> askResult.answer ?: "An error occurred during query processing."
                }
                messages.add(UiChatMessage(isUser = false, text = responseText, result = askResult))
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (selectedTrip.value != questionTripId) return@launch
                messages.add(
                    UiChatMessage(
                        isUser = false,
                        text = "Exception: ${t.javaClass.simpleName}: ${t.message}",
                        result = AskResult(
                            status = AskResult.Status.ERROR,
                            answer = t.message,
                            path = AskResult.Path.RETRIEVAL_ONLY,
                            latencyMs = 0L
                        )
                    )
                )
            } finally {
                isThinking.value = false
            }
        }
    }
}
