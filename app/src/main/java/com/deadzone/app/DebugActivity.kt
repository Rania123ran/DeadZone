package com.deadzone.app

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.EmergencyContactEntry
import com.deadzone.core.domain.model.HotelEntry
import com.deadzone.core.domain.model.ItineraryEntry
import com.deadzone.core.domain.model.TransportEntry
import com.deadzone.core.domain.model.TripData
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(PublicPreviewAPI::class)
class DebugActivity : AppCompatActivity() {

    private lateinit var core: DeadZoneCore
    private lateinit var tvOutput: TextView

    private val sampleTripId = "manali-leh-2026"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_debug)

        // Fix Status Bar Overlap: dynamic window insets handling for Android 15/16/17
        val rootLayout = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val basePadding = (16 * resources.displayMetrics.density).toInt()
            view.setPadding(
                basePadding + insets.left,
                basePadding + insets.top,
                basePadding + insets.right,
                basePadding + insets.bottom
            )
            windowInsets
        }

        core = DeadZoneCore(this)
        tvOutput = findViewById(R.id.tvOutput)

        findViewById<Button>(R.id.btnCheckStatus).setOnClickListener {
            checkStatus()
        }

        findViewById<Button>(R.id.btnDownload).setOnClickListener {
            downloadModel()
        }

        findViewById<Button>(R.id.btnWarmUp).setOnClickListener {
            warmUpModel()
        }

        findViewById<Button>(R.id.btnOnDeviceCall).setOnClickListener {
            runOnDeviceCall()
        }

        findViewById<Button>(R.id.btnTestAsk).setOnClickListener {
            testFullAskPipeline()
        }

        log("Initialized DeadZoneCore harness on Android.")
        log("App Check debug token injected: ${BuildConfig.APP_CHECK_DEBUG_TOKEN.take(8)}...")
    }

    private fun log(message: String) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val current = tvOutput.text.toString()
            tvOutput.text = if (current.isBlank()) message else "$current\n$message"
        } else {
            runOnUiThread {
                val current = tvOutput.text.toString()
                tvOutput.text = if (current.isBlank()) message else "$current\n$message"
            }
        }
    }

    private fun clearAndLog(message: String) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            tvOutput.text = message
        } else {
            runOnUiThread {
                tvOutput.text = message
            }
        }
    }

    private fun getAICoreStatus(): String {
        return try {
            val pm = packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo("com.google.android.aicore", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo("com.google.android.aicore", 0)
            }
            val appInfo = info.applicationInfo
            val enabled = appInfo?.enabled == true
            val vName = info.versionName ?: "unknown"
            val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            if (enabled) {
                "Installed & Enabled (v$vName, build $vCode)"
            } else {
                "Installed but DISABLED (v$vName, build $vCode)"
            }
        } catch (_: PackageManager.NameNotFoundException) {
            "NOT INSTALLED (com.google.android.aicore package not found)"
        } catch (t: Throwable) {
            "Error querying AICore: ${t.javaClass.simpleName}: ${t.message}"
        }
    }

    private fun checkStatus() {
        lifecycleScope.launch {
            clearAndLog("--> [1. CHECK STATUS] Inspecting Gemini Nano & AICore status...")
            try {
                withContext(Dispatchers.IO) {
                    // 1. Google AICore Package on Device
                    val aiCoreInfo = getAICoreStatus()
                    log("• Google AICore: $aiCoreInfo")

                    // 2. Query Firebase AI on-device model status
                    val model = core.aiManager.createQAModel(InferenceMode.ONLY_ON_DEVICE)
                    val status = core.aiManager.checkOnDeviceStatus(model)

                    val statusLabel = when (status) {
                        OnDeviceModelStatus.AVAILABLE -> "AVAILABLE (Model ready for immediate on-device inference!)"
                        OnDeviceModelStatus.DOWNLOADABLE -> "DOWNLOADABLE (Model not downloaded yet. Tap '2. Download')"
                        OnDeviceModelStatus.DOWNLOADING -> "DOWNLOADING (Model is currently downloading in background)"
                        OnDeviceModelStatus.UNAVAILABLE -> "UNAVAILABLE (AICore or Gemini Nano is not ready on this hardware)"
                        null -> "UNKNOWN / NULL (Status query returned null)"
                        else -> status.toString()
                    }
                    log("• On-Device Status Enum: $statusLabel")

                    // 3. Safe model name query
                    val modelName = core.aiManager.getOnDeviceModelName(model)
                    log("• Nano Model Name: ${modelName ?: "Unavailable until downloaded"}")
                    log("• Cloud Fallback Target: ${core.config.cloudModelName}")

                    // 4. Actionable next-step guidance
                    when (status) {
                        OnDeviceModelStatus.DOWNLOADABLE -> {
                            log("\n👉 ACTION REQUIRED: Model is DOWNLOADABLE. Tap '2. Download' to start streaming the Gemini Nano weights.")
                        }
                        OnDeviceModelStatus.AVAILABLE -> {
                            log("\n👉 READY: Gemini Nano is AVAILABLE. Tap '3. Warm Up' or '4. Nano Call' to test inference!")
                        }
                        OnDeviceModelStatus.DOWNLOADING -> {
                            log("\n👉 IN PROGRESS: Tap '2. Download' to observe active download progress stream.")
                        }
                        OnDeviceModelStatus.UNAVAILABLE -> {
                            log("\n⚠️ NOTE: Gemini Nano reported UNAVAILABLE. Make sure AICore is updated from Google Play and 'Galaxy AI' / AICore features are active in Device Settings.")
                        }
                        else -> {}
                    }
                }
            } catch (t: Throwable) {
                log("\n❌ [EXCEPTION in checkStatus] ${t.javaClass.name}: ${t.message}")
                t.cause?.let { log("  Caused by: ${it.javaClass.name}: ${it.message}") }
            }
        }
    }

    private fun downloadModel() {
        lifecycleScope.launch {
            log("\n--> [2. DOWNLOAD] Requesting Gemini Nano download stream...")
            try {
                withContext(Dispatchers.IO) {
                    val model = core.aiManager.createQAModel(InferenceMode.ONLY_ON_DEVICE)
                    val currentStatus = core.aiManager.checkOnDeviceStatus(model)
                    log("• Initial Status: $currentStatus")

                    if (currentStatus == OnDeviceModelStatus.AVAILABLE) {
                        log("✅ Model is ALREADY AVAILABLE on this device. No download needed! Tap '4. Nano Call'.")
                        return@withContext
                    }

                    val flow = core.aiManager.downloadOnDeviceModel(model)
                    if (flow == null) {
                        log("⚠️ Download flow returned null. AICore may not support downloading in current state.")
                        return@withContext
                    }

                    log("📡 Collecting download progress stream from FirebaseAIOnDevice...")
                    var lastLoggedMb = -1L

                    flow.collect { status ->
                        when (status) {
                            is DownloadStatus.DownloadStarted -> {
                                val mb = status.bytesToDownload / (1024 * 1024)
                                log("⬇️ Download STARTED: ~${mb} MB expected (${status.bytesToDownload} bytes)")
                            }
                            is DownloadStatus.DownloadInProgress -> {
                                val currentMb = status.totalBytesDownloaded / (1024 * 1024)
                                if (currentMb != lastLoggedMb && (currentMb % 10 == 0L || lastLoggedMb == -1L)) {
                                    lastLoggedMb = currentMb
                                    log("⏳ Downloading: ${currentMb} MB (${status.totalBytesDownloaded} bytes) received...")
                                }
                            }
                            is DownloadStatus.DownloadCompleted -> {
                                log("✅ Download COMPLETED! Gemini Nano weights are now verified on device.")
                                log("👉 Next step: Tap '3. Warm Up' or '4. Nano Call'.")
                            }
                            is DownloadStatus.DownloadFailed -> {
                                val ex = status.exception
                                log("❌ Download FAILED: ${ex.javaClass.name}: ${ex.message}")
                                ex.cause?.let { log("  Caused by: ${it.javaClass.name}: ${it.message}") }
                            }
                            else -> {
                                log("• Download event: $status")
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                log("\n❌ [EXCEPTION in downloadModel] ${t.javaClass.name}: ${t.message}")
                t.cause?.let { log("  Caused by: ${it.javaClass.name}: ${it.message}") }
            }
        }
    }

    private fun warmUpModel() {
        lifecycleScope.launch {
            log("\n--> [3. WARM UP] Pre-loading on-device model into memory...")
            try {
                withContext(Dispatchers.IO) {
                    val success = core.aiManager.warmUpOnDeviceModel()
                    if (success) {
                        log("✅ Warm-up complete! On-device Gemini Nano is primed in memory.")
                    } else {
                        log("⚠️ Warm-up returned false or skipped (model might not be downloaded or available yet).")
                    }
                }
            } catch (t: Throwable) {
                log("\n❌ [EXCEPTION in warmUpModel] ${t.javaClass.name}: ${t.message}")
                t.cause?.let { log("  Caused by: ${it.javaClass.name}: ${it.message}") }
            }
        }
    }

    private fun runOnDeviceCall() {
        lifecycleScope.launch {
            clearAndLog("--> [4. NANO CALL] Executing ONE Real On-Device Call (ONLY_ON_DEVICE)...")
            val prompt = "State in 10 words or fewer: What is the altitude of Rohtang Pass?"
            log("Prompt: \"$prompt\"")

            val start = System.currentTimeMillis()
            try {
                withContext(Dispatchers.IO) {
                    val model = core.aiManager.createQAModel(InferenceMode.ONLY_ON_DEVICE)
                    val status = core.aiManager.checkOnDeviceStatus(model)
                    log("• Pre-flight On-Device Status: $status")

                    val response = model.generateContent(prompt)
                    val latency = System.currentTimeMillis() - start

                    log("\n✅ SUCCESS: Real on-device call completed!")
                    log("• Inference Source (Firebase AI SDK): ${response.inferenceSource}")
                    log("• Nano Model Version: ${core.aiManager.getOnDeviceModelName(model) ?: "Gemini Nano"}")
                    log("• Latency: $latency ms")
                    log("• Response: ${response.text?.trim()}")
                }
            } catch (t: Throwable) {
                val latency = System.currentTimeMillis() - start
                log("\n❌ On-Device Call failed (${latency} ms):")
                log("  Exception: ${t.javaClass.name}")
                log("  Message: ${t.message}")
                t.cause?.let { log("  Caused by: ${it.javaClass.name}: ${it.message}") }

                if (t.message?.contains("not available", ignoreCase = true) == true) {
                    log("\n💡 Diagnostic Resolution for Galaxy S24 FE:")
                    log("   1. Tap '1. Check Status' to inspect AICore availability.")
                    log("   2. If status is DOWNLOADABLE, tap '2. Download' to download the model.")
                    log("   3. Once download finishes, tap '4. Nano Call' again.")
                }
            }
        }
    }

    private fun testFullAskPipeline() {
        lifecycleScope.launch {
            clearAndLog("--> [5. FULL ASK VERIFICATION] Setting up Sample Manali->Leh trip facts...")
            try {
                withContext(Dispatchers.IO) {
                    val sampleTrip = TripData(
                        tripId = sampleTripId,
                        title = "Manali to Leh Himalayan Traverse",
                        transports = listOf(
                            TransportEntry(
                                carrier = "HRTC",
                                type = "Morning Express Bus",
                                fromLocation = "Manali ISBT",
                                toLocation = "Keylong",
                                departureTime = "06:00 AM",
                                arrivalTime = "11:30 AM",
                                seatNumber = "14B",
                                bookingReference = "HRTC-88392",
                                notes = "Travels via Atal Tunnel."
                            )
                        ),
                        hotels = listOf(
                            HotelEntry(
                                hotelName = "Hotel Dekyid",
                                location = "Keylong",
                                checkInDate = "June 12, 2026",
                                checkInTime = "14:00",
                                checkOutTime = "10:00",
                                bookingReference = "DK-9021",
                                mealPlan = "Breakfast included from 07:00 AM",
                                notes = "Luggage drop permitted from 10:00 AM."
                            )
                        ),
                        itineraryItems = listOf(
                            ItineraryEntry(
                                dayNumber = 1,
                                date = "June 12, 2026",
                                activity = "Manali to Keylong bus journey and acclimatization",
                                checkpoint = "Koksar Police Checkpost"
                            )
                        ),
                        emergencyContacts = listOf(
                            EmergencyContactEntry(
                                name = "Himachal Disaster Management Authority",
                                roleOrPost = "State Emergency Operations Centre",
                                phoneNumber = "1077",
                                locationHint = "Himachal Pradesh (Toll Free)"
                            ),
                            EmergencyContactEntry(
                                name = "National Emergency Helpline",
                                roleOrPost = "Police & Ambulance Central",
                                phoneNumber = "112",
                                locationHint = "All India"
                            )
                        )
                    )

                    core.buildFactsFromTrip(sampleTrip)
                    log("Loaded ${sampleTrip.transports.size + sampleTrip.hotels.size + sampleTrip.emergencyContacts.size} facts.")

                    log("\nAsking: \"What time does the bus leave?\"...")
                    val res1 = core.ask("What time does the bus leave?", sampleTripId)
                    log("• Status: ${res1.status}")
                    log("• Path: ${res1.path} (${res1.latencyMs} ms)")
                    log("• Answer: ${res1.answer}")
                    res1.citation?.let {
                        log("• Verbatim Citation: \"${it.quote}\" (Fact #${it.factId})")
                    }

                    log("\nAsking: \"Is Rohtang Pass open right now?\" (Testing Live Intent Router)...")
                    val res2 = core.ask("Is Rohtang Pass open right now?", sampleTripId)
                    log("• Status: ${res2.status} (QueuedId: ${res2.queuedId})")
                    log("• Path: ${res2.path} (${res2.latencyMs} ms)")
                    log("• Answer: ${res2.answer}")
                }
            } catch (t: Throwable) {
                log("\n❌ [EXCEPTION in testFullAskPipeline] ${t.javaClass.name}: ${t.message}")
                t.cause?.let { log("  Caused by: ${it.javaClass.name}: ${it.message}") }
            }
        }
    }
}
