# 🏔️ DeadZone Co-Pilot (React Native App)

DeadZone Co-Pilot is a React Native survival companion that gives travelers a **True-Offline Topographical Map**, a **Zero-Downtime Hybrid AI Assistant**, and a **Tactical Travel Vault**. It operates seamlessly whether you have 5G signal or are deep in a high-altitude mountain dead zone.

---

## ⚡ Key Features

1. **Firebase AI Logic (`@react-native-firebase/ai`) + App Check**:
   - Executes live cloud inference with `gemini-1.5-flash` when online.
   - Protected by Firebase App Check debug attestation tokens for development and testing.
   - Graceful fallback: If Firebase is unconfigured or network signal drops, automatically routes to the **Offline Trip Vault** without crashing.

2. **True-Offline Topo Engine**:
   - Interactive Leaflet/WebView topomap with Cache API tile persistence.
   - Road-snapped OSRM corridor routing for `Car`, `Bike`, and `Walk` modes.
   - Pre-mapped checkpoints, fuel stations (`F`), medical facilities (`+`), hotels (`H`), ghats (`G`), and scenic photo spots (`P`).

3. **Tactical Travel Pack & Persistence**:
   - Searchable offline survival facts database categorized into `FUEL`, `MEDICAL`, `ROUTE`, `HOTEL`, `TRANSPORT`, and `NOTES`.
   - Add custom notes persisted locally via AsyncStorage.

---

## ⚙️ Firebase Setup for Judging & Testing

To test live Firebase AI Logic cloud inference with App Check on your Firebase project:

1. Create an Android app in your Firebase Console with package name **`com.temprnrunner`**.
2. Download `google-services.json`.
3. Copy `google-services.json` into `android/app/google-services.json`:
   ```bash
   cp /path/to/your/google-services.json android/app/google-services.json
   ```
   *(A reference template is provided at `android/app/google-services.json.example`).*

*(Note: If no `google-services.json` is provided or Firebase is unconfigured, the app safely defaults to local trip vault inference with zero crashes).*

---

## 🚀 Build Setup

1. **Install Dependencies**:
   ```bash
   npm install
   ```
2. **Typecheck Codebase**:
   ```bash
   npm run typecheck
   ```
3. **Build Android Debug APK**:
   ```bash
   cd android
   ./gradlew assembleDebug
   ```
4. **Run on Android Emulator or Device**:
   ```bash
   npx react-native run-android
   ```

---

## 📜 License
[Apache License 2.0](../LICENSE)
