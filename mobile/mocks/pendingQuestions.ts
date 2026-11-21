import type { PendingQuestion } from '../types/offline';
import { getDemoChatResponse } from './chatResponses';
import type { DemoTrip } from './trips';

export function resolvePendingDemo(item: PendingQuestion, trip?: DemoTrip): Pick<PendingQuestion, 'status' | 'demoAnswer' | 'failure'> {
  const response = getDemoChatResponse({
    id: item.id,
    question: item.question,
    tripContext: trip ? { trip, origin: trip.origin } : undefined,
  });
  return response.status === 'answered' && response.source
    ? { status: 'completed', demoAnswer: response.content, failure: undefined }
    : { status: 'failed', demoAnswer: undefined, failure: 'The demo trip has no information that can answer this question.' };
}

export function createDemoQueue(trips: readonly DemoTrip[]): PendingQuestion[] {
  const timestamp = (minutes: number) => new Date(Date.now() - minutes * 60_000).toISOString();
  const atlas = trips.find(trip => trip.id === 'demo-atlas');
  const porto = trips.find(trip => trip.id === 'demo-porto');
  const example: PendingQuestion = {
    id: 'demo-check-in', tripId: porto?.id, question: 'When is my hotel check-in?', createdAt: timestamp(85), status: 'queued',
  };

  return [
    { id: 'demo-next-step', tripId: atlas?.id, question: 'What is my next travel step?', createdAt: timestamp(8), status: 'queued' },
    { id: 'demo-departure', tripId: porto?.id, question: 'What time does my transport depart?', createdAt: timestamp(16), status: 'queued' },
    { id: 'demo-address', tripId: atlas?.id, question: 'Where is my accommodation?', createdAt: timestamp(44), status: 'failed', failure: 'This sample attempt failed. You can retry the local demo.' },
    { ...example, ...resolvePendingDemo(example, porto) },
  ];
}
