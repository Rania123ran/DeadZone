import type { ConnectionStatus } from './travel';

export type DemoConnection = Extract<ConnectionStatus, 'online' | 'offline' | 'limited' | 'checking' | 'unknown'>;
export type OfflineCheckStatus = 'ready' | 'missing' | 'not-checked' | 'unavailable';
export type PendingQuestionStatus = 'queued' | 'processing' | 'completed' | 'failed';

export interface PendingQuestion {
  id: string;
  tripId?: string;
  question: string;
  createdAt: string;
  status: PendingQuestionStatus;
  demoAnswer?: string;
  failure?: string;
}
