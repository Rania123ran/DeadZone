import { createContext, useContext, useEffect, useRef, useState, type PropsWithChildren } from 'react';
import { createDemoQueue, resolvePendingDemo } from '../mocks/pendingQuestions';
import type { PendingQuestion } from '../types/offline';
import { useTrips } from './useTrips';

interface QueueContext {
  questions: readonly PendingQuestion[];
  remove: (id: string) => void;
  retryDemo: (id: string) => void;
}

const PendingContext = createContext<QueueContext | null>(null);

export function PendingQuestionsProvider({ children }: PropsWithChildren) {
  const { trips } = useTrips();
  const [questions, setQuestions] = useState(() => createDemoQueue(trips));
  const timers = useRef(new Map<string, ReturnType<typeof setTimeout>>());

  useEffect(() => {
    const activeTimers = timers.current;
    return () => {
      activeTimers.forEach(timer => clearTimeout(timer));
      activeTimers.clear();
    };
  }, []);

  function remove(id: string) {
    const timer = timers.current.get(id);
    if (timer !== undefined) clearTimeout(timer);
    timers.current.delete(id);
    setQuestions(previous => previous.filter(item => item.id !== id));
  }

  function retryDemo(id: string) {
    const question = questions.find(item => item.id === id && item.status === 'failed');
    if (!question || timers.current.has(id)) return;
    const trip = trips.find(item => item.id === question.tripId);
    setQuestions(previous => previous.map(item => item.id === id
      ? { ...item, status: 'processing', failure: undefined }
      : item));
    timers.current.set(id, setTimeout(() => {
      timers.current.delete(id);
      let result: ReturnType<typeof resolvePendingDemo>;
      try {
        result = resolvePendingDemo(question, trip);
      } catch {
        result = { status: 'failed', failure: 'The local demo could not finish. You can retry.' };
      }
      setQuestions(previous => previous.map(item => item.id === id && item.status === 'processing' ? { ...item, ...result } : item));
    }, 850));
  }

  return <PendingContext.Provider value={{ questions, remove, retryDemo }}>{children}</PendingContext.Provider>;
}

export function usePendingQuestions() {
  const value = useContext(PendingContext);
  if (!value) throw new Error('usePendingQuestions must be used within PendingQuestionsProvider');
  return value;
}
