import type { Trip } from './travel';

export type AIExecutionMode = 'on-device' | 'cloud' | 'unknown' | 'demo';

export interface ResponseSource {
  type: string;
  title: string;
  tripName?: string;
  label?: string;
}

export interface AIChatRequest {
  id: string;
  question: string;
  tripContext?: { trip: Trip; origin: 'sample' | 'session' };
}

export interface AIChatResponse {
  id: string;
  content: string;
  mode: AIExecutionMode;
  status: 'answered' | 'unsupported' | 'unavailable';
  timestamp: string;
  source?: ResponseSource;
}

export interface ChatResponder {
  respond: (request: AIChatRequest, signal: AbortSignal) => Promise<AIChatResponse>;
}

export type ChatMessage =
  | { role: 'user'; id: string; content: string; timestamp: string }
  | ({ role: 'assistant' } & AIChatResponse);
