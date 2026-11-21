import type { AIExecutionMode } from './chat';

export interface DemoExecutionRecord {
  mode: Extract<AIExecutionMode, 'on-device' | 'cloud'>;
  status: 'completed' | 'failed';
  durationMs?: number;
  error?: string;
}
