package com.deadzone.core.ai

import android.content.Context
import android.os.Build
import android.util.Log
import com.deadzone.core.data.config.AppConfig
import com.deadzone.core.domain.engine.InferenceEngine
import com.deadzone.core.domain.engine.ModelOutput
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.Fact
import com.deadzone.core.retrieval.BM25Retriever
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CancellationException
import com.google.firebase.ai.*
import com.google.firebase.ai.type.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min
import kotlin.random.Random

private const val TAG = "FirebaseAIManager"

@OptIn(PublicPreviewAPI::class)
class FirebaseAIManager(
    private val context: Context,
    private val config: AppConfig = AppConfig()
) : InferenceEngine {

    fun isConfigured(): Boolean = FirebaseApp.getApps(context).any { it.name == FirebaseApp.DEFAULT_APP_NAME }

    /**
     * Initializes the QA Model:
     * - Backend: GoogleAI
     * - Replay protection: useLimitedUseAppCheckTokens = true
     * - OnDeviceConfig: PREFER_ON_DEVICE requesting Gemini Nano 4 (PREVIEW_FAST)
     * - GenerationConfig: application/json output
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
    override suspend fun generateQA(
        question: String,
        facts: List<Fact>,
        isRetry: Boolean
    ): ModelOutput {
        val prompt = QAPromptBuilder.buildPrompt(question, facts, isRetry)
        if (!isConfigured()) {
            return extractDeterministicAnswer(question, facts)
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
                        else -> return extractDeterministicAnswer(question, facts)
                    }
                    val modelName = when (source) {
                        AskResult.Path.ON_DEVICE -> "Nano · On device"
                        AskResult.Path.CLOUD -> "Cloud · ${config.cloudModelName}"
                        AskResult.Path.RETRIEVAL_ONLY -> "Retrieval only · Local facts"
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

        // FALLBACK 2: Deterministic BM25 grounded extraction (Zero hang guarantee)
        Log.i(TAG, "Using deterministic BM25 grounded extraction fallback.")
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
                modelName = "Retrieval only · Local facts"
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
            modelName = "Retrieval only · Local facts"
        )
    }
}
