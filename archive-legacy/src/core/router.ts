import type { AskResult, Fact, Repository } from './types';
import { retrieveTopFacts, type ScoredChunk } from './retrieval';
import { loadConfig } from './config';

export type RouterDecision =
  | { type: 'static_emergency'; result: AskResult }
  | { type: 'queue_live_info'; result: AskResult; queuedId: string }
  | { type: 'not_in_docs'; result: AskResult }
  | { type: 'proceed_to_model'; retrievedChunks: ScoredChunk[] };

const EMERGENCY_REGEX = /\b(emergency|sos|police|ambulance|hospital|doctor|disaster|injured|medical\s+help|helpline|112|1077)\b/i;

const LIVE_INFO_REGEX = /\b(now|today|currently|delayed|delay|delays|open\s+now|live|traffic|price|current\s+price|petrol\s+price|road\s+condition|road\s+status|landslide\s+now|closed\s+today|weather\s+now|is\s+.+\s+open\s+right\s+now|is\s+.+\s+open\s+today)\b/i;

export async function routeQuestion(
  question: string,
  tripId: string,
  facts: Fact[],
  repo: Repository,
  startTime: number
): Promise<RouterDecision> {
  const config = loadConfig();
  const qTrim = question.trim();

  // 1. Emergency Intent -> Static Emergency Card
  if (EMERGENCY_REGEX.test(qTrim)) {
    const emergencyFact = facts.find(f => f.kind === 'emergency') ||
      facts.find(f => /emergency|helpline|police/i.test(f.title + ' ' + f.text));

    const latencyMs = Math.round(performance.now() - startTime);

    if (emergencyFact) {
      return {
        type: 'static_emergency',
        result: {
          status: 'answered',
          answer: emergencyFact.text,
          citation: {
            factId: emergencyFact.id,
            quote: emergencyFact.text.slice(0, 150)
          },
          path: 'static',
          latencyMs
        }
      };
    } else {
      // Official National Emergency Helpline
      return {
        type: 'static_emergency',
        result: {
          status: 'answered',
          answer: 'National Emergency Helpline: 112. Himachal Disaster Management Authority: 1077.',
          path: 'static',
          latencyMs
        }
      };
    }
  }

  // 2. Clear Live-Info Intent -> Offline Queue
  if (LIVE_INFO_REGEX.test(qTrim)) {
    const queueId = 'queue-' + Date.now() + '-' + Math.random().toString(36).slice(2, 7);
    await repo.enqueueQuestion({
      id: queueId,
      tripId,
      question: qTrim,
      createdAt: Date.now(),
      status: 'pending',
      attempts: 0
    });

    const latencyMs = Math.round(performance.now() - startTime);
    return {
      type: 'queue_live_info',
      queuedId: queueId,
      result: {
        status: 'queued',
        answer: 'This question requires live information (e.g. current conditions/delays). It has been added to your offline queue and will be synced upon reconnect.',
        path: 'retrieval-only',
        latencyMs,
        queuedId: queueId
      }
    };
  }

  // 3. Retrieval Scored Check
  const retrievedChunks = retrieveTopFacts(facts, qTrim);

  if (retrievedChunks.length === 0 || retrievedChunks[0].score < config.retrieval.minScoreThreshold) {
    const latencyMs = Math.round(performance.now() - startTime);
    return {
      type: 'not_in_docs',
      result: {
        status: 'not_in_docs',
        path: 'retrieval-only',
        latencyMs
      }
    };
  }

  // 4. Sufficient retrieval confidence -> proceed to model
  return {
    type: 'proceed_to_model',
    retrievedChunks
  };
}
