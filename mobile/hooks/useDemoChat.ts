import { useEffect, useRef, useState } from 'react';
import { demoChatResponder } from '../mocks/chatResponses';
import type { AIChatRequest, ChatMessage, ChatResponder } from '../types/chat';

interface Thread {
  messages: readonly ChatMessage[];
  failed?: AIChatRequest;
}

const emptyThread: Thread = { messages: [] };

export function useDemoChat(responder: ChatResponder = demoChatResponder) {
  const [threads, setThreads] = useState<Record<string, Thread>>({});
  const [pendingThread, setPendingThread] = useState<string | null>(null);
  const active = useRef<AbortController | null>(null);
  const sequence = useRef(0);

  useEffect(() => () => {
    active.current?.abort();
    active.current = null;
  }, []);

  function update(thread: string, change: (previous: Thread) => Thread) {
    setThreads(previous => ({ ...previous, [thread]: change(previous[thread] ?? emptyThread) }));
  }

  function respond(thread: string, request: AIChatRequest, userMessage?: ChatMessage) {
    if (active.current) return false;
    const operation = new AbortController();
    active.current = operation;
    setPendingThread(thread);
    update(thread, previous => ({ messages: userMessage ? [...previous.messages, userMessage] : previous.messages }));

    async function receive() {
      try {
        const response = await responder.respond(request, operation.signal);
        if (operation.signal.aborted) return;
        update(thread, previous => ({ messages: [...previous.messages, { ...response, role: 'assistant' }] }));
      } catch {
        if (!operation.signal.aborted) update(thread, previous => ({ ...previous, failed: request }));
      } finally {
        if (active.current === operation) {
          active.current = null;
          setPendingThread(null);
        }
      }
    }

    void receive();
    return true;
  }

  function send(thread: string, text: string, tripContext: AIChatRequest['tripContext']) {
    const question = text.trim();
    if (!question || active.current) return false;
    const id = `question-${++sequence.current}`;
    return respond(thread, { id, question, tripContext }, { id, role: 'user', content: question, timestamp: new Date().toISOString() });
  }

  return {
    getThread: (key: string): Thread => threads[key] ?? emptyThread,
    pendingThread,
    send,
    retry: (key: string, request: AIChatRequest) => respond(key, request),
  };
}
