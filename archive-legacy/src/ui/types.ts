import type { AskResult } from '@core';

export interface ChatMessage {
  id: string;
  sender: 'user' | 'assistant';
  text: string;
  timestamp: number;
  result?: AskResult;
}

export type ActiveTab = 'chat' | 'facts' | 'queue';
