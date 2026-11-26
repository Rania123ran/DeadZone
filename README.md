# 🏔️ DeadZone Co-Pilot

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android_Native-green.svg)]()
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose_Material_3-blue.svg)]()
[![Gemini Nano](https://img.shields.io/badge/On--Device_AI-Gemini_Nano_4-purple.svg)]()
[![Hackathon](https://img.shields.io/badge/Hackathon-%23BuildHybridAI_2026-orange.svg)]()

> **Offline-First Hybrid Travel Companion for Android** built with **Firebase AI Logic** (`firebase-ai-ondevice` Gemini Nano 4 via Google AICore + Cloud Gemini `gemini-3.8-flash` with `gemini-3.8-flash-lite` fallback).

Designed for remote mountain dead zones, national parks, and highway journeys (such as the 474 km **Manali → Leh Highway** crossing Atal Tunnel, Baralacha La, and Tanglang La), DeadZone Co-Pilot allows travelers to prepare pre-flight packs online, travel completely offline with strict verbatim hallucination guards, query via speech or text, and automatically batch-sync pending questions via WorkManager upon signal restoration.

---

## ⚡ Architecture: The Hybrid Lifecycle

```mermaid
flowchart TD
    subgraph PreFlight ["1. Online Pre-Flight (Before Departure)"]
        A["Travel Bookings & Tickets"] --> B["DeadZoneCore Fact Ingestion"]
        C["Route Dead-Zone Pack Builder"] --> D[("Local Room Database (deadzone_copilot.db)")]
        B --> D
    end

    subgraph OfflineTravel ["2. Offline Travel (Mountain Dead Zone)"]
        E["Traveler Question in Co-Pilot"] --> F{"Deterministic QuestionRouter"}
        F -->|Emergency SOS: 112 / 1077| G["Instant Static Emergency Card + Regional Disclaimer"]
        F -->|Live Intent: open now / road status / petrol price| H["Offline Room Queue (QUEUED Status)"]
        F -->|Travel Itinerary / Booking Query| I["BM25 Keyword & Synonym Retrieval"]
        I -->|No Local Match| J["Safe Refusal: NOT_IN_DOCS (Zero Hallucination)"]
        I -->|Top Scored Facts| K["On-Device Gemini Nano 4 (PREVIEW_FAST via AICore)"]
        K --> L{"VerbatimGuard Validation"}
        L -->|Pass: Exact Fact Quote & Verified Numbers| M["ANSWERED + Verbatim Citation Badge"]
        L -->|Fail / Invented Quote| N["Downgrade to NOT_IN_DOCS (Prevents Misinformation)"]
    end

    subgraph ReconnectAutoSync ["3. Reconnect & Auto-Sync (Signal Restored)"]
        O["ConnectivityMonitor (Active 2x RTT Probe)"] -->|Transition to ONLINE| P["WorkManager Auto-Trigger (NetworkType.CONNECTED)"]
        P --> Q["BatchFlushWorker: ONE Batched Cloud Request (gemini-3.8-flash + Maps Grounding)"]
        Q --> R["Room Queue Updated from QUEUED to ANSWERED with Verbatim Quotes"]
        R --> S["Live UI Flow Update in Offline Center & Home Dashboard"]
    end
```

---

## 🔥 Firebase AI Logic Integration

DeadZone Co-Pilot deeply integrates the official **Firebase AI Logic** SDK across client and core modules:

1. **SDK Initialization & App Check (`DeadZoneApp.kt`)**:
   - `FirebaseApp.initializeApp(context)` sets up the Firebase environment.
   - `FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())` protects AI backend endpoints with debug tokens for judging and development.
2. **Hybrid & On-Device Model Factory (`FirebaseAIManager.kt`)**:
   - `Firebase.ai(backend = GenerativeBackend.googleAI(), useLimitedUseAppCheckTokens = true)` initializes the AI Logic client.
   - `createQAModel(forcedMode = InferenceMode.PREFER_ON_DEVICE)` requests on-device **Gemini Nano** (`PREVIEW_FAST`) when running on supported devices (Samsung Galaxy S24 / Pixel 8+ with Google AICore).
   - Falls back gracefully to **Cloud Gemini** (`gemini-3.8-flash` primary, `gemini-3.8-flash-lite` secondary) or deterministic local BM25 extraction without hanging.
3. **Grounded Cloud Research (`PackBuilder.kt`)**:
   - `createGroundedCloudModel(useMaps = true, modelName = "gemini-3.8-flash")` equips Cloud Gemini with Google Maps and Google Search grounding tools to discover verified emergency clinics, permits, and fuel stations along any custom route corridor.
4. **Offline Reconnect Batch Processing (`BatchFlushWorker.kt`)**:
   - Background WorkManager job automatically flushes queued questions using a single structured Gemini call when connectivity returns.

---

## 📱 Hardware & On-Device AI Configuration

- **Target Device**: Samsung Galaxy S24 FE / Pixel 8+ running Android 14+ (API 34+ / API 37 supported).
- **On-Device Engine**: Google AICore (`com.google.android.aicore`) powering **Gemini Nano 4** via `FirebaseAIOnDevice` (`PREVIEW_FAST`).
- **Cloud Models**: Supported production models (`gemini-3.8-flash`, `gemini-3.8-flash-lite`) configured with Google Search and Google Maps grounding tools.
- **Replay Protection**: Firebase App Check enforced with `DebugAppCheckProviderFactory`.
- **Interactive Hardware Test Harness**: An interactive 5-step test suite (`DebugActivity`) is integrated directly into the app (Settings &rarr; Launch Hardware Diagnostics) to test AICore status, stream model download progress, warm up inference, and verify raw pipeline outputs.

---

## 🚀 Repository Structure & Quick Start

DeadZone Co-Pilot is built with a dual-architecture strategy for the hackathon, offering both a cross-platform React Native hybrid app and a native Kotlin implementation.

- **`react-native-app/` (Active Branch)** — Primary Cross-Platform Hybrid AI Co-Pilot App (React Native + Offline Topo Map + Firebase AI Logic / On-Device Vault).
- **`kotlin-android-final` branch** — Native Android Jetpack Compose implementation.

### ▶️ Running the React Native App
Ensure you have Node.js and the React Native CLI environment set up for Android development.

1. **Install dependencies**:
   ```bash
   cd react-native-app
   npm install
   ```
2. **Start the Metro Bundler**:
   ```bash
   npm start
   ```
3. **Run on Android Emulator or Wireless ADB**:
   *(In a new terminal window)*
   ```bash
   cd react-native-app
   adb reverse tcp:8081 tcp:8081
   npx react-native run-android
   ```

### 📁 Directory Tree

```
.
├── react-native-app/                   # REACT NATIVE HYBRID APPLICATION
│   ├── src/                            # TypeScript source (Screens, Components, Services)
│   ├── App.tsx                         # Entry point
│   ├── android/                        # Android build artifacts
│   └── package.json                    # NPM dependencies
├── app/                                # ANDROID APPLICATION MODULE

│   ├── src/main/java/com/deadzone/app/
│   │   ├── DeadZoneApp.kt              # Application class (App Check & Core singleton)
│   │   ├── MainActivity.kt             # Jetpack Compose Edge-to-Edge entry point
│   │   ├── DebugActivity.kt            # 5-step AICore / Gemini Nano hardware harness
│   │   └── ui/
│   │       ├── screens/
│   │       │   ├── HomeScreen.kt       # Live connectivity state & readiness snapshot
│   │       │   ├── AssistantScreen.kt  # Co-Pilot chat with verbatim citation badges
│   │       │   ├── RouteScreen.kt      # osmdroid OpenTopoMap, road routing & stage highlights
│   │       │   ├── TripsScreen.kt      # Pre-flight pack builder & custom fact ingestion
│   │       │   ├── OfflineScreen.kt    # Live Room queue observer & emergency cards
│   │       │   └── SettingsScreen.kt   # Hardware diagnostics & engine telemetry
│   │       ├── components/             # Reusable Material 3 cards, badges, chips
│   │       └── theme/                  # High-contrast expedition navy theme
│   ├── src/main/res/                   # Layouts, icons, and XML manifests
│   └── build.gradle.kts                # Application build config with Compose BoM
├── core/                               # ANDROID LIBRARY MODULE (ENGINE & AI LOGIC)
│   ├── src/main/java/com/deadzone/core/
│   │   ├── DeadZoneCore.kt             # Public facade coordinating AI, Room, and Sync
│   │   ├── ai/
│   │   │   ├── FirebaseAIManager.kt    # Firebase AI Logic & AICore on-device bindings
│   │   │   ├── PackBuilder.kt          # Pre-flight pack generator with cloud Gemini
│   │   │   ├── VerbatimGuard.kt        # Strict quote & hallucination guard
│   │   │   ├── QAPromptBuilder.kt      # Schema-constrained prompt templates
│   │   │   └── FakeEngine.kt           # Deterministic engine for offline unit tests
│   │   ├── data/
│   │   │   ├── db/                     # Room AppDatabase, DAOs, and Entities
│   │   │   └── config/                 # AppConfig (cloud models, timeouts, ping URLs)
│   │   ├── connectivity/               # Active RTT signal monitor
│   │   ├── router/                     # Deterministic pre-LLM question router
│   │   ├── retrieval/                  # BM25 scoring with Himalayan travel synonyms
│   │   ├── service/                    # RoadRoutingService, RouteCorridorPoiService
│   │   └── sync/                       # WorkManager BatchFlushWorker & SyncManager
│   └── src/test/java/com/deadzone/core/
│       ├── CoreLogicTest.kt            # Unit tests for router, guard, retrieval & queue
│       ├── service/RoadRoutingTest.kt  # Unit tests for road routing
│       └── service/RouteCalculationTest.kt # Unit tests for route state & ordering
├── gradle/                             # Gradle wrapper & libs.versions.toml
├── build.gradle.kts                    # Root build configuration
├── settings.gradle.kts                 # Subproject declarations (:app, :core)
└── LICENSE                             # Apache License 2.0
```

---

## 🛠️ Build & Installation Instructions

### 1. Prerequisites
- Android Studio Ladybug / Meerkat or later
- JDK 17 or JDK 21
- Android SDK 35 (Android 15) or 37 (Android 17)

### 2. Configure Firebase
1. Create a Firebase project in the [Firebase Console](https://console.firebase.google.com/).
2. Add an Android app with package name `com.deadzone.app`.
3. Download `google-services.json` and place it in the `app/` directory:
   ```bash
   cp /path/to/downloaded/google-services.json app/google-services.json
   ```
   *(Note: `app/google-services.json` and `local.properties` are strictly gitignored to protect secrets).*

### 3. Run Unit Tests
Verify core retrieval, hallucination guards, question router, routing calculations, and queued status reporting:
```bash
./gradlew testDebugUnitTest
```

### 4. Build and Install Debug APK
Build the debug APK:
```bash
./gradlew :app:assembleDebug
```
Install directly onto your connected Android device (e.g. Samsung Galaxy S24 FE):
```bash
./gradlew :app:installDebug
```

---

## 🛡️ Hackathon Evaluation Checklist

| Evaluation Criterion | Implementation | Status |
| :--- | :--- | :--- |
| **On-Device Gemini Nano** | `firebase-ai-ondevice:16.0.0-beta08` via Google AICore (`PREVIEW_FAST`) | ✅ Verified |
| **Supported Cloud Fallback** | `gemini-2.5-flash` (primary) & `gemini-2.5-flash-lite` (secondary) with Search & Maps grounding | ✅ Verified |
| **Hallucination Prevention** | Strict `VerbatimGuard` requires verbatim quote matching source fact | ✅ Verified |
| **Offline Question Queue** | Room SQLite persistent queue with auto WorkManager flush on reconnect | ✅ Verified |
| **Custom Trip Notes & POIs** | User-added pre-flight facts & Overpass fuel stations indexed dynamically by BM25 | ✅ Verified |
| **Security & Anti-Abuse** | Firebase App Check with `DebugAppCheckProviderFactory` | ✅ Verified |
| **Emergency Helplines** | Static official cards (`112`, `1077`) with local verification disclaimers | ✅ Verified |

---

## 📜 License

Distributed under the [Apache License 2.0](LICENSE).
