# Frontend Integration Guide & Contract: DeadZone Co-Pilot

Welcome! This guide explains everything you need to build the UI (`src/ui`) against the `@core` AI Logic package.

## 🎯 Architecture Overview

**DeadZone Co-Pilot** is an offline-first hybrid travel assistant designed for journeys with intermittent or zero internet connectivity (such as the Manali &rarr; Leh mountain pass).

- **Online (Preparation)**: Cloud Gemini ingests tickets/hotel PDFs and generates a route "dead-zone pack" (fuel, ATM, medical, permits, checkpoints, emergency numbers) saved into local IndexedDB.
- **Offline (Travel)**: On-device Gemini Nano (via Chrome Prompt API & Firebase AI Logic) answers traveler questions directly from stored facts without requiring internet.
- **Strict Verbatim Grounding**: Every answer is grounded with a verbatim quote citation, or safely routed to `queued` (needs live info) or `not_in_docs`.
- **Automatic Sync (Reconnect)**: When internet is restored, queued questions are sent in a single batched cloud request that returns answers and itinerary patches (delays, conflicts, Plan B updates).

---

## 📦 How to Import

All backend logic, persistence, and inference are exported directly from `@core`:

```typescript
import {
  ask,
  ingestText,
  ingestImage,
  extractPdfText,
  buildPack,
  getQueue,
  flushQueue,
  probeConnectivity,
  onConnectivityChange,
  getRunLogs,
  IndexedDBRepository,
  setRepository,
  type Fact,
  type AskResult,
  type PackItem,
  type QueuedQuestion,
  type ConnectivityState
} from '@core';
```

---

## 🛠️ Key API Functions & Usage

### 1. Asking Questions (`ask`)

This is the primary user-facing function for the travel assistant chat/search bar:

```typescript
const result: AskResult = await ask("What time does our morning bus leave?", "trip-manali-leh");
```

#### Result Contract (`AskResult`):

```typescript
type AskResult = {
  status: 'answered' | 'queued' | 'not_in_docs' | 'error';
  answer?: string;
  citation?: {
    factId: string;
    quote: string; // Exact verbatim quote from saved facts
  };
  path: 'on-device' | 'cloud' | 'retrieval-only' | 'static';
  latencyMs: number;
  queuedId?: string;
};
```

#### Recommended UI Handling for `status`:

| Status | What it means | How to display in UI |
| :--- | :--- | :--- |
| `'answered'` | Confidently answered from local docs | Render `result.answer` with a badge showing `result.path` (e.g. ⚡ *On-Device Nano* or ☁️ *Cloud*), and display the verbatim quote in `result.citation.quote`. |
| `'queued'` | Question requires live data (e.g. "Is the pass open right now?", "What's the current fuel price?") | Display: *"Needs live info. Saved to offline queue & will auto-sync on reconnect."* (Show badge with `queuedId`). |
| `'not_in_docs'` | Not present in user documents (blocked before hallucinating) | Display: *"Not found in your itinerary documents."* |
| `'error'` | Unexpected failure | Show friendly error message with retry button. |

---

### 2. Connectivity & Queue Monitoring

DeadZone Co-Pilot monitors internet connectivity and manages an offline queue:

```typescript
// 1. Listen for connectivity state changes: 'online' | 'weak' | 'offline'
const unsubscribe = onConnectivityChange((state: ConnectivityState) => {
  console.log(`Current connectivity: ${state}`);
  // Update header badge or offline banner
});

// 2. Read pending queued questions
const queuedItems = await getQueue("trip-manali-leh");

// 3. Trigger queue flush (automatically or via manual "Sync Now" button)
const syncResult = await flushQueue("trip-manali-leh");
console.log(`Synced ${syncResult.answers.length} answers, applied ${syncResult.itineraryPatches.length} patches.`);
```

---

### 3. Ingesting User Documents & Tickets

Allow users to upload tickets, booking confirmations, or route notes:

#### A. PDF Extraction (Tickets & Hotel Bookings)
```typescript
const arrayBuffer = await file.arrayBuffer();
const rawText = await extractPdfText(new Uint8Array(arrayBuffer));
const facts: Fact[] = await ingestText(rawText, tripId, 'ticket');
```

#### B. Direct Text / Notes
```typescript
const facts: Fact[] = await ingestText(userInputText, tripId, 'hotel');
```

#### C. Ticket Images / Screenshots
```typescript
const imageBytes = new Uint8Array(await file.arrayBuffer());
const facts: Fact[] = await ingestImage(imageBytes, file.type, tripId, "Hotel Booking Voucher");
```

---

### 4. Building Route "Dead-Zone Packs"

Before losing signal, travelers can generate a Dead-Zone Pack:

```typescript
const packItems: PackItem[] = await buildPack(
  "trip-manali-leh",
  "Manali to Leh highway via Rohtang, Keylong, Sarchu, and Tanglang La"
);
```

Each `PackItem` contains verified details for fuel, medical posts, ATMs, checkpoints, permits, and emergency contacts.

---

### 5. Persistence: Enabling IndexedDB

By default, an in-memory repository is active. To persist facts across reloads in the browser, initialize `IndexedDBRepository`:

```typescript
import { setRepository, IndexedDBRepository } from '@core';

// Run once at app startup:
setRepository(new IndexedDBRepository());
```

---

## 🎨 Recommended UI Components to Build

1. **Top Bar**:
   - Connection status pill (`🟢 Online`, `🟡 Weak`, `🔴 Offline / Dead-Zone`).
   - Sync badge showing number of queued questions.
2. **Chat / Q&A Box**:
   - Text input with pre-filled suggestions (e.g. *"When is check-in?"*, *"Where is the last petrol pump?"*).
   - Answer cards displaying:
     - Answer text
     - Inference path pill (`⚡ On-Device Nano (42ms)` vs `☁️ Cloud Gemini`)
     - Citation drawer/expandable quote
3. **Itinerary & Document Vault**:
   - List of saved facts categorized by kind (`ticket`, `hotel`, `pack`, `emergency`).
   - Upload button for PDFs and images.
4. **Offline Queue Drawer**:
   - Displays questions waiting for cell signal.
   - Shows sync status and manual "Sync Now" button.
