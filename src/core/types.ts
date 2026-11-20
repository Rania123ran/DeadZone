export type FactKind = 'ticket' | 'hotel' | 'transit' | 'pack' | 'emergency';
export type FactSource = 'user' | 'cloud' | 'static';

export type Fact = {
  id: string;
  tripId: string;
  kind: FactKind;
  title: string;
  text: string;
  source: FactSource;
  retrievedAt?: number;
  updatedAt: number;
};

export type AskStatus = 'answered' | 'queued' | 'not_in_docs' | 'error';
export type InferencePath = 'on-device' | 'cloud' | 'retrieval-only' | 'static';

export type Citation = {
  factId: string;
  quote: string;
};

export type AskResult = {
  status: AskStatus;
  answer?: string;
  citation?: Citation;
  path: InferencePath;
  latencyMs: number;
  queuedId?: string;
};

export type QueueItemStatus = 'pending' | 'flushing' | 'resolved' | 'failed';

export type QueuedQuestion = {
  id: string;
  tripId: string;
  question: string;
  createdAt: number;
  status: QueueItemStatus;
  attempts: number;
  lastAttemptAt?: number;
  answer?: string;
  error?: string;
};

export type ConnectivityState = 'offline' | 'weak' | 'online';

export type ProbeResult = {
  state: ConnectivityState;
  rttMs: number | null;
  timestamp: number;
};

export type RunLog = {
  id: string;
  ts: number;
  question: string;
  tripId: string;
  path: InferencePath;
  status: AskStatus;
  latencyMs: number;
  retrievedFactIds: string[];
  verdict?: 'answered' | 'needs_live' | 'not_in_docs' | 'error';
  guardDowngrade?: boolean;
  guardError?: string;
};

export type PackItem = {
  category: 'fuel' | 'atm' | 'medical' | 'permits' | 'weather' | 'checkpoints' | 'emergency';
  name: string;
  locationHint: string;
  kmFromStart?: number;
  notes: string;
  sourceUrl?: string;
  retrievedAt: number;
};

export type ItineraryPatch = {
  type: 'delay' | 'conflict' | 'plan_b';
  description: string;
  targetFactId?: string;
  patchFact?: Partial<Fact>;
};

export type BatchedCloudSyncResult = {
  answers: Array<{
    queueId: string;
    question: string;
    answer: string;
    grounded: boolean;
  }>;
  itineraryPatches: ItineraryPatch[];
  alerts: string[];
  bytesSent: number;
  bytesReceived: number;
};

export interface Repository {
  saveFact(fact: Fact): Promise<void>;
  saveFacts(facts: Fact[]): Promise<void>;
  getFact(id: string): Promise<Fact | undefined>;
  getFactsByTrip(tripId: string): Promise<Fact[]>;
  deleteFact(id: string): Promise<void>;

  enqueueQuestion(item: QueuedQuestion): Promise<void>;
  getQueue(tripId?: string): Promise<QueuedQuestion[]>;
  updateQueueItem(id: string, updates: Partial<QueuedQuestion>): Promise<void>;
  clearResolvedQueue(tripId?: string): Promise<void>;

  appendRunLog(log: RunLog): Promise<void>;
  getRunLogs(tripId?: string): Promise<RunLog[]>;
}

export type ExecutionEngineMode = 'auto' | 'nano_only' | 'cloud_only' | 'fake';
