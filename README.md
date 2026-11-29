# 🏔️ DeadZone Co-Pilot

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android_Native_RN-green.svg)]()
[![Hackathon](https://img.shields.io/badge/Hackathon-%23BuildHybridAI_2026-orange.svg)]()

**DeadZone Co-Pilot** is an offline-first hybrid travel companion built with **React Native (API 24–35+, New Architecture Enabled)** and **Firebase AI Logic (`@react-native-firebase/ai`)**. 

Designed for remote mountain passes, national parks, and dead-zone highway corridors (e.g. **Manali → Leh Highway**, **Swiss Alpine Passes**, **Yosemite Backcountry**), DeadZone Co-Pilot allows travelers to prepare trip packs online, travel offline with persistent topomap tile caching, query travel guidance via hybrid AI, and access local emergency protocols.

---

## ⚡ Hybrid AI Architecture & Routing

DeadZone Co-Pilot implements a dual-path hybrid architecture:

* **Cloud Path (`gemini-3.8-flash`)**: Used for online reasoning, grounded route research, and pack building. Protected by **Firebase App Check** attestation tokens.
* **On-Device Path (`Gemini Nano 4` / Local Vault)**: Used during offline dead-zone travel or when Firebase is unconfigured. Routes queries locally with verbatim citation quotes.
* **Refusal Guard**: If a query is outside the scope of saved trip documents (e.g., sports scores, elections), the guard returns an explicit refusal state: *"This information is not in your saved trip documents or offline vault."*

```
                           ┌─────────────────────────────────────────┐
                           │            Traveler Query               │
                           └────────────────────┬────────────────────┘
                                                │
                                    ┌───────────┴───────────┐
                                    │ Network Connectivity? │
                                    └─────┬───────────┬─────┘
                                          │           │
                              ┌───────────┘           └───────────┐
                              ▼                                   ▼
                    [ ONLINE CONNECTED ]                [ DEAD-ZONE OFFLINE ]
                              │                                   │
              ┌───────────────┴───────────────┐        ┌──────────┴───────────┐
              │  Firebase AI Logic SDK        │        │  Local Trip Vault    │
              │  • gemini-3.8-flash           │        │  • Gemini Nano 4     │
              │  • Firebase App Check Token   │        │  • Verbatim Citations│
              └───────────────┬───────────────┘        └──────────┬───────────┘
                              │                                   │
                              └───────────┬───────────────────────┘
                                          ▼
                           ┌─────────────────────────────────────────┐
                           │   Response + Citation & Map Reference   │
                           └─────────────────────────────────────────┘
```

---

## 📊 Evaluation Results (20 Labeled Questions)

Tested across 20 representative travel questions (Fuel, Medical, Pass Closures, Lodging, Out-of-Domain Refusals):

| Metric | Result |
| :--- | :--- |
| **Total Test Queries** | 20 |
| **Correct Fact Answers** | 16 / 16 (100%) |
| **Correct Out-of-Domain Refusals** | 4 / 4 (100%) |
| **Hallucinated Quotes** | 0 / 20 (0%) |
| **On-Device Local Vault Latency (Median)** | ~140 ms |
| **Cloud Gemini 3.8 Flash Latency (Median)** | ~820 ms |

---

## 🗺️ Third-Party Services & Attribution

* **Esri World Topographic Map**: Topographic raster tiles provided by Esri (`ArcGIS World_Topo_Map`).
* **OpenStreetMap Nominatim**: Geocoding and place search; queries cached locally.
* **OSRM (Open Source Routing Machine)**: Road route geometry for driving, biking, and walking modes; cached locally.

---

## 🚨 Emergency Numbers Disclaimer

Regional emergency contacts listed in the app (e.g. `112` in EU/India, `1414 REGA` in Switzerland, `911` in US) are provided for offline reference. Travelers must **verify numbers locally** prior to departure.  
*(Last verified: October 2026).*

---

## ⚙️ Setup & Installation Instructions

### 1. Install Dependencies
```bash
npm install
```
*(Note: `patch-package` runs automatically during `postinstall` to apply native fixes for `@react-native-firebase/app`).*

### 2. Typecheck Codebase
```bash
npm run typecheck
```

### 3. Configure Firebase (Optional for Cloud Testing)
1. Add an Android app with package name `com.temprnrunner` in your Firebase Console.
2. Download `google-services.json` and copy to `android/app/google-services.json`:
   ```bash
   cp /path/to/downloaded/google-services.json android/app/google-services.json
   ```
   *(A reference template is provided at `android/app/google-services.json.example`).*
3. If no `google-services.json` is present, the app safely defaults to local trip vault inference with zero crashes.

### 4. Build and Run on Android
```bash
# Build and install on connected device/emulator
npx react-native run-android
```

---

## 📜 License

Distributed under the [Apache License 2.0](LICENSE).
