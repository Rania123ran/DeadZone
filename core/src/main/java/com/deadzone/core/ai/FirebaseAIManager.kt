package com.deadzone.core.ai

import android.content.Context
import android.os.Build
import android.util.Log
import com.deadzone.core.data.config.AppConfig
import com.deadzone.core.domain.engine.InferenceEngine
import com.deadzone.core.domain.engine.ModelOutput
import com.deadzone.core.domain.engine.TripContext
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.retrieval.BM25Retriever
import com.google.firebase.Firebase
import com.google.firebase.ai.*
import com.google.firebase.ai.type.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min
import kotlin.random.Random

private const val TAG = "FirebaseAIManager"

/**
 * Manages Firebase AI Logic initialization, on-device Gemini Nano inference,
 * and Cloud Gemini fallbacks conforming to hackathon hard rules.
 */
class FirebaseAIManager(
    private val context: Context,
    val config: AppConfig = AppConfig()
) : InferenceEngine {

    fun isConfigured(): Boolean = try {
        com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()
    } catch (_: Exception) {
        true
    }

    /**
     * Primary Q&A Model: Prefers Gemini Nano on-device, falls back to Cloud Gemini
     */
    fun createQAModel(
        forcedMode: InferenceMode = InferenceMode.PREFER_ON_DEVICE,
        modelName: String = config.cloudModelName
    ): GenerativeModel {
        val ai = Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        )

        return ai.generativeModel(
            modelName = modelName,
            onDeviceConfig = OnDeviceConfig(
                mode = forcedMode,
                modelOption = OnDeviceModelOption.PREVIEW_FAST // Request Gemini Nano 4 (Hard Rule 2)
            ),
            generationConfig = generationConfig {
                responseMimeType = "application/json"
            }
        )
    }

    /**
     * Cloud-Only Generative Model with Grounding (Google Search / Maps)
     * Hard Rule 4: Grounding tools are ONLY_IN_CLOUD
     */
    fun createGroundedCloudModel(
        useMaps: Boolean = true,
        modelName: String = config.cloudGroundingModelName
    ): GenerativeModel {
        val ai = Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        )

        val toolsList = if (useMaps) {
            listOf(Tool.googleMaps(), Tool.googleSearch())
        } else {
            listOf(Tool.googleSearch())
        }

        return ai.generativeModel(
            modelName = modelName,
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
            tools = toolsList
        )
    }

    /**
     * Inspects on-device model status via onDeviceExtension safely
     */
    suspend fun checkOnDeviceStatus(model: GenerativeModel = createQAModel()): OnDeviceModelStatus? {
        return try {
            val status = model.onDeviceExtension?.checkStatus()
            Log.d(TAG, "OnDeviceModelStatus: $status")
            status
        } catch (t: Throwable) {
            Log.w(TAG, "Failed checking on-device status: ${t.message}")
            null
        }
    }

    /**
     * Safely retrieves on-device model name or null if unavailable / not downloaded
     */
    suspend fun getOnDeviceModelName(model: GenerativeModel = createQAModel()): String? {
        return try {
            model.onDeviceExtension?.getModelName()
        } catch (t: Throwable) {
            Log.w(TAG, "Could not fetch model name: ${t.message}")
            null
        }
    }

    /**
     * Downloads on-device Gemini Nano model with download progress reporting
     */
    fun downloadOnDeviceModel(model: GenerativeModel = createQAModel()): Flow<DownloadStatus> {
        return try {
            model.onDeviceExtension?.download() ?: emptyFlow()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed initiating on-device model download: ${t.message}", t)
            emptyFlow()
        }
    }

    /**
     * Warms up the on-device engine on Dispatchers.IO to eliminate 1st-token lag
     */
    suspend fun warmUp(model: GenerativeModel = createQAModel()): Boolean {
        return try {
            val dummyPrompt = "{\"task\":\"ping\"}"
            val response = model.generateContent(dummyPrompt)
            Log.i(TAG, "Warmup completed. Source: ${response.inferenceSource}")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "On-device warmup skipped or failed: ${t.message}")
            false
        }
    }

    suspend fun warmUpOnDeviceModel(model: GenerativeModel = createQAModel()): Boolean = warmUp(model)

    /**
     * Verifies com.google.android.aicore installation and version
     */
    fun checkAICorePackage(): String {
        return try {
            val pm = context.packageManager
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo("com.google.android.aicore", android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo("com.google.android.aicore", 0)
            }
            "Installed (v${pInfo.versionName}, code ${if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode else @Suppress("DEPRECATION") pInfo.versionCode})"
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            "Not Installed (Requires Samsung S24 / Pixel 8+ with AICore)"
        } catch (t: Throwable) {
            "Error querying AICore: ${t.message}"
        }
    }

    /**
     * Executes QA Generation conforming to the 3-second timeout contract.
     * Tries on-device Gemini Nano first, then falls back to Cloud Gemini, and finally to BM25 extraction.
     */
    /**
     * Executes QA Generation conforming to the 3-second timeout contract.
     * Tries on-device Gemini Nano first, then falls back to Cloud Gemini, and finally to local trip synthesis.
     */
    override suspend fun generateQA(
        question: String,
        facts: List<Fact>,
        isRetry: Boolean,
        tripContext: TripContext?
    ): ModelOutput {
        val prompt = QAPromptBuilder.buildPrompt(question, facts, isRetry, tripContext)
        if (!isConfigured()) {
            return synthesizeLocalTripAnswer(question, facts, tripContext)
        }

        var attempt = 0

        while (attempt <= config.maxBusyRetries) {
            try {
                // Strict 3-second timeout for on-device inference attempt
                val response = withTimeoutOrNull(3000L) {
                    createQAModel(InferenceMode.PREFER_ON_DEVICE).generateContent(prompt)
                }

                if (response != null) {
                    val rawText = response.text ?: "{}"
                    val source = when (response.inferenceSource) {
                        InferenceSource.ON_DEVICE -> AskResult.Path.ON_DEVICE
                        InferenceSource.IN_CLOUD -> AskResult.Path.CLOUD
                        else -> return synthesizeLocalTripAnswer(question, facts, tripContext)
                    }
                    val modelName = when (source) {
                        AskResult.Path.ON_DEVICE -> "Nano · On device"
                        AskResult.Path.CLOUD -> "Cloud · ${config.cloudModelName}"
                        AskResult.Path.RETRIEVAL_ONLY -> "Local Trip Data · Verified Offline Facts"
                        AskResult.Path.STATIC -> "Static · Emergency protocol"
                        AskResult.Path.QUEUED -> "Queued · Offline reconnect"
                    }
                    Log.i(TAG, "Inference completed in <3s. Source: ${response.inferenceSource} (mapped to $source)")
                    return ModelOutput(rawText = rawText, source = source, modelName = modelName)
                } else {
                    Log.w(TAG, "On-device inference attempt exceeded 3s timeout. Falling back to Cloud / Grounded extraction.")
                    break
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                val errorMsg = e.message.orEmpty()
                val isBusy = errorMsg.contains("BUSY", ignoreCase = true) || errorMsg.contains("busy", ignoreCase = true)
                val isBackgroundBlocked = errorMsg.contains("BACKGROUND_USE_BLOCKED", ignoreCase = true) ||
                    errorMsg.contains("background", ignoreCase = true)

                if (isBackgroundBlocked) {
                    Log.e(TAG, "BACKGROUND_USE_BLOCKED: On-device Gemini Nano requires foreground execution.")
                    break
                }

                if (isBusy && attempt < config.maxBusyRetries) {
                    val baseDelay = 300L * (1 shl attempt)
                    val jitter = Random.nextLong(0, min(baseDelay, 1000L))
                    val totalDelay = baseDelay + jitter
                    Log.w(TAG, "Device model busy. Retrying in ${totalDelay}ms (attempt ${attempt + 1})")
                    delay(totalDelay)
                    attempt++
                } else {
                    break
                }
            }
        }

        // FALLBACK 1: Cloud Gemini model (with primary & secondary fallback)
        try {
            val cloudModel = createQAModel(InferenceMode.ONLY_IN_CLOUD, config.cloudModelName)
            val cloudResponse = withTimeoutOrNull(4000L) {
                cloudModel.generateContent(prompt)
            }
            if (cloudResponse != null) {
                val rawText = cloudResponse.text ?: "{}"
                Log.i(TAG, "Cloud fallback completed successfully with ${config.cloudModelName}.")
                return ModelOutput(
                    rawText = rawText,
                    source = AskResult.Path.CLOUD,
                    modelName = "Cloud · ${config.cloudModelName}"
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Primary cloud fallback (${config.cloudModelName}) failed: ${e.message}. Trying ${config.fallbackCloudModelName}...")
            try {
                val fallbackModel = createQAModel(InferenceMode.ONLY_IN_CLOUD, config.fallbackCloudModelName)
                val fallbackResponse = withTimeoutOrNull(3000L) {
                    fallbackModel.generateContent(prompt)
                }
                if (fallbackResponse != null) {
                    val rawText = fallbackResponse.text ?: "{}"
                    Log.i(TAG, "Secondary cloud fallback completed with ${config.fallbackCloudModelName}.")
                    return ModelOutput(
                        rawText = rawText,
                        source = AskResult.Path.CLOUD,
                        modelName = "Cloud · ${config.fallbackCloudModelName}"
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (fallbackEx: Exception) {
                Log.w(TAG, "Secondary cloud model (${config.fallbackCloudModelName}) failed: ${fallbackEx.message}")
            }
        }

        // FALLBACK 2: Local trip data synthesis
        Log.i(TAG, "Using Local Trip Data synthesis fallback.")
        return synthesizeLocalTripAnswer(question, facts, tripContext)
    }

    /**
     * Synthesizes a direct, helpful answer from all saved trip facts/notes/stops
     * when offline or when models time out/are quota-limited.
     */
    fun synthesizeLocalTripAnswer(
        question: String,
        facts: List<Fact>,
        tripContext: TripContext? = null
    ): ModelOutput {
        val qLower = question.lowercase(java.util.Locale.ROOT)

        // 1. Fuel / petrol query
        val isFuelQuery = qLower.contains("fuel") || qLower.contains("petrol") || qLower.contains("diesel") ||
                qLower.contains("gas") || qLower.contains("pump") || qLower.contains("refuel")
        val fuelFacts = facts.filter {
            it.category == com.deadzone.core.domain.model.FactCategory.FUEL ||
                    it.text.contains("fuel", ignoreCase = true) ||
                    it.text.contains("petrol", ignoreCase = true)
        }
        if (isFuelQuery && fuelFacts.isNotEmpty()) {
            val listText = fuelFacts.take(3).joinToString("; ") { f ->
                val dist = if (f.distanceKm != null) " (km ${f.distanceKm})" else ""
                "${f.title}$dist: ${f.text.take(120)}"
            }
            val ans = "Saved fuel stops along your route: $listText."
            val best = fuelFacts.first()
            val quote = best.text.take(120).replace("\"", "'")
            val json = """{"verdict": "ANSWERED", "factId": "${best.id}", "quote": "$quote", "answer": "${ans.replace("\"", "'")}"}"""
            return ModelOutput(rawText = json, source = AskResult.Path.RETRIEVAL_ONLY, modelName = "Local Trip Data · Verified Offline Facts")
        }

        // 2. Route / destination / origin / stops / schedule query
        val isRouteQuery = qLower.contains("route") || qLower.contains("stop") || qLower.contains("stops") ||
                qLower.contains("destination") || qLower.contains("origin") || qLower.contains("waypoint") ||
                qLower.contains("schedule") || qLower.contains("date") || qLower.contains("mode") ||
                qLower.contains("vehicle") || qLower.contains("itinerary") || qLower.contains("plan") ||
                qLower.contains("far") || qLower.contains("distance") || qLower.contains("trip")
        if (isRouteQuery && tripContext != null && (tripContext.origin.isNotBlank() || tripContext.destination.isNotBlank() || tripContext.stops.isNotEmpty())) {
            val origin = tripContext.origin.ifBlank { "Origin" }
            val dest = tripContext.destination.ifBlank { "Destination" }
            val mode = tripContext.travelMode.ifBlank { "Vehicle" }
            val date = tripContext.travelDate.ifBlank { "Scheduled date" }
            val stopsList = if (tripContext.stops.isNotEmpty()) "Key planned stops: ${tripContext.stops.take(4).joinToString(" → ")}. " else ""
            val prefInfo = if (tripContext.preferences.isNotBlank()) "Preferences: ${tripContext.preferences}. " else ""
            val descInfo = if (tripContext.description.isNotBlank()) "Notes: ${tripContext.description}. " else ""

            val ans = "Your trip is planned from $origin to $dest via $mode on $date. $stopsList$prefInfo$descInfo".trim()
            val bestFact = facts.firstOrNull { it.category == com.deadzone.core.domain.model.FactCategory.ROUTE_WAYPOINT || it.id.contains("itinerary") }
                ?: facts.firstOrNull()
            val factId = bestFact?.id ?: "${tripContext.tripId}-route-context"
            val quote = (bestFact?.text ?: "$origin to $dest via $mode").take(120).replace("\"", "'")
            val json = """{"verdict": "ANSWERED", "factId": "$factId", "quote": "$quote", "answer": "${ans.replace("\"", "'")}"}"""
            return ModelOutput(rawText = json, source = AskResult.Path.RETRIEVAL_ONLY, modelName = "Local Trip Data · Route Context")
        }

        // 3. Accommodation / hotel query
        val isHotelQuery = qLower.contains("hotel") || qLower.contains("stay") || qLower.contains("camp") ||
                qLower.contains("lodge") || qLower.contains("accommodation") || qLower.contains("check-in") || qLower.contains("sleep")
        val hotelFacts = facts.filter {
            it.category == com.deadzone.core.domain.model.FactCategory.ACCOMMODATION ||
                    it.kind == Fact.Kind.HOTEL ||
                    it.text.contains("hotel", ignoreCase = true) ||
                    it.text.contains("camp", ignoreCase = true)
        }
        if (isHotelQuery && hotelFacts.isNotEmpty()) {
            val listText = hotelFacts.take(2).joinToString("; ") { "${it.title}: ${it.text.take(120)}" }
            val ans = "Saved accommodation: $listText."
            val best = hotelFacts.first()
            val quote = best.text.take(120).replace("\"", "'")
            val json = """{"verdict": "ANSWERED", "factId": "${best.id}", "quote": "$quote", "answer": "${ans.replace("\"", "'")}"}"""
            return ModelOutput(rawText = json, source = AskResult.Path.RETRIEVAL_ONLY, modelName = "Local Trip Data · Verified Offline Facts")
        }

        // 4. Medical / health query
        val isMedicalQuery = qLower.contains("medical") || qLower.contains("hospital") || qLower.contains("doctor") ||
                qLower.contains("oxygen") || qLower.contains("clinic") || qLower.contains("altitude") || qLower.contains("first aid")
        val medicalFacts = facts.filter {
            it.category == com.deadzone.core.domain.model.FactCategory.MEDICAL ||
                    it.text.contains("medical", ignoreCase = true) ||
                    it.text.contains("oxygen", ignoreCase = true)
        }
        if (isMedicalQuery && medicalFacts.isNotEmpty()) {
            val listText = medicalFacts.take(2).joinToString("; ") { "${it.title}: ${it.text.take(120)}" }
            val ans = "Saved medical resources: $listText."
            val best = medicalFacts.first()
            val quote = best.text.take(120).replace("\"", "'")
            val json = """{"verdict": "ANSWERED", "factId": "${best.id}", "quote": "$quote", "answer": "${ans.replace("\"", "'")}"}"""
            return ModelOutput(rawText = json, source = AskResult.Path.RETRIEVAL_ONLY, modelName = "Local Trip Data · Verified Offline Facts")
        }

        // 5. BM25 / token matching against facts
        val scoredFacts = BM25Retriever.retrieve(facts, question)
        if (scoredFacts.isNotEmpty()) {
            val best = scoredFacts.first().fact
            val sentences = best.text.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.isNotBlank() }
            val expandedTokens = BM25Retriever.expandTokens(BM25Retriever.tokenize(question))
            val bestSentence = sentences.maxByOrNull { s ->
                val sTokens = BM25Retriever.tokenize(s)
                var count = sTokens.count { it in expandedTokens }
                if (question.contains("time", ignoreCase = true) && Regex("\\d+:\\d+").containsMatchIn(s)) count += 4
                if (question.contains("petrol", ignoreCase = true) && s.contains("fuel", ignoreCase = true)) count += 4
                count
            } ?: sentences.firstOrNull() ?: best.text

            val ans = "${best.title}: $bestSentence"
            val quote = bestSentence.take(120).replace("\"", "'")
            val json = """{"verdict": "ANSWERED", "factId": "${best.id}", "quote": "$quote", "answer": "${ans.replace("\"", "'")}"}"""
            return ModelOutput(rawText = json, source = AskResult.Path.RETRIEVAL_ONLY, modelName = "Local Trip Data · Verified Offline Facts")
        }

        // 6. If facts exist and question asks generally about trip
        if (facts.isNotEmpty() && tripContext != null && tripContext.origin.isNotBlank()) {
            val best = facts.first()
            val ans = "For your journey from ${tripContext.origin} to ${tripContext.destination}: ${best.title} - ${best.text.take(120)}."
            val quote = best.text.take(120).replace("\"", "'")
            val json = """{"verdict": "ANSWERED", "factId": "${best.id}", "quote": "$quote", "answer": "${ans.replace("\"", "'")}"}"""
            return ModelOutput(rawText = json, source = AskResult.Path.RETRIEVAL_ONLY, modelName = "Local Trip Data · Route Context")
        }

        // 7. Deterministic fallback for backward compatibility
        return extractDeterministicAnswer(question, facts)
    }

    /**
     * Deterministic extraction fallback when offline or when models time out.
     * Extracts exact matching sentence from the top retrieved fact.
     */
    fun extractDeterministicAnswer(question: String, facts: List<Fact>): ModelOutput {
        if (facts.isEmpty()) {
            return ModelOutput(
                rawText = """{"verdict": "NOT_IN_DOCS"}""",
                source = AskResult.Path.RETRIEVAL_ONLY,
                modelName = "Local Trip Data · Verified Offline Facts"
            )
        }
        val bestFact = facts.first()
        val sentences = bestFact.text.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.isNotBlank() }
        val expandedTokens = BM25Retriever.expandTokens(BM25Retriever.tokenize(question))
        val bestSentence = sentences.maxByOrNull { s ->
            val sTokens = BM25Retriever.tokenize(s)
            var count = sTokens.count { it in expandedTokens }
            if (question.contains("time", ignoreCase = true) && Regex("\\d+:\\d+").containsMatchIn(s)) count += 4
            if (question.contains("petrol", ignoreCase = true) && s.contains("fuel", ignoreCase = true)) count += 4
            count
        } ?: sentences.firstOrNull() ?: bestFact.text

        val json = """{"verdict": "ANSWERED", "factId": "${bestFact.id}", "quote": "${bestSentence.replace("\"", "\\\"")}", "answer": "${bestSentence.replace("\"", "\\\"")}"}"""
        return ModelOutput(
            rawText = json,
            source = AskResult.Path.RETRIEVAL_ONLY,
            modelName = "Local Trip Data · Verified Offline Facts"
        )
    }
}
