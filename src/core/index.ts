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
  prepareDeviceModel
};

// Global default repository instance
let defaultRepository: Repository = new InMemoryRepository();

export function setRepository(repo: Repository): void {
  defaultRepository = repo;
}

export function getRepository(): Repository {
  return defaultRepository;
}

/**
 * Main Question-Answering entry point
 */
export async function ask(_question: string, _tripId: string): Promise<AskResult> {
  const start = performance.now();
  // Phase 0 placeholder: implemented in Phase 1 and 2
  const latencyMs = Math.round(performance.now() - start);
  return {
    status: 'not_in_docs',
    path: 'retrieval-only',
    latencyMs
  };
}

/**
 * Text extraction from PDF documents using pdfjs-dist (no AI)
 */
export async function extractPdfText(_pdfData: Uint8Array | ArrayBuffer): Promise<string> {
  // Implemented in Phase 4
  return '';
}

/**
 * Structured extraction of raw text into Facts
 */
export async function ingestText(
  _text: string,
  _tripId: string,
  _kind: Fact['kind'] = 'ticket'
): Promise<Fact[]> {
  // Implemented in Phase 4
  return [];
}

/**
 * Multimodal extraction of image tickets/vouchers into Facts
 */
export async function ingestImage(
  _imageBytes: Uint8Array,
  _mimeType: string,
  _tripId: string,
  _title: string
): Promise<Fact[]> {
  // Implemented in Phase 4
  return [];
}

/**
 * Builds a Dead-Zone Pack for a trip route via Cloud Gemini with grounding
 */
export async function buildPack(_tripId: string, _routeDescription: string): Promise<PackItem[]> {
  // Implemented in Phase 4
  return [];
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
export async function flushQueue(_tripId: string): Promise<BatchedCloudSyncResult> {
  // Implemented in Phase 3
  return {
    answers: [],
    itineraryPatches: [],
    alerts: [],
    bytesSent: 0,
    bytesReceived: 0
  };
}

/**
 * Retrieves audit run logs
 */
export async function getRunLogs(tripId?: string): Promise<RunLog[]> {
  return defaultRepository.getRunLogs(tripId);
}
