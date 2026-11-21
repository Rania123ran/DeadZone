import { describe, it, expect, beforeEach } from 'vitest';
import {
  ask,
  setRepository,
  setInferenceEngine,
  setForcedExecutionMode,
  InMemoryRepository,
  FakeEngine,
  type Fact
} from '../src/core';
import { chunkFact, scoreChunks, retrieveTopFacts } from '../src/core/retrieval';
import { validateAnswer, extractNumbers } from '../src/core/guard';

const TEST_TRIP_ID = 'trip-manali-leh-test';

const SAMPLE_TEST_FACTS: Fact[] = [
  {
    id: 'ticket-bus-01',
    tripId: TEST_TRIP_ID,
    kind: 'ticket',
    title: 'HRTC Morning Bus to Keylong',
    text: 'Ticket #HRTC-88392. Departs Manali ISBT at 06:00 AM on June 12. Seat 14B. Arrival in Keylong expected around 11:30 AM via Atal Tunnel.',
    source: 'user',
    updatedAt: Date.now()
  },
  {
    id: 'hotel-keylong-02',
    tripId: TEST_TRIP_ID,
    kind: 'hotel',
    title: 'Hotel Dekyid Keylong Confirmation',
    text: 'Reservation #DK-9021 for 1 night. Check-in time is 14:00 (early luggage drop permitted from 10:00 AM). Check-out time is 10:00 AM. Breakfast included from 07:00 AM.',
    source: 'user',
    updatedAt: Date.now()
  },
  {
    id: 'pack-fuel-05',
    tripId: TEST_TRIP_ID,
    kind: 'pack',
    title: 'Critical Route Advisory: Fuel at Tandi',
    text: 'Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh. The distance to the next fuel pump is 365 km with zero filling stations in between.',
    source: 'cloud',
    updatedAt: Date.now()
  },
  {
    id: 'emergency-helpline-06',
    tripId: TEST_TRIP_ID,
    kind: 'emergency',
    title: 'Official Emergency Numbers & Medical Posts',
    text: 'National Emergency: 112. Himachal Disaster Management Authority: 1077. Army Medical Post with hyperbaric chamber available at Sarchu Military Transit Camp.',
    source: 'static',
    updatedAt: Date.now()
  }
];

describe('Phase 1: Retrieval, Router & Verbatim Guard', () => {
  let repo: InMemoryRepository;

  beforeEach(async () => {
    repo = new InMemoryRepository();
    await repo.saveFacts(SAMPLE_TEST_FACTS);
    setRepository(repo);
    setInferenceEngine(new FakeEngine());
    setForcedExecutionMode('fake');
  });

  describe('Retrieval Module', () => {
    it('chunks facts into readable sentence chunks under character limit', () => {
      const longFact: Fact = {
        id: 'long-fact',
        tripId: TEST_TRIP_ID,
        kind: 'pack',
        title: 'Long Itinerary Guide',
        text: 'Sentence one about the mountain pass. '.repeat(30),
        source: 'user',
        updatedAt: Date.now()
      };

      const chunks = chunkFact(longFact, 200);
      expect(chunks.length).toBeGreaterThan(1);
      for (const c of chunks) {
        expect(c.text.length).toBeLessThanOrEqual(250);
        expect(c.factId).toBe('long-fact');
      }
    });

    it('matches travel synonyms (petrol -> fuel pump)', () => {
      const allChunks = SAMPLE_TEST_FACTS.flatMap(f => chunkFact(f));
      const scored = scoreChunks(allChunks, 'where can I get petrol?');
      expect(scored.length).toBeGreaterThan(0);
      expect(scored[0].chunk.factId).toBe('pack-fuel-05');
    });

    it('retrieves top facts under token budget', () => {
      const results = retrieveTopFacts(SAMPLE_TEST_FACTS, 'what time is bus departure?');
      expect(results.length).toBeGreaterThan(0);
      expect(results[0].chunk.factId).toBe('ticket-bus-01');
    });
  });

  describe('Deterministic Router', () => {
    it('routes emergency keywords to static emergency card instantly', async () => {
      const res = await ask('What is the emergency helpline number for medical post?', TEST_TRIP_ID);
      expect(res.status).toBe('answered');
      expect(res.path).toBe('static');
      expect(res.answer).toContain('112');
    });

    it('routes live-info intent to offline queue', async () => {
      const res = await ask('Is Rohtang Pass open right now?', TEST_TRIP_ID);
      expect(res.status).toBe('queued');
      expect(res.path).toBe('retrieval-only');
      expect(res.queuedId).toBeDefined();

      const queue = await repo.getQueue(TEST_TRIP_ID);
      expect(queue.some(q => q.id === res.queuedId)).toBe(true);
    });

    it('returns not_in_docs when retrieval score is below threshold without calling model', async () => {
      const res = await ask('Where can I buy scuba diving gear?', TEST_TRIP_ID);
      expect(res.status).toBe('not_in_docs');
      expect(res.path).toBe('retrieval-only');
    });
  });

  describe('Verbatim Quote Guard', () => {
    it('extracts numbers and times accurately', () => {
      const numbers = extractNumbers('Departs Manali ISBT at 06:00 AM on June 12. Seat 14B.');
      expect(numbers).toContain('06:00');
      expect(numbers).toContain('12');
      expect(numbers).toContain('14');
    });

    it('validates a correct verbatim quote', () => {
      const fact = SAMPLE_TEST_FACTS[0];
      const answer = 'Departs Manali ISBT at 06:00 AM on June 12.';
      const quote = 'Departs Manali ISBT at 06:00 AM on June 12.';

      const result = validateAnswer(answer, fact.id, quote, [fact]);
      expect(result.isValid).toBe(true);
    });

    it('demonstrably blocks an invented quote not present in the fact', () => {
      const fact = SAMPLE_TEST_FACTS[0];
      const answer = 'Bus arrives at midnight.';
      const fakeQuote = 'Bus arrives at midnight sharp in the night.';

      const result = validateAnswer(answer, fact.id, fakeQuote, [fact]);
      expect(result.isValid).toBe(false);
      expect(result.error).toContain('Verbatim quote was not found');
    });

    it('demonstrably blocks an invented number or time not in the quote', () => {
      const fact = SAMPLE_TEST_FACTS[0];
      const quote = 'Departs Manali ISBT at 06:00 AM on June 12.';
      const hallucinatedAnswer = 'Departs at 06:00 AM but expected delay until 09:30 AM.';

      const result = validateAnswer(hallucinatedAnswer, fact.id, quote, [fact]);
      expect(result.isValid).toBe(false);
      expect(result.error).toContain('Hallucination guard: Number/time "09:30"');
    });
  });

  describe('End-to-End ask() Orchestration', () => {
    it('successfully answers valid travel question with verbatim citation', async () => {
      const res = await ask('What time does the morning bus leave?', TEST_TRIP_ID);
      expect(res.status).toBe('answered');
      expect(res.citation).toBeDefined();
      expect(res.citation?.factId).toBe('ticket-bus-01');
      expect(res.citation?.quote).toContain('06:00 AM');
    });

    it('demonstrably downgrades to not_in_docs when model invents numbers', async () => {
      // FakeEngine configured to inject invented numbers
      setInferenceEngine(new FakeEngine({ injectInventedNumber: true }));

      const res = await ask('What is the bus schedule?', TEST_TRIP_ID);
      // Because FakeEngine injects an invented number, Guard rejects and downgrades to not_in_docs
      expect(res.status).toBe('not_in_docs');

      const logs = await repo.getRunLogs(TEST_TRIP_ID);
      const lastLog = logs[logs.length - 1];
      expect(lastLog.guardDowngrade).toBe(true);
    });
  });
});
