# 🏔️ DeadZone Co-Pilot

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android_Native-green.svg)]()
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose_Material_3-blue.svg)]()
[![Gemini Nano](https://img.shields.io/badge/On--Device_AI-Gemini_Nano_4-purple.svg)]()
[![Hackathon](https://img.shields.io/badge/Hackathon-%23BuildHybridAI_2026-orange.svg)]()

> **Offline-First Hybrid Travel Assistant for Android** built with **Firebase AI Logic** (`firebase-ai-ondevice` Gemini Nano 4 via Google AICore + Cloud Gemini `gemini-3.8-flash` fallback).

Designed for high-altitude Himalayan mountain dead zones (such as the 474 km **Manali → Leh Highway** crossing Atal Tunnel, Baralacha La, and Tanglang La), DeadZone Co-Pilot allows travelers to prepare pre-flight packs online, travel completely offline with strict verbatim hallucination guards, and automatically batch-sync pending questions via WorkManager upon signal restoration.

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

## 📱 Hardware & On-Device AI Configuration

- **Target Device**: Samsung Galaxy S24 FE / Pixel 8+ running Android 14+ (API 34+ / API 37 supported).
- **On-Device Engine**: Google AICore (`com.google.android.aicore`) powering **Gemini Nano 4** via `FirebaseAIOnDevice` (`PREVIEW_FAST`).
- **Cloud Fallback**: Supported current models (`gemini-3.8-flash`, `gemini-3.5-flash-lite`) configured with Google Search and Google Maps grounding tools.
- **Replay Protection**: Firebase App Check enforced with `DebugAppCheckProviderFactory` for judging and development.
- **Interactive Hardware Test Harness**: An interactive 5-step test suite (`DebugActivity`) is integrated directly into the app (Settings &rarr; Launch Hardware Diagnostics) to test AICore status, stream model download progress, warm up inference, and verify raw pipeline outputs.

---

## 📁 Repository Structure

```
.
├── app/                                # ANDROID APPLICATION MODULE
│   ├── src/main/java/com/deadzone/app/
│   │   ├── DeadZoneApp.kt              # Application class (App Check & Core singleton)
│   │   ├── MainActivity.kt             # Jetpack Compose Edge-to-Edge entry point
│   │   ├── DebugActivity.kt            # 5-step AICore / Gemini Nano hardware harness
│   │   └── ui/
│   │       ├── screens/
│   │       │   ├── HomeScreen.kt       # Live connectivity state & readiness snapshot
│   │       │   ├── AssistantScreen.kt  # Co-Pilot chat with verbatim citation badges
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
│   │   │   ├── VerbatimGuard.kt        # Strict quote & hallucination guard
│   │   │   ├── QAPromptBuilder.kt      # Schema-constrained prompt templates
│   │   │   └── FakeEngine.kt           # Deterministic engine for offline unit tests
│   │   ├── data/
│   │   │   ├── db/                     # Room AppDatabase, DAOs, and Entities
│   │   │   └── config/                 # AppConfig (cloud models, timeouts, ping URLs)
│   │   ├── connectivity/               # Active RTT signal monitor
│   │   ├── router/                     # Deterministic pre-LLM question router
│   │   ├── retrieval/                  # BM25 scoring with Himalayan travel synonyms
│   │   └── sync/                       # WorkManager BatchFlushWorker & SyncManager
│   └── src/test/java/com/deadzone/core/
│       └── CoreLogicTest.kt            # Unit tests for router, guard, retrieval & queue
├── mobile/                             # ARCHIVED PRELIMINARY PROTOTYPE
│   └── README.md                       # Documentation on initial React Native exploration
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
Verify core retrieval, hallucination guards, question router, and queued status reporting:
```bash
./gradlew :core:testDebugUnitTest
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
| **Supported Cloud Fallback** | `gemini-3.8-flash` with Search & Maps grounding | ✅ Verified |
| **Hallucination Prevention** | Strict `VerbatimGuard` requires verbatim quote matching source fact | ✅ Verified |
| **Offline Question Queue** | Room SQLite persistent queue with auto WorkManager flush on reconnect | ✅ Verified |
| **Custom Trip Notes** | User-added pre-flight facts indexed dynamically by BM25 | ✅ Verified |
| **Security & Anti-Abuse** | Firebase App Check with `DebugAppCheckProviderFactory` | ✅ Verified |
| **Emergency Helplines** | Static official cards (`112`, `1077`) with local verification disclaimers | ✅ Verified |

---

## 📜 License

Distributed under the [Apache License 2.0](LICENSE).
