package com.deadzone.core.ai

import android.content.Context
import android.util.Log
import com.deadzone.core.data.config.AppConfig
import com.deadzone.core.domain.engine.InferenceEngine
import com.deadzone.core.domain.engine.ModelOutput
import com.deadzone.core.domain.model.AskResult
import com.deadzone.core.domain.model.PackItem
import com.deadzone.core.domain.model.Fact
import com.google.firebase.Firebase
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlin.math.min
import kotlin.random.Random

private const val TAG = "FirebaseAIManager"

@OptIn(PublicPreviewAPI::class)
class FirebaseAIManager(
    private val context: Context,
    private val config: AppConfig = AppConfig()
) : InferenceEngine {

    /**
     * Initializes the QA Model:
     * - Backend: GoogleAI
     * - Replay protection: useLimitedUseAppCheckTokens = true
     * - OnDeviceConfig: PREFER_ON_DEVICE requesting Gemini Nano 4 (PREVIEW_FAST)
     * - GenerationConfig: application/json output
     */
    fun createQAModel(forcedMode: InferenceMode = InferenceMode.PREFER_ON_DEVICE): GenerativeModel {
        val ai = Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        )

        return ai.generativeModel(
            modelName = config.cloudModelName,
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
    fun createGroundedCloudModel(useMaps: Boolean = true): GenerativeModel {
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
            modelName = config.cloudGroundingModelName,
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
            Log.w(TAG, "Failed retrieving on-device model name: ${t.message}")
            null
        }
    }

    /**
     * Initiates on-device model download if downloadable
     */
    fun downloadOnDeviceModel(model: GenerativeModel = createQAModel()): Flow<DownloadStatus>? {
        return try {
            model.onDeviceExtension?.download()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed initiating on-device model download: ${t.message}")
            null
        }
    }

    /**
     * Pre-loads the model into memory to minimize initial latency (Hard Rule 5)
     */
    suspend fun warmUpOnDeviceModel(model: GenerativeModel = createQAModel()): Boolean {
        return try {
            model.onDeviceExtension?.warmUp()
            Log.d(TAG, "On-device model warmed up successfully.")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "On-device model warm-up skipped/failed: ${t.message}")
            false
        }
    }

    /**
     * Checks if Google AICore package is present on the device
     */
    fun checkAICorePackage(): String {
        return try {
            val pm = context.packageManager
            val info = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo("com.google.android.aicore", android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo("com.google.android.aicore", 0)
            }
            val enabled = info.applicationInfo?.enabled == true
            val vName = info.versionName ?: "unknown"
            if (enabled) "Installed & Enabled (v$vName)" else "Installed but DISABLED (v$vName)"
        } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
            "NOT INSTALLED (com.google.android.aicore not found on device)"
        } catch (t: Throwable) {
            "Error: ${t.message}"
        }
    }

    /**
     * Executes QA inference with exponential backoff for BUSY errors (Hard Rule 5)
     * and strictly records inferenceSource (Hard Rule 7).
     */
    override suspend fun generateQA(
        question: String,
        facts: List<Fact>,
        isRetry: Boolean
    ): ModelOutput {
        val prompt = QAPromptBuilder.buildPrompt(question, facts, isRetry)
        val model = createQAModel(InferenceMode.PREFER_ON_DEVICE)

        var attempt = 0
        var lastException: Exception? = null

        while (attempt <= config.maxBusyRetries) {
            try {
                val response = model.generateContent(prompt)
                val rawText = response.text ?: "{}"

                // Strict resolution of inferenceSource (Hard Rule 7)
                val source = when (response.inferenceSource) {
                    InferenceSource.ON_DEVICE -> AskResult.Path.ON_DEVICE
                    InferenceSource.IN_CLOUD -> AskResult.Path.CLOUD
                    else -> AskResult.Path.CLOUD
                }

                Log.i(TAG, "Inference completed. Source: ${response.inferenceSource} (mapped to $source)")
                val modelName = when (source) {
                    AskResult.Path.ON_DEVICE -> "On-Device: Gemini Nano (PREVIEW_FAST)"
                    AskResult.Path.CLOUD -> "Cloud: ${config.cloudModelName}"
                    else -> "Cloud: ${config.cloudModelName}"
                }
                return ModelOutput(rawText = rawText, source = source, modelName = modelName)
            } catch (e: Exception) {
                lastException = e
                val errorMsg = e.message.orEmpty()
                val isBusy = errorMsg.contains("BUSY", ignoreCase = true) || errorMsg.contains("busy", ignoreCase = true)
                val isBackgroundBlocked = errorMsg.contains("BACKGROUND_USE_BLOCKED", ignoreCase = true) ||
                    errorMsg.contains("background", ignoreCase = true)

                if (isBackgroundBlocked) {
                    Log.e(TAG, "BACKGROUND_USE_BLOCKED: On-device Gemini Nano requires foreground execution.")
                    throw e
                }

                if (isBusy && attempt < config.maxBusyRetries) {
                    // Exponential backoff with full jitter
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

        throw lastException ?: RuntimeException("Inference failed without specific exception.")
    }
}
