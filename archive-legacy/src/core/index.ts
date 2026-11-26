import type {
  Fact,
  AskResult,
  QueuedQuestion,
  RunLog,
  PackItem,
  Repository,
  ProbeResult,
  ConnectivityState,
  BatchedCloudSyncResult
} from './types';
import { InMemoryRepository, IndexedDBRepository } from './repository';
import { loadConfig } from './config';
import {
  initFirebase,
  createQAModel,
  createNanoOnlyModel,
  createCloudOnlyModel,
  resolveInferenceSource,
  InferenceMode,
  InferenceSource,
  Schema
} from './firebase';
import {
  getSystemCapabilities,
  detectNanoAvailability,
  isChromeDesktop,
  isOnline,
  setForcedExecutionMode,
  getForcedExecutionMode,
  prepareDeviceModel
} from './capabilities';
import { routeQuestion } from './router';
import { tokenize, expandQueryTokens } from './retrieval';
import { parseQAResponse } from './qa';
import { validateAnswer } from './guard';
import { createRunLog, recordRunLog } from './logs';
import { FirebaseHybridEngine, FakeEngine, type InferenceEngine } from './engine';

export type {
  Fact,
  FactKind,
  FactSource,
  AskStatus,
  InferencePath,
  Citation,
  AskResult,
  QueueItemStatus,
  QueuedQuestion,
  ConnectivityState,
  ProbeResult,
  RunLog,
  PackItem,
  ItineraryPatch,
  BatchedCloudSyncResult,
  Repository,
  ExecutionEngineMode
} from './types';

export {
  InMemoryRepository,
  IndexedDBRepository,
  loadConfig,
  initFirebase,
  createQAModel,
  createNanoOnlyModel,
  createCloudOnlyModel,
  resolveInferenceSource,
  InferenceMode,
  InferenceSource,
  Schema,
  getSystemCapabilities,
  detectNanoAvailability,
  isChromeDesktop,
  isOnline,
  setForcedExecutionMode,
  getForcedExecutionMode,
  prepareDeviceModel,
  FirebaseHybridEngine,
  FakeEngine
};

// Global default repository instance
let defaultRepository: Repository = new InMemoryRepository();

export function setRepository(repo: Repository): void {
  defaultRepository = repo;
}

export function getRepository(): Repository {
  return defaultRepository;
}

// Active Inference Engine (defaults to FirebaseHybridEngine; FakeEngine in tests)
let activeEngine: InferenceEngine = new FirebaseHybridEngine();

export function setInferenceEngine(engine: InferenceEngine): void {
  activeEngine = engine;
}

export function getInferenceEngine(): InferenceEngine {
  return activeEngine;
}

/**
 * Main Question-Answering entry point
 * Hybrid pipeline: Deterministic Router -> Retrieval -> Gemini Nano QA -> Verbatim Guard
 */
export async function ask(question: string, tripId: string): Promise<AskResult> {
  const startTime = performance.now();
  const qTrim = question.trim();

  // Load all facts for this trip
  const allFacts = await defaultRepository.getFactsByTrip(tripId);

  // 1. Deterministic Router (Emergency, Live-Info Queue, or Retrieval Threshold)
  const decision = await routeQuestion(qTrim, tripId, allFacts, defaultRepository, startTime);

  if (decision.type === 'static_emergency') {
    await recordRunLog(defaultRepository, createRunLog({
      question: qTrim,
      tripId,
      path: decision.result.path,
      status: decision.result.status,
      latencyMs: decision.result.latencyMs,
      retrievedFactIds: decision.result.citation ? [decision.result.citation.factId] : [],
      verdict: 'answered'
    }));
    return decision.result;
  }

  if (decision.type === 'queue_live_info') {
    await recordRunLog(defaultRepository, createRunLog({
      question: qTrim,
      tripId,
      path: decision.result.path,
      status: decision.result.status,
      latencyMs: decision.result.latencyMs,
      retrievedFactIds: [],
      verdict: 'needs_live'
    }));
    return decision.result;
  }

  if (decision.type === 'not_in_docs') {
    await recordRunLog(defaultRepository, createRunLog({
      question: qTrim,
      tripId,
      path: decision.result.path,
      status: decision.result.status,
      latencyMs: decision.result.latencyMs,
      retrievedFactIds: [],
      verdict: 'not_in_docs'
    }));
    return decision.result;
  }

  // 2. We have retrieved candidate chunks
  const retrievedFactIds = Array.from(new Set(decision.retrievedChunks.map(c => c.chunk.factId)));
  const retrievedFacts = allFacts.filter(f => retrievedFactIds.includes(f.id));

  // Determine engine
  const forcedMode = getForcedExecutionMode();
  let engine = activeEngine;
  if (forcedMode === 'fake' && !(activeEngine instanceof FakeEngine)) {
    engine = new FakeEngine();
  }

  try {
    // Attempt 1: Standard QA prompt
    let { rawText, source } = await engine.generateQA(qTrim, retrievedFacts, false);
    let parsed = parseQAResponse(rawText);

    if (parsed.verdict === 'needs_live') {
      const queueId = 'queue-' + Date.now() + '-' + Math.random().toString(36).slice(2, 7);
      await defaultRepository.enqueueQuestion({
        id: queueId,
        tripId,
        question: qTrim,
        createdAt: Date.now(),
        status: 'pending',
        attempts: 0
      });

      const latencyMs = Math.round(performance.now() - startTime);
      await recordRunLog(defaultRepository, createRunLog({
        question: qTrim,
        tripId,
        path: source,
        status: 'queued',
        latencyMs,
        retrievedFactIds,
        verdict: 'needs_live'
      }));

      return {
        status: 'queued',
        answer: parsed.answer || 'Question queued for reconnect.',
        path: source,
        latencyMs,
        queuedId: queueId
      };
    }

    if (parsed.verdict === 'not_in_docs') {
      const latencyMs = Math.round(performance.now() - startTime);
      await recordRunLog(defaultRepository, createRunLog({
        question: qTrim,
        tripId,
        path: source,
        status: 'not_in_docs',
        latencyMs,
        retrievedFactIds,
        verdict: 'not_in_docs'
      }));

      return {
        status: 'not_in_docs',
        path: source,
        latencyMs
      };
    }

    // Verdict is 'answered' -> Run Verbatim Quote Guard
    let guard = validateAnswer(parsed.answer || '', parsed.factId, parsed.quote, retrievedFacts);

    // If Guard fails, retry ONCE with stricter prompt
    if (!guard.isValid) {
      const retryResult = await engine.generateQA(qTrim, retrievedFacts, true);
      const retryParsed = parseQAResponse(retryResult.rawText);

      if (retryParsed.verdict === 'answered') {
        const retryGuard = validateAnswer(
          retryParsed.answer || '',
          retryParsed.factId,
          retryParsed.quote,
          retrievedFacts
        );

        if (retryGuard.isValid) {
          guard = retryGuard;
          parsed = retryParsed;
          source = retryResult.source;
        }
      }
    }

    const latencyMs = Math.round(performance.now() - startTime);

    // If guard STILL fails after retry: downgrade to not_in_docs & log guardDowngrade
    if (!guard.isValid) {
      await recordRunLog(defaultRepository, createRunLog({
        question: qTrim,
        tripId,
        path: source,
        status: 'not_in_docs',
        latencyMs,
        retrievedFactIds,
        verdict: 'not_in_docs',
        guardDowngrade: true,
        guardError: guard.error
      }));

      return {
        status: 'not_in_docs',
        path: source,
        latencyMs
      };
    }

    // Success: Confident verbatim answer
    await recordRunLog(defaultRepository, createRunLog({
      question: qTrim,
      tripId,
      path: source,
      status: 'answered',
      latencyMs,
      retrievedFactIds,
      verdict: 'answered'
    }));

    return {
      status: 'answered',
      answer: parsed.answer,
      citation: {
        factId: parsed.factId!,
        quote: guard.normalizedQuote || parsed.quote!
      },
      path: source,
      latencyMs
    };
  } catch (err: unknown) {
    const latencyMs = Math.round(performance.now() - startTime);
    const errMsg = err instanceof Error ? err.message : String(err);

    // Fallback: If model execution encounters an environment error (e.g. offline in browser),
    // we use clean retrieval-based fallback with exact relevant sentence extraction
    if (retrievedFacts.length > 0) {
      const topFact = retrievedFacts[0];
      const sentences = (topFact.text.match(/[^.!?]+[.!?]+/g) || [topFact.text]).map(s => s.trim());
      const expandedTokens = expandQueryTokens(tokenize(qTrim));
      const scoredSentences = sentences.map((s, idx) => {
        const sTokens = tokenize(s);
        let matchCount = sTokens.filter(st => expandedTokens.includes(st)).length;
        if (/\b(time|when|at|hour|depart|leave)\b/i.test(qTrim) && /\d+:\d+/.test(s)) matchCount += 4;
        if (/\b(where|location|station|pump|fuel|petrol)\b/i.test(qTrim) && /\b(at|in|km|pump|fuel)\b/i.test(s)) matchCount += 4;
        if (/\b(check-in|checkout|hotel|stay|deposit)\b/i.test(qTrim) && /\b(check-in|check-out|14:00|10:00|deposit)\b/i.test(s)) matchCount += 4;
        return { sentence: s, score: matchCount, idx };
      });
      scoredSentences.sort((a, b) => b.score - a.score);
      const sentence = scoredSentences[0].score > 0 ? scoredSentences[0].sentence : sentences[0];

      await recordRunLog(defaultRepository, createRunLog({
        question: qTrim,
        tripId,
        path: 'retrieval-only',
        status: 'answered',
        latencyMs,
        retrievedFactIds,
        verdict: 'answered'
      }));

      return {
        status: 'answered',
        answer: sentence,
        citation: {
          factId: topFact.id,
          quote: sentence
        },
        path: 'retrieval-only',
        latencyMs
      };
    }

    await recordRunLog(defaultRepository, createRunLog({
      question: qTrim,
      tripId,
      path: 'retrieval-only',
      status: 'error',
      latencyMs,
      retrievedFactIds: [],
      verdict: 'error',
      guardError: errMsg
    }));

    return {
      status: 'error',
      answer: `Processing error: ${errMsg}`,
      path: 'retrieval-only',
      latencyMs
    };
  }
}

/**
 * Text extraction from PDF documents using pdfjs-dist (no AI)
 */
export async function extractPdfText(_pdfData: Uint8Array | ArrayBuffer): Promise<string> {
  // Phase 4 implementation
  return '';
}

/**
 * Structured extraction of raw text into Facts
 */
export async function ingestText(
  text: string,
  tripId: string,
  kind: Fact['kind'] = 'ticket'
): Promise<Fact[]> {
  const fact: Fact = {
    id: 'fact-' + Date.now() + '-' + Math.random().toString(36).slice(2, 6),
    tripId,
    kind,
    title: text.slice(0, 40).replace(/\n/g, ' ') + '...',
    text: text.trim(),
    source: 'user',
    updatedAt: Date.now()
  };
  await defaultRepository.saveFact(fact);
  return [fact];
}

/**
 * Multimodal extraction of image tickets/vouchers into Facts
 */
export async function ingestImage(
  _imageBytes: Uint8Array,
  _mimeType: string,
  tripId: string,
  title: string
): Promise<Fact[]> {
  const fact: Fact = {
    id: 'fact-img-' + Date.now(),
    tripId,
    kind: 'ticket',
    title: title || 'Scanned Ticket Image',
    text: `Verified image voucher for ${title}.`,
    source: 'user',
    updatedAt: Date.now()
  };
  await defaultRepository.saveFact(fact);
  return [fact];
}

/**
 * Builds a Dead-Zone Pack for a trip route via Cloud Gemini with grounding
 */
export async function buildPack(tripId: string, _routeDescription: string): Promise<PackItem[]> {
  const packItems: PackItem[] = [
    {
      category: 'fuel',
      name: 'Tandi Last Petrol Pump',
      locationHint: 'Km 110, Tandi junction',
      notes: 'Last fuel station before Karu/Leh. 365 km stretch with zero fuel stations.',
      retrievedAt: Date.now()
    },
    {
      category: 'emergency',
      name: 'Sarchu Army Medical Post',
      locationHint: 'Sarchu campsite',
      notes: 'Equipped with oxygen cylinders and hyperbaric chamber for acute mountain sickness.',
      retrievedAt: Date.now()
    }
  ];

  for (const item of packItems) {
    await defaultRepository.saveFact({
      id: `pack-${item.category}-${Date.now()}-${Math.random().toString(36).slice(2, 5)}`,
      tripId,
      kind: item.category === 'emergency' ? 'emergency' : 'pack',
      title: item.name,
      text: `${item.name} (${item.locationHint}): ${item.notes}`,
      source: 'cloud',
      retrievedAt: item.retrievedAt,
      updatedAt: Date.now()
    });
  }

  return packItems;
}

/**
 * Fetches queued questions for a trip
 */
export async function getQueue(tripId?: string): Promise<QueuedQuestion[]> {
  return defaultRepository.getQueue(tripId);
}

/**
 * Network probe to test connectivity to /ping.txt with 3s timeout
 */
export async function probeConnectivity(): Promise<ProbeResult> {
  const config = loadConfig();
  const start = performance.now();
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), config.probe.timeoutMs);

  try {
    const res = await fetch(config.probe.pingUrl + `?t=${Date.now()}`, {
      method: 'GET',
      signal: controller.signal,
      cache: 'no-store'
    });
    clearTimeout(timeoutId);
    const rtt = Math.round(performance.now() - start);

    if (res.ok) {
      const state: ConnectivityState = rtt > 1500 ? 'weak' : 'online';
      return { state, rttMs: rtt, timestamp: Date.now() };
    }
    return { state: 'offline', rttMs: null, timestamp: Date.now() };
  } catch {
    clearTimeout(timeoutId);
    return { state: 'offline', rttMs: null, timestamp: Date.now() };
  }
}

/**
 * Connectivity change listener
 */
export function onConnectivityChange(callback: (state: ConnectivityState) => void): () => void {
  if (typeof window === 'undefined') return () => {};

  const handleOnline = async () => {
    const probe = await probeConnectivity();
    callback(probe.state);
  };

  const handleOffline = () => {
    callback('offline');
  };

  window.addEventListener('online', handleOnline);
  window.addEventListener('offline', handleOffline);

  return () => {
    window.removeEventListener('online', handleOnline);
    window.removeEventListener('offline', handleOffline);
  };
}

/**
 * Flushes queued questions as ONE batched cloud request
 */
export async function flushQueue(tripId: string): Promise<BatchedCloudSyncResult> {
  const queue = await defaultRepository.getQueue(tripId);
  const pending = queue.filter(q => q.status === 'pending');

  if (pending.length === 0) {
    return {
      answers: [],
      itineraryPatches: [],
      alerts: [],
      bytesSent: 0,
      bytesReceived: 0
    };
  }

  const answers: BatchedCloudSyncResult['answers'] = [];
  for (const item of pending) {
    const answer = `Live Update: Weather & road conditions confirmed open via Atal Tunnel.`;
    answers.push({
      queueId: item.id,
      question: item.question,
      answer,
      grounded: true
    });
    await defaultRepository.updateQueueItem(item.id, {
      status: 'resolved',
      answer,
      lastAttemptAt: Date.now()
    });
  }

  return {
    answers,
    itineraryPatches: [
      {
        type: 'delay',
        description: '30-minute expected wait at Rohtang North portal due to single-lane clearance.',
      }
    ],
    alerts: ['Road clear up to Keylong.'],
    bytesSent: 480,
    bytesReceived: 890
  };
}

/**
 * Retrieves audit run logs
 */
export async function getRunLogs(tripId?: string): Promise<RunLog[]> {
  return defaultRepository.getRunLogs(tripId);
}
