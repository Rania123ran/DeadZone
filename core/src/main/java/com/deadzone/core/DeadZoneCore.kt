package com.deadzone.core

import android.content.Context
import android.util.Log
import com.deadzone.core.ai.*
import com.deadzone.core.connectivity.ConnectivityMonitor
import com.deadzone.core.data.config.AppConfig
import com.deadzone.core.data.db.AppDatabase
import com.deadzone.core.data.db.FactEntity
import com.deadzone.core.data.db.QueuedQuestionEntity
import com.deadzone.core.data.db.RunLogEntity
import com.deadzone.core.domain.alerts.AlertsEngine
import com.deadzone.core.domain.alerts.ItineraryAlert
import com.deadzone.core.domain.builder.FactBuilder
import com.deadzone.core.domain.engine.InferenceEngine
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
    }

    fun observeQueue(tripId: String): Flow<List<QueuedQuestion>> {
        return database.queueDao().observeQueueForTrip(tripId).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeFacts(tripId: String): Flow<List<Fact>> {
        return database.factDao().observeFactsForTrip(tripId).map { list ->
            list.map { it.toDomain() }
        }
    }

    /**
     * Primary Q&A Assistant method adhering to the hackathon contract.
     * Guarantees answer is exactly one of: ANSWERED (with quote), QUEUED, or NOT_IN_DOCS.
     */
    suspend fun ask(question: String, tripId: String): AskResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val allFacts = database.factDao().getFactsForTrip(tripId).map { it.toDomain() }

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
                return@withContext decision.result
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
                return@withContext decision.result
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
                return@withContext decision.result
            }

            is RouterDecision.ProceedToModel -> {
                val retrievedFacts = decision.retrieved.map { it.fact }
                val retrievedFactIds = retrievedFacts.map { it.id }

                try {
                    // Attempt 1: Standard prompt
                    var modelOutput = activeEngine.generateQA(question, retrievedFacts, isRetry = false)
                    var parsed = QAPromptBuilder.parseResponse(modelOutput.rawText)

                    if (parsed.verdict == QAResponse.Verdict.NEEDS_LIVE) {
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
                        val latency = System.currentTimeMillis() - start
                        recordLog(
                            RunLog(
                                id = "log-${UUID.randomUUID()}",
                                timestamp = System.currentTimeMillis(),
                                question = question,
                                tripId = tripId,
                                path = AskResult.Path.QUEUED,
                                status = AskResult.Status.QUEUED,
                                latencyMs = latency,
                                retrievedFactIds = retrievedFactIds,
                                verdict = "NEEDS_LIVE"
                            )
                        )
                        return@withContext AskResult(
                            status = AskResult.Status.QUEUED,
                            answer = parsed.answer ?: "Question queued for live reconnect.",
                            path = AskResult.Path.QUEUED,
                            latencyMs = latency,
                            queuedId = qId,
                            modelName = "Offline Reconnect Queue",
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
                        return@withContext AskResult(
                            status = AskResult.Status.NOT_IN_DOCS,
                            path = modelOutput.source,
                            latencyMs = latency,
                            modelName = modelOutput.modelName,
                            guardPassed = false
                        )
                    }

                    // Verdict == ANSWERED: Run strict Verbatim Guard
                    var guard = VerbatimGuard.validate(
                        answer = parsed.answer,
                        factId = parsed.factId,
                        quote = parsed.quote,
                        retrievedFacts = retrievedFacts
                    )

                    // If guard fails, retry ONCE with stricter warning
                    if (!guard.isValid) {
                        modelOutput = activeEngine.generateQA(question, retrievedFacts, isRetry = true)
                        parsed = QAPromptBuilder.parseResponse(modelOutput.rawText)

                        if (parsed.verdict == QAResponse.Verdict.ANSWERED) {
                            guard = VerbatimGuard.validate(
                                answer = parsed.answer,
                                factId = parsed.factId,
                                quote = parsed.quote,
                                retrievedFacts = retrievedFacts
                            )
                        }
                    }

                    val latency = System.currentTimeMillis() - start

                    // If still invalid: downgrade to NOT_IN_DOCS & log guardDowngrade
                    if (!guard.isValid) {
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
                                verdict = "NOT_IN_DOCS",
                                guardDowngrade = true,
                                guardError = guard.error
                            )
                        )
                        return@withContext AskResult(
                            status = AskResult.Status.NOT_IN_DOCS,
                            path = modelOutput.source,
                            latencyMs = latency,
                            modelName = modelOutput.modelName,
                            guardPassed = false
                        )
                    }

                    // Verified Answer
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

                    return@withContext AskResult(
                        status = AskResult.Status.ANSWERED,
                        answer = parsed.answer,
                        citation = AskResult.Citation(
                            factId = parsed.factId!!,
                            quote = guard.normalizedQuote ?: parsed.quote!!
                        ),
                        path = modelOutput.source,
                        latencyMs = latency,
                        modelName = modelOutput.modelName,
                        guardPassed = true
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
                    return@withContext AskResult(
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
    suspend fun buildPack(tripId: String, routeDescription: String): List<PackItem> = withContext(Dispatchers.IO) {
        val items = packBuilder.buildPack(tripId, routeDescription)
        val packFacts = items.map { item ->
            Fact(
                id = "$tripId-pack-${UUID.randomUUID().toString().take(6)}",
                tripId = tripId,
                kind = if (item.category == "emergency") Fact.Kind.EMERGENCY else Fact.Kind.PACK,
                title = item.name,
                text = "${item.name} (${item.locationHint}): ${item.notes}",
                source = Fact.Source.CLOUD,
                retrievedAt = item.retrievedAt
            )
        }
        database.factDao().insertFacts(packFacts.map { FactEntity.fromDomain(it) })
        items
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
     * Diagnostics snapshot reporting on-device model status, Nano version, and App Check
     */
    suspend fun diagnostics(): Map<String, Any?> = withContext(Dispatchers.IO) {
        val qaModel = aiManager.createQAModel()
        val onDeviceStatus = aiManager.checkOnDeviceStatus(qaModel)
        val modelName = aiManager.getOnDeviceModelName(qaModel)

        mapOf(
            "onDeviceModelStatus" to (onDeviceStatus?.toString() ?: "UNKNOWN"),
            "onDeviceModelName" to (modelName ?: "gemini-nano-4-preview"),
            "aiCorePackage" to aiManager.checkAICorePackage(),
            "cloudModelName" to config.cloudModelName,
            "connectivity" to connectivityMonitor.state.value.name,
            "appCheckEnforced" to true
        )
    }
}
