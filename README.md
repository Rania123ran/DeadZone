# 🏔️ DeadZone Co-Pilot

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Build](https://img.shields.io/badge/Build-Passing-brightgreen.svg)]()
[![Hackathon](https://img.shields.io/badge/Hackathon-%23BuildHybridAI%202026-orange.svg)]()

> **Offline-First Hybrid Travel Assistant** built with **Firebase AI Logic** (Gemini Nano on-device in Chrome + Cloud Gemini).

Designed for zero-connectivity journeys (e.g. Manali &rarr; Leh highway), DeadZone Co-Pilot lets travelers prepare online, travel completely offline with strict verbatim grounding, and auto-sync on reconnect.

---

## ⚡ Architecture: The Hybrid Lifecycle

```mermaid
flowchart TD
    subgraph OnlinePreparation ["1. Online (Before Departure)"]
        A[User Documents: PDFs & Tickets] --> B[Cloud Gemini Structured Ingestion]
        B --> C[Dead-Zone Route Pack Generator]
        C --> D[(Local IndexedDB Facts Vault)]
    end

    subgraph OfflineTravel ["2. Offline Travel (Dead Zone)"]
        E[Traveler Question] --> F[Deterministic Router]
        F -->|Emergency Keywords| G[Instant Static Emergency Card]
        F -->|Live Intent: open now / traffic| H[Offline Queue: Needs Live Info]
        F -->|Travel Itinerary Query| I[BM25 + Synonym Retrieval]
        I -->|Below Threshold| J[not_in_docs: No Model Call]
        I -->|Top Facts| K[Chrome Gemini Nano: On-Device QA]
        K --> L[Guard Verification: Fact ID + Verbatim Quote]
        L -->|Pass| M[Answered + Verbatim Citation Badge]
        L -->|Fail / Invented| N[Downgrade to not_in_docs]
    end

    subgraph ReconnectSync ["3. Reconnect (Signal Restored)"]
        O[Connectivity Probe: 2x RTT Ping] --> P[Flush Queue: ONE Batched Cloud Request]
        P --> Q[Grounded Answers + Itinerary Patches]
        Q --> D
    end
```

---

## 📁 Repository Structure

```
.
├── src/
│   ├── core/                  # BACKEND / AI-LOGIC PACKAGE
│   │   ├── index.ts           # Public API & contract exports
│   │   ├── types.ts           # Core types (Fact, AskResult, Repository, etc.)
│   │   ├── config.ts          # Config loader (cloud model, probe, retrieval)
│   │   ├── firebase.ts        # Firebase AI Logic init & model mode factories
│   │   ├── capabilities.ts    # Nano detection & device model warmup
│   │   ├── repository.ts      # InMemoryRepository & IndexedDBRepository
│   │   ├── retrieval.ts       # BM25 + travel synonyms + chunking (Phase 1)
│   │   ├── router.ts          # Deterministic pre-LLM router (Phase 1)
│   │   ├── guard.ts           # Verbatim quote & number hallucination guard (Phase 1)
│   │   ├── qa.ts              # Gemini Nano prompt & JSON schema (Phase 2)
│   │   ├── queue.ts           # Persistent offline question queue (Phase 3)
│   │   ├── sync.ts            # Batched cloud flush & patches (Phase 3)
│   │   ├── ingest.ts          # pdf.js + cloud structured extraction (Phase 4)
│   │   ├── pack.ts            # Route dead-zone pack builder (Phase 4)
│   │   └── logs.ts            # Audit RunLog tracking
│   ├── ui/                    # FRONTEND WORKSPACE (For UI Teammate)
│   │   ├── README.md          # 📖 Complete UI Developer Integration Guide
│   │   ├── index.ts           # UI entry point & mountApp()
│   │   ├── app.ts             # Interactive UI shell (Chat, Facts Vault, Queue)
│   │   ├── sample-data.ts     # Realistic fake Manali->Leh itinerary data
│   │   └── types.ts           # UI state models
│   ├── eval/                  # EVALUATION & CAPABILITY BENCHMARK
│   │   ├── capability-page.ts # Capability inspector & real on-device runner
│   │   ├── sample-trip.json   # 30-question eval itinerary dataset
│   │   └── questions.json     # Labeled evaluation questions
│   └── main.ts                # Application root with view switching
├── tests/                     # Unit test suites (FakeEngine in Vitest)
├── index.html                 # Main web container
├── package.json               # Dependencies & scripts
├── tsconfig.json              # Strict TypeScript config (no implicit any)
├── vite.config.ts             # Vite bundler config with path aliases (@core, @ui)
└── vitest.config.ts           # Vitest configuration
```

---

## 🤝 For the Frontend Teammate

All backend capabilities are exported from `@core`. You can import and use them anywhere in `src/ui`:

```typescript
import {
  ask,
  ingestText,
  ingestImage,
  extractPdfText,
  buildPack,
  getQueue,
  flushQueue,
  onConnectivityChange,
  type AskResult,
  type Fact
} from '@core';
```

See **[`src/ui/README.md`](file:///Users/balajimali/Developer/Experiments/hackathons/src/ui/README.md)** for detailed component recipes, status definitions, and citation rendering tips!

---

## 🚀 Getting Started

### 1. Install Dependencies
```bash
npm install
```

### 2. Configure Environment
```bash
cp .env.example .env
```
*(Default values work out-of-the-box for local testing with App Check debug mode).*

### 3. Run Dev Server
```bash
npm run dev
```
Open **`http://localhost:5173`** in Chrome Desktop.

- **Tab 1 ("Frontend UI")**: The traveler interface built in `src/ui`.
- **Tab 2 ("AI Logic & Capability Tester")**: Runs real on-device calls and displays Prompt API status.

### 4. Run Unit Tests & Type Check
```bash
npm test          # Runs Vitest unit tests
npm run build     # Runs tsc --noEmit && vite build
```

---

## 🛠️ Enabling Chrome Gemini Nano on Mac/Windows

To run on-device inference with Chrome's built-in Prompt API:
1. Open Chrome Desktop (version 128+ or Canary).
2. Go to `chrome://flags/#prompt-api-for-gemini-nano` &rarr; set to **Enabled**.
3. Go to `chrome://flags/#optimization-guide-on-device-model` &rarr; set to **Enabled BypassPerfRequirement**.
4. Relaunch Chrome.
5. Go to `chrome://components` &rarr; locate **Optimization Guide On Device Model** &rarr; click **Check for update** until the status is up-to-date.

---

## 📜 License

[Apache License 2.0](LICENSE) - Free to use, modify, and distribute.
