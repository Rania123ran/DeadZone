# DeadZone Co-Pilot — Roadmap & Status

**DeadZone Co-Pilot** is an offline-first hybrid travel assistant designed for expeditions and remote travel where cellular connectivity is intermittent or non-existent.

---

## 🚀 Completed Features & Architecture

### 1. Offline-First Room Architecture & Reactive Sync (`:core`)
- [x] **Room Entities & DAOs**: Complete schema for trips (`TripEntity`), verified travel facts (`FactEntity`), background question queue (`QueuedQuestionEntity`), and audit logs (`RunLogEntity`).
- [x] **Active Trip State Across App Tabs**: Reactive `StateFlow` and Room `Flow` observation syncing `activeTripId` across **Home**, **Route**, **Travel AI**, and **Travel Packs** without overwriting user-created trips.
- [x] **Safe Trip Creation**: Form validation, origin/destination geocoding, and automatic Room persistence.

### 2. High-Performance OpenStreetMap Engine (`RouteScreen.kt`)
- [x] **Dark-Mode OpenTopoMap Tiles**: Fast, key-less topographic tiles overlaid with high-contrast tactical dark matrix filters.
- [x] **Dynamic Waypoint & Corridor Assembly**: Real highway curvature and sequential waypoint geocoding from origin to destination for any custom trip in the world.
- [x] **Segment Highlighting**: Neon cyan highway polyline highlighting the currently selected route stage, with automatic camera bounds calculation (`BoundingBox`).
- [x] **Offline Tile Caching**: Hardware-accelerated tile caching in app internal storage for zero-connectivity navigation.

### 3. OpenStreetMap Overpass POI Corridor Service (`RouteCorridorPoiService.kt`)
- [x] **Real-Time Corridor Fuel Station Extraction**: Queries OpenStreetMap Overpass API (`https://overpass-api.de/api/interpreter`) with a 5-second timeout for `amenity=fuel` nodes and ways along the trip's corridor.
- [x] **Intelligent Brand & Locality Parsing**: Resolves official station names, brands (e.g. Shell, IOCL, BPCL, HPCL), street addresses, and exact GPS coordinates, skipping unnamed nodes when named stations exist.
- [x] **Room Fact Ingestion**: Real corridor stations are automatically converted to `FactEntity` (`FactCategory.FUEL`, `sourceLabel = "OpenStreetMap Verified"`), purging generic placeholder text.

### 4. Grounded Travel AI & VerbatimGuard (`AssistantScreen.kt` & `:core`)
- [x] **Upgraded Cloud Model Engine**: Updated to production model `gemini-3.8-flash` (with `gemini-3.8-flash-lite` fallback) for pre-flight AI packs and cloud Q&A.
- [x] **Voice Input (Speech-to-Text)**: Added microphone voice input button using `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` with graceful offline fallback.
- [x] **Deterministic Question Routing**: Instant routing for emergency contacts (112, 1077) and live road/weather condition offline gating (`REQUIRES_LIVE_CHECK`).
- [x] **Multi-Turn BM25 Token Matching**: High-recall travel synonym expansion (fuel $\leftrightarrow$ petrol $\leftrightarrow$ diesel $\leftrightarrow$ pump, accommodation $\leftrightarrow$ hotel $\leftrightarrow$ camp).
- [x] **VerbatimGuard Verification**: Zero-hallucination verification guaranteeing answers cite exact quotes from stored local facts or safely refuse.
- [x] **Interactive Location Cards & "Open on Route Map"**: Location answers (fuel stops, medical centers, hotels, checkpoints) render a card with distance and coordinates. Clicking **"Open on Route Map"** triggers tab switching and camera flight directly to that station on the map.

### 5. Offline Center & Reconnect Sync Engine (`OfflineScreen.kt`)
- [x] **Dead-Zone Simulation**: Radio mode toggling (Airplane / Dead Zone / Online) to test app resilience without physical disconnects.
- [x] **Background Sync Queue**: Auto-flushes pending offline questions via WorkManager (`BatchFlushWorker`) when network transitions to `ONLINE`.
- [x] **Multi-Select Filter Chips**: Responsive `Set<String>` toggle chips for category and trip preference filtering.

### 6. Navigation & Material 3 Dark Terrain UX
- [x] **Predictive & System Back Navigation**: Clean back navigation handlers closing bottom sheets, clearing dialogs, and returning to the home screen.
- [x] **Tactical Dark Palette**: High-contrast slate and midnight surfaces with emerald safety indicators and amber warnings.

---

## 📋 Remaining Polish & Testing Items

- [ ] **Physical Device Stress Testing**: Run on low-RAM test devices (e.g., 3GB/4GB RAM) during active GPS tracking to profile tile memory churn.
- [ ] **Track Recording**: Optional GPX track recording during real-world dead-zone drives.
- [ ] **Audio/TTS Response**: Optional voice readout of critical turn warnings when driving mode is engaged.

---

## 🔒 Pre-Demo Security & Clean-up Checklist

> [!CAUTION]
> **Mandatory Security Actions Before Final Public Release / Live Demo:**

1. **Firebase App Check Debug Secret Revocation**:
   - [ ] Go to [Firebase Console](https://console.firebase.google.com/) $\to$ **App Check** $\to$ **Apps** $\to$ **Debug Tokens**.
   - [ ] Revoke or delete any temporary debug tokens used during local physical device debugging.
   - [ ] Ensure `local.properties` containing `APP_CHECK_DEBUG_TOKEN` remains untracked and excluded in `.gitignore`.
2. **Google Services Audit**:
   - [ ] Confirm `app/google-services.json` is never committed to public repositories.
   - [ ] Verify SHA-256 fingerprints configured in Firebase Console match the release signing key.
3. **Overpass & Map Tile Rate Limit Protection**:
   - [ ] Overpass queries are guarded by a 5-second timeout and clamped corridor bounding boxes ($< 3.0^\circ$).
