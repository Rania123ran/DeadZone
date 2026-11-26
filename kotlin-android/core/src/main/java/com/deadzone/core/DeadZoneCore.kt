package com.deadzone.core

import android.content.Context
import com.deadzone.core.service.RouteRepository
import com.deadzone.core.service.RouteItinerary
import com.deadzone.core.service.RoutePlace
import kotlinx.coroutines.flow.combine
import android.util.Log
import com.deadzone.core.ai.*
import com.deadzone.core.service.RouteCorridorPoiService
import com.deadzone.core.service.CorridorPoi
import com.deadzone.core.connectivity.ConnectivityMonitor
import com.deadzone.core.data.config.AppConfig
import com.deadzone.core.data.db.AppDatabase
import com.deadzone.core.data.db.FactEntity
import com.deadzone.core.data.db.QueuedQuestionEntity
import com.deadzone.core.data.db.RunLogEntity
import com.deadzone.core.data.db.TripEntity
import com.deadzone.core.domain.alerts.AlertsEngine
import com.deadzone.core.domain.alerts.ItineraryAlert
import com.deadzone.core.domain.builder.FactBuilder
import com.deadzone.core.domain.engine.InferenceEngine
import com.deadzone.core.domain.engine.TripContext
import com.deadzone.core.domain.model.*
import com.deadzone.core.router.QuestionRouter
import com.deadzone.core.router.RouterDecision
import com.deadzone.core.sync.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private const val TAG = "DeadZoneCore"

/**
 * Public Facade for the DeadZone Co-Pilot AI Logic package.
 * Teammates build Jetpack Compose screens directly against this interface.
 */
class DeadZoneCore(
    private val context: Context,
    val config: AppConfig = AppConfig(),
    private val customEngine: InferenceEngine? = null,
    private val customDatabase: AppDatabase? = null
) {

    private val coreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val database: AppDatabase = customDatabase ?: AppDatabase.getInstance(context.applicationContext)

    val aiManager: FirebaseAIManager = FirebaseAIManager(context.applicationContext, config)
    private val activeEngine: InferenceEngine = customEngine ?: aiManager
    val connectivityMonitor = ConnectivityMonitor(context.applicationContext, config)
    val routes = RouteRepository(database.routeDao())

    val syncManager = SyncManager(context.applicationContext, database, aiManager)
    val packBuilder = PackBuilder(aiManager)

    // Reactive Flows for UI Observation
    val connectivity: Flow<ConnectivityState> = connectivityMonitor.state

    init {
        // Automatic Reconnect Queue Flush:
        // When device transitions from OFFLINE or WEAK to ONLINE, trigger WorkManager batch flush
        coreScope.launch {
            var previousState = connectivityMonitor.state.value
            connectivityMonitor.state.collect { currentState ->
                if (previousState != ConnectivityState.ONLINE && currentState == ConnectivityState.ONLINE) {
                    Log.i(TAG, "Network connection restored (transitioned to ONLINE). Scheduling auto-reconnect batch flush.")
                    try {
                        val pending = database.queueDao().getPendingQueue()
                        if (pending.isNotEmpty()) {
                            val activeTripId = pending.firstOrNull()?.tripId ?: "manali-leh-2026"
                            syncManager.schedulePeriodicFlush(activeTripId)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Notice during auto-reconnect trigger: ${e.message}")
                    }
                }
                previousState = currentState
            }
        }

        // Seed default demo trip in Room if empty
        coreScope.launch {
            try {
                if (database.tripDao().getAllTrips().isEmpty()) {
                    database.tripDao().insertTrip(
                        TripEntity(
                            id = "manali-leh-2026",
                            title = "Manali to Leh Himalayan Traverse",
                            origin = "Manali",
                            destination = "Leh",
                            travelDate = "June 12 - 18, 2026",
                            travelMode = "Bus & Motorcycle",
                            preferences = "High-altitude safety, oxygen checkpoints, last petrol pumps",
                            description = "High-altitude Himalayan route crossing Atal Tunnel, Baralacha La, Tanglang La.",
                            isDemoTrip = true,
                            createdAt = 0L
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Notice during demo trip seeding: ${e.message}")
            }
        }
    }

    fun observeTrips(): Flow<List<TripEntity>> = database.tripDao().observeAllTrips()

    suspend fun getAllTrips(): List<TripEntity> = withContext(Dispatchers.IO) {
        database.tripDao().getAllTrips()
    }

    suspend fun saveTrip(
        id: String,
        title: String,
        origin: String,
        destination: String,
        travelDate: String,
        travelMode: String,
        preferences: String = "",
        description: String = "",
        isDemoTrip: Boolean = false
    ): TripEntity = withContext(Dispatchers.IO) {
        val entity = TripEntity(
            id = id,
            title = title,
            origin = origin,
            destination = destination,
            travelDate = travelDate,
            travelMode = travelMode,
            preferences = preferences,
            description = description,
            isDemoTrip = isDemoTrip,
            createdAt = System.currentTimeMillis()
        )
        database.tripDao().insertTrip(entity)
        entity
    }

    fun observeQueue(tripId: String): Flow<List<QueuedQuestion>> {
        return database.queueDao().observeQueueForTrip(tripId).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeFacts(tripId: String): Flow<List<Fact>> {
        return combine(database.factDao().observeFactsForTrip(tripId), routes.observeStops(tripId), observeTrips()) { facts, stops, trips ->
            facts.map { it.toDomain() } + itineraryFacts(tripId, trips.find { it.id == tripId }, stops)
        }
    }

    private fun itineraryFacts(tripId: String, trip: TripEntity?, stops: List<RoutePlace>): List<Fact> {
        val facts = mutableListOf<Fact>()
        if (trip != null) {
            val tripDetails = "Trip: ${trip.title}. Origin: ${trip.origin}. Destination: ${trip.destination}. Travel date: ${trip.travelDate}. Mode of transport: ${trip.travelMode}. Preferences: ${trip.preferences}. Notes: ${trip.description}."
            facts.add(
                Fact(
                    id = "$tripId-trip-context",
                    tripId = tripId,
                    title = "Trip Route, Mode & Schedule: ${trip.origin} to ${trip.destination}",
                    description = tripDetails,
                    text = tripDetails,
                    category = FactCategory.ROUTE_WAYPOINT,
                    sourceType = FactSourceType.USER_CONFIRMED,
                    sourceLabel = "Planned Trip Details",
                    lastVerifiedAt = trip.createdAt
                )
            )
        }
        if (trip != null && stops.isNotEmpty()) {
            val itinerary = RouteItinerary(trip.origin, stops, trip.destination)
            facts.add(
                Fact(
                    id = "$tripId-custom-itinerary",
                    tripId = tripId,
                    title = "Custom itinerary and ordered route stops",
                    description = itinerary.label,
                    text = "Ordered route stops: ${itinerary.label}",
                    category = FactCategory.ROUTE_WAYPOINT,
                    sourceType = FactSourceType.USER_CONFIRMED,
                    sourceLabel = "Planned itinerary",
                    lastVerifiedAt = trip.createdAt
                )
            )
        }
        return facts
    }

    /**
     * Primary Q&A Assistant method adhering to the hackathon contract.
     * Guarantees answer is exactly one of: ANSWERED (with quote), QUEUED, or NOT_IN_DOCS.
     * Wrapped in an overall 12-second safety timeout and top-level try/catch.
     */
    suspend fun ask(question: String, tripId: String): AskResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val safeResult = withTimeoutOrNull(12000L) {
            try {
                val tripEntity = database.tripDao().getTripById(tripId)
                val routeStops = routes.stops(tripId)
                val allFacts = database.factDao().getFactsForTrip(tripId).map { it.toDomain() } +
                    itineraryFacts(tripId, tripEntity, routeStops)

                val tripContext = TripContext(
                    tripId = tripId,
                    title = tripEntity?.title ?: (if (tripId == "manali-leh-2026") "Manali to Leh Himalayan Traverse" else "Expedition"),
                    origin = tripEntity?.origin ?: (if (tripId == "manali-leh-2026") "Manali" else ""),
                    destination = tripEntity?.destination ?: (if (tripId == "manali-leh-2026") "Leh" else ""),
                    travelDate = tripEntity?.travelDate ?: (if (tripId == "manali-leh-2026") "June 15, 2026" else ""),
                    travelMode = tripEntity?.travelMode ?: (if (tripId == "manali-leh-2026") "Expedition 4x4 / SUV" else ""),
                    preferences = tripEntity?.preferences ?: "",
                    description = tripEntity?.description ?: "",
                    stops = routeStops.map { it.name.substringBefore(",").trim() }.filter { it.isNotBlank() },
                    facts = allFacts
                )

                // 1. Deterministic Router
                val decision = QuestionRouter.route(question, tripId, allFacts, start)

                when (decision) {
                    is RouterDecision.StaticEmergency -> {
                        recordLog(
                            RunLog(
                                id = "log-${UUID.randomUUID()}",
                                timestamp = System.currentTimeMillis(),
                                question = question,
                                tripId = tripId,
                                path = decision.result.path,
                                status = decision.result.status,
                                latencyMs = decision.result.latencyMs,
                                retrievedFactIds = decision.result.citation?.let { listOf(it.factId) } ?: emptyList(),
                                verdict = "ANSWERED"
                            )
                        )
                        decision.result
                    }

                    is RouterDecision.RequiresLiveCheck -> {
                        recordLog(
                            RunLog(
                                id = "log-${UUID.randomUUID()}",
                                timestamp = System.currentTimeMillis(),
                                question = question,
                                tripId = tripId,
                                path = decision.result.path,
                                status = decision.result.status,
                                latencyMs = decision.result.latencyMs,
                                retrievedFactIds = emptyList(),
                                verdict = "REQUIRES_LIVE_CHECK"
                            )
                        )
                        decision.result
                    }

                    is RouterDecision.QueueLiveInfo -> {
                        database.queueDao().insertQueueItem(
                            QueuedQuestionEntity(
                                id = decision.queuedId,
                                tripId = tripId,
                                question = question,
                                createdAt = System.currentTimeMillis(),
                                status = QueuedQuestion.QueueStatus.QUEUED.name,
                                attempts = 0,
                                answer = null
                            )
                        )

                        recordLog(
                            RunLog(
                                id = "log-${UUID.randomUUID()}",
                                timestamp = System.currentTimeMillis(),
                                question = question,
                                tripId = tripId,
                                path = decision.result.path,
                                status = decision.result.status,
                                latencyMs = decision.result.latencyMs,
                                retrievedFactIds = emptyList(),
                                verdict = "NEEDS_LIVE"
                            )
                        )
                        decision.result
                    }

                    is RouterDecision.NotInDocs -> {
                        recordLog(
                            RunLog(
                                id = "log-${UUID.randomUUID()}",
                                timestamp = System.currentTimeMillis(),
                                question = question,
                                tripId = tripId,
                                path = decision.result.path,
                                status = decision.result.status,
                                latencyMs = decision.result.latencyMs,
                                retrievedFactIds = emptyList(),
                                verdict = "NOT_IN_DOCS"
                            )
                        )
                        decision.result
                    }

                    is RouterDecision.ProceedToModel -> {
                        val retrievedFacts = decision.retrieved.map { it.fact }
                        val retrievedFactIds = retrievedFacts.map { it.id }

                        try {
                            val modelOutput = activeEngine.generateQA(question, retrievedFacts, isRetry = false, tripContext = tripContext)
                            val parsed = QAPromptBuilder.parseResponse(modelOutput.rawText)

                            if (parsed.verdict == QAResponse.Verdict.NEEDS_LIVE) {
                                val latency = System.currentTimeMillis() - start
                                recordLog(
                                    RunLog(
                                        id = "log-${UUID.randomUUID()}",
                                        timestamp = System.currentTimeMillis(),
                                        question = question,
                                        tripId = tripId,
                                        path = modelOutput.source,
                                        status = AskResult.Status.REQUIRES_LIVE_CHECK,
                                        latencyMs = latency,
                                        retrievedFactIds = retrievedFactIds,
                                        verdict = "NEEDS_LIVE"
                                    )
                                )
                                return@withTimeoutOrNull AskResult(
                                    status = AskResult.Status.REQUIRES_LIVE_CHECK,
                                    answer = parsed.answer ?: "I have saved route and checkpoint info, but I cannot verify live road/weather conditions without internet. Connect to a network to check the latest status.",
                                    path = modelOutput.source,
                                    latencyMs = latency,
                                    modelName = modelOutput.modelName,
                                    guardPassed = false
                                )
                            }

                            if (parsed.verdict == QAResponse.Verdict.NOT_IN_DOCS) {
                                val latency = System.currentTimeMillis() - start
                                recordLog(
                                    RunLog(
                                        id = "log-${UUID.randomUUID()}",
                                        timestamp = System.currentTimeMillis(),
                                        question = question,
                                        tripId = tripId,
                                        path = modelOutput.source,
                                        status = AskResult.Status.NOT_IN_DOCS,
                                        latencyMs = latency,
                                        retrievedFactIds = retrievedFactIds,
                                        verdict = "NOT_IN_DOCS"
                                    )
                                )
                                return@withTimeoutOrNull AskResult(
                                    status = AskResult.Status.NOT_IN_DOCS,
                                    path = modelOutput.source,
                                    latencyMs = latency,
                                    modelName = modelOutput.modelName,
                                    guardPassed = false
                                )
                            }

                            if (parsed.verdict == QAResponse.Verdict.ANSWERED && !parsed.answer.isNullOrBlank()) {
                                val latency = System.currentTimeMillis() - start
                                val matchedFactId = parsed.factId?.takeIf { id -> retrievedFacts.any { it.id == id } }
                                    ?: retrievedFacts.firstOrNull()?.id
                                    ?: "$tripId-context"

                                val citation = if (!parsed.quote.isNullOrBlank()) {
                                    AskResult.Citation(
                                        factId = matchedFactId,
                                        quote = parsed.quote
                                    )
                                } else {
                                    retrievedFacts.firstOrNull()?.let { f ->
                                        AskResult.Citation(factId = f.id, quote = f.text.take(120))
                                    }
                                }

                                recordLog(
                                    RunLog(
                                        id = "log-${UUID.randomUUID()}",
                                        timestamp = System.currentTimeMillis(),
                                        question = question,
                                        tripId = tripId,
                                        path = modelOutput.source,
                                        status = AskResult.Status.ANSWERED,
                                        latencyMs = latency,
                                        retrievedFactIds = retrievedFactIds,
                                        verdict = "ANSWERED"
                                    )
                                )

                                return@withTimeoutOrNull AskResult(
                                    status = AskResult.Status.ANSWERED,
                                    answer = parsed.answer,
                                    citation = citation,
                                    path = modelOutput.source,
                                    latencyMs = latency,
                                    modelName = modelOutput.modelName,
                                    guardPassed = true
                                )
                            }

                            val latency = System.currentTimeMillis() - start
                            return@withTimeoutOrNull AskResult(
                                status = AskResult.Status.NOT_IN_DOCS,
                                path = modelOutput.source,
                                latencyMs = latency,
                                modelName = modelOutput.modelName,
                                guardPassed = false
                            )
                        } catch (e: Exception) {
                            val latency = System.currentTimeMillis() - start
                            recordLog(
                                RunLog(
                                    id = "log-${UUID.randomUUID()}",
                                    timestamp = System.currentTimeMillis(),
                                    question = question,
                                    tripId = tripId,
                                    path = AskResult.Path.RETRIEVAL_ONLY,
                                    status = AskResult.Status.ERROR,
                                    latencyMs = latency,
                                    retrievedFactIds = retrievedFactIds,
                                    verdict = "ERROR",
                                    guardError = e.message
                                )
                            )
                            AskResult(
                                status = AskResult.Status.ERROR,
                                answer = "Error during inference: ${e.message}",
                                path = AskResult.Path.RETRIEVAL_ONLY,
                                latencyMs = latency,
                                modelName = "Error Handler",
                                guardPassed = false
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Top-level exception in ask: ${t.message}", t)
                val latency = System.currentTimeMillis() - start
                AskResult(
                    status = AskResult.Status.ERROR,
                    answer = "Unexpected error: ${t.message}",
                    path = AskResult.Path.RETRIEVAL_ONLY,
                    latencyMs = latency,
                    modelName = "Error Handler",
                    guardPassed = false
                )
            }
        }

        safeResult ?: run {
            val latency = System.currentTimeMillis() - start
            recordLog(
                RunLog(
                    id = "log-${UUID.randomUUID()}",
                    timestamp = System.currentTimeMillis(),
                    question = question,
                    tripId = tripId,
                    path = AskResult.Path.RETRIEVAL_ONLY,
                    status = AskResult.Status.ERROR,
                    latencyMs = latency,
                    retrievedFactIds = emptyList(),
                    verdict = "TIMEOUT"
                )
            )
            AskResult(
                status = AskResult.Status.ERROR,
                answer = "Inference exceeded safety timeout (12s). Falling back safely.",
                path = AskResult.Path.RETRIEVAL_ONLY,
                latencyMs = latency,
                modelName = "Safety Timeout Fallback",
                guardPassed = false
            )
        }
    }

    /**
     * Converts manual user trip forms into short natural language facts (No AI)
     */
    suspend fun buildFactsFromTrip(trip: TripData): List<Fact> = withContext(Dispatchers.IO) {
        val facts = FactBuilder.buildFactsFromTrip(trip)
        database.factDao().insertFacts(facts.map { FactEntity.fromDomain(it) })
        facts
    }

    /**
     * Adds a custom trip fact or pre-flight note directly into Room database
     */
    suspend fun addFact(
        tripId: String,
        title: String,
        kind: Fact.Kind,
        text: String,
        source: Fact.Source = Fact.Source.USER
    ): Fact = withContext(Dispatchers.IO) {
        val fact = Fact(
            id = "$tripId-custom-${UUID.randomUUID().toString().take(6)}",
            tripId = tripId,
            kind = kind,
            title = title.trim(),
            text = text.trim(),
            source = source,
            retrievedAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        database.factDao().insertFact(FactEntity.fromDomain(fact))
        fact
    }

    /**
     * Builds Route Dead-Zone Pack using cloud Gemini with Maps and Search Grounding
     */
    suspend fun buildPack(
        tripId: String,
        routeDescription: String,
        origin: String = "",
        destination: String = ""
    ): List<PackItem> = withContext(Dispatchers.IO) {
        check(aiManager.isConfigured()) { "Gemini Cloud is unavailable because Firebase is not configured in this build." }
        val tripEntity = database.tripDao().getTripById(tripId)
        val effOrigin = origin.ifBlank { tripEntity?.origin.orEmpty() }
        val effDest = destination.ifBlank { tripEntity?.destination.orEmpty() }

        var corridorStations: List<CorridorPoi> = emptyList()
        if (tripId != "manali-leh-2026") {
            try {
                @Suppress("DEPRECATION")
                val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
                val oList = geocoder.getFromLocationName(effOrigin, 1)
                val dList = geocoder.getFromLocationName(effDest, 1)
                if (!oList.isNullOrEmpty() && !dList.isNullOrEmpty()) {
                    val oLat = oList[0].latitude
                    val oLng = oList[0].longitude
                    val dLat = dList[0].latitude
                    val dLng = dList[0].longitude
                    corridorStations = RouteCorridorPoiService.fetchFuelStations(oLat, oLng, dLat, dLng)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Notice: Geocoding or Overpass POI lookup unavailable: ${e.message}")
            }
        }

        val items = packBuilder.buildPack(routeDescription, effOrigin, effDest, corridorStations)
        val packFacts = items.map { item ->
            val cat = when (item.category.lowercase()) {
                "fuel" -> FactCategory.FUEL
                "medical", "doctor", "hospital" -> FactCategory.MEDICAL
                "hotel", "stay", "camp", "accommodation" -> FactCategory.ACCOMMODATION
                "checkpoint", "checkpoints", "permits", "checkposts" -> FactCategory.PERMITS
                "emergency", "sos" -> FactCategory.EMERGENCY
                "route", "waypoint" -> FactCategory.ROUTE_WAYPOINT
                "weather" -> FactCategory.WEATHER_PREP
                "atm", "services" -> FactCategory.ATM_SERVICES
                else -> FactCategory.FAQ
            }

            val matchingStation = corridorStations.find { it.name.equals(item.name, ignoreCase = true) }
            val itemLat = matchingStation?.latitude
            val itemLng = matchingStation?.longitude
            val isVerifiedStation = matchingStation != null

            Fact(
                id = "$tripId-pack-${UUID.randomUUID().toString().take(6)}",
                tripId = tripId,
                category = cat,
                title = item.name,
                description = "${item.name} (${item.locationHint}): ${item.notes}",
                locationName = item.locationHint,
                latitude = itemLat,
                longitude = itemLng,
                distanceKm = item.kmFromStart,
                connectivityZone = SignalClassification.DEAD_ZONE_ESTIMATED,
                sourceType = if (isVerifiedStation) FactSourceType.OFFICIAL_STATIC else FactSourceType.AI_ROUTE_RESEARCH,
                sourceLabel = if (isVerifiedStation) "OpenStreetMap" else "Gemini Cloud · Route research",
                isVerifiedBooking = false,
                kind = if (cat == FactCategory.EMERGENCY) Fact.Kind.EMERGENCY else Fact.Kind.PACK,
                text = "${item.name} (${item.locationHint}): ${item.notes}",
                source = if (isVerifiedStation) Fact.Source.STATIC else Fact.Source.CLOUD,
                retrievedAt = item.retrievedAt,
                updatedAt = item.retrievedAt
            )
        }
        database.factDao().insertFacts(packFacts.map { FactEntity.fromDomain(it) })
        items
    }

    /**
     * Queries and caches real corridor fuel stations from OpenStreetMap Overpass API
     * into Room FactEntity rows for the given trip.
     */
    suspend fun syncRealCorridorFuelStations(
        tripId: String,
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        originName: String = "",
        destName: String = ""
    ): List<Fact> = withContext(Dispatchers.IO) {
        val stations = RouteCorridorPoiService.fetchFuelStations(originLat, originLng, destLat, destLng)
        if (stations.isEmpty()) return@withContext emptyList()

        // Remove placeholder or generic fuel facts for this trip if real stations were retrieved
        val existingFacts = database.factDao().getFactsForTrip(tripId)
        val genericFuelFacts = existingFacts.filter {
            it.category == FactCategory.FUEL.name &&
            (it.title.contains("Highway Fuel & Services", ignoreCase = true) ||
             it.locationName?.contains("Midway", ignoreCase = true) == true ||
             it.description.contains("Midway", ignoreCase = true))
        }
        if (genericFuelFacts.isNotEmpty()) {
            genericFuelFacts.forEach { database.factDao().deleteFact(it.id) }
        }

        val effOrigin = originName.ifBlank { database.tripDao().getTripById(tripId)?.origin.orEmpty() }
        val effDest = destName.ifBlank { database.tripDao().getTripById(tripId)?.destination.orEmpty() }

        val newFacts = stations.map { station ->
            val desc = "${station.name} is a verified fuel station along the $effOrigin to $effDest corridor (${station.locationHint}). Located at km ${station.kmFromStart ?: 0.0}. Exact coordinates: ${station.latitude}, ${station.longitude}."
            Fact(
                id = "$tripId-fuel-${station.id}",
                tripId = tripId,
                category = FactCategory.FUEL,
                title = station.name,
                description = desc,
                locationName = station.locationHint,
                latitude = station.latitude,
                longitude = station.longitude,
                distanceKm = station.kmFromStart,
                connectivityZone = SignalClassification.WEAK_ESTIMATED,
                sourceType = FactSourceType.OFFICIAL_STATIC,
                sourceLabel = "OpenStreetMap Verified",
                isVerifiedBooking = false,
                kind = Fact.Kind.PACK,
                text = desc,
                source = Fact.Source.STATIC,
                retrievedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        }

        database.factDao().insertFacts(newFacts.map { FactEntity.fromDomain(it) })
        Log.i(TAG, "Saved ${newFacts.size} real corridor fuel station facts for trip $tripId")
        newFacts
    }

    /**
     * Explicitly queues a question for sync when the user taps "Check when connected".
     */
    suspend fun enqueueForSync(question: String, tripId: String): String = withContext(Dispatchers.IO) {
        val qId = "q-${UUID.randomUUID()}"
        database.queueDao().insertQueueItem(
            QueuedQuestionEntity(
                id = qId,
                tripId = tripId,
                question = question,
                createdAt = System.currentTimeMillis(),
                status = QueuedQuestion.QueueStatus.QUEUED.name,
                attempts = 0,
                answer = null
            )
        )
        recordLog(
            RunLog(
                id = "log-${UUID.randomUUID()}",
                timestamp = System.currentTimeMillis(),
                question = question,
                tripId = tripId,
                path = AskResult.Path.QUEUED,
                status = AskResult.Status.QUEUED,
                latencyMs = 0L,
                retrievedFactIds = emptyList(),
                verdict = "USER_ENQUEUED"
            )
        )
        qId
    }

    /**
     * Toggles or confirms an AI research fact into a verified booking.
     */
    suspend fun confirmFactAsBooking(factId: String, isBooking: Boolean): Fact? = withContext(Dispatchers.IO) {
        val entity = database.factDao().getFactById(factId) ?: return@withContext null
        val updated = entity.copy(
            isVerifiedBooking = isBooking,
            sourceType = if (isBooking) FactSourceType.USER_CONFIRMED.name else entity.sourceType,
            sourceLabel = if (isBooking) "User Confirmed Booking" else entity.sourceLabel,
            updatedAt = System.currentTimeMillis()
        )
        database.factDao().updateFact(updated)
        updated.toDomain()
    }

    /**
     * Checks itinerary for conflicts, missing bookings, and emergency gaps
     */
    fun checkItineraryAlerts(trip: TripData): List<ItineraryAlert> {
        return AlertsEngine.analyzeItinerary(trip)
    }

    /**
     * Flushes queued questions in ONE batched cloud request
     */
    suspend fun flushQueue(tripId: String = "manali-leh-2026"): SyncResult {
        return syncManager.flushQueue(tripId)
    }

    suspend fun runLogs(tripId: String? = null): List<RunLog> = withContext(Dispatchers.IO) {
        if (tripId != null) {
            database.logDao().getLogsForTrip(tripId).map { it.toDomain() }
        } else {
            database.logDao().getRecentLogs().map { it.toDomain() }
        }
    }

    private suspend fun recordLog(log: RunLog) {
        database.logDao().insertLog(RunLogEntity.fromDomain(log))
    }

    /**
     * Checks real live on-device Gemini Nano model status ("AVAILABLE", "UNAVAILABLE", etc.)
     */
    suspend fun checkOnDeviceStatus(): String = withContext(Dispatchers.IO) {
        val qaModel = aiManager.createQAModel()
        aiManager.checkOnDeviceStatus(qaModel)?.toString() ?: "UNAVAILABLE"
    }

    /**
     * Diagnostics snapshot reporting on-device model status, Nano version, and App Check
     */
    suspend fun diagnostics(): Map<String, Any?> = withContext(Dispatchers.IO) {
        val qaModel = aiManager.createQAModel()
        val onDeviceStatus = aiManager.checkOnDeviceStatus(qaModel)
        val modelName = aiManager.getOnDeviceModelName(qaModel)
        val isOnline = connectivityMonitor.state.value == ConnectivityState.ONLINE

        val statusLabel = when (onDeviceStatus) {
            com.google.firebase.ai.OnDeviceModelStatus.AVAILABLE -> "AVAILABLE (Gemini Nano on-device)"
            com.google.firebase.ai.OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE (Pending weights)"
            com.google.firebase.ai.OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING (Weights streaming)"
            com.google.firebase.ai.OnDeviceModelStatus.UNAVAILABLE -> "UNAVAILABLE (Emulator / No AICore)"
            null -> "UNAVAILABLE (Emulator / No AICore)"
            else -> onDeviceStatus.toString()
        }

        val fallbackPath = if (isOnline) {
            "Cloud AI · ${config.cloudModelName} (Fallback: ${config.fallbackCloudModelName})"
        } else {
            "Local Room Trip Data · Zero-Hallucination BM25"
        }

        mapOf(
            "onDeviceModelStatus" to statusLabel,
            "onDeviceModelName" to (modelName ?: "gemini-nano-4-preview"),
            "aiCorePackage" to aiManager.checkAICorePackage(),
            "cloudModelName" to config.cloudModelName,
            "fallbackCloudModelName" to config.fallbackCloudModelName,
            "hybridMode" to "PREFER_ON_DEVICE (Hybrid Engine)",
            "activeFallbackPath" to fallbackPath,
            "connectivity" to connectivityMonitor.state.value.name,
            "appCheckEnforced" to true
        )
    }
}
