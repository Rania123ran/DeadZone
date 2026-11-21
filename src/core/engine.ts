import type { Fact } from './types';
import {
  createQAModel,
  createNanoOnlyModel,
  createCloudOnlyModel,
  resolveInferenceSource
} from './firebase';
import { getForcedExecutionMode } from './capabilities';
import { buildQAPrompt, QA_GENERATION_CONFIG } from './qa';
import { tokenize, expandQueryTokens } from './retrieval';

export interface InferenceEngine {
  generateQA(
    question: string,
    facts: Fact[],
    isRetry?: boolean
  ): Promise<{
    rawText: string;
    source: 'on-device' | 'cloud';
  }>;
}

/**
 * Real Hybrid Engine using Firebase AI Logic
 */
export class FirebaseHybridEngine implements InferenceEngine {
  async generateQA(
    question: string,
    facts: Fact[],
    isRetry = false
  ): Promise<{ rawText: string; source: 'on-device' | 'cloud' }> {
    const forcedMode = getForcedExecutionMode();
    const prompt = buildQAPrompt(question, facts, isRetry);

    let model;
    if (forcedMode === 'nano_only') {
      model = createNanoOnlyModel({ generationConfig: QA_GENERATION_CONFIG });
    } else if (forcedMode === 'cloud_only') {
      model = createCloudOnlyModel({ generationConfig: QA_GENERATION_CONFIG });
    } else {
      model = createQAModel({ generationConfig: QA_GENERATION_CONFIG });
    }

    const res = await model.generateContent(prompt);
    const source = resolveInferenceSource(res);
    const rawText = res.response.text();

    return { rawText, source };
  }
}

export interface FakeEngineConfig {
  injectInventedNumber?: boolean;
  injectInvalidFactId?: boolean;
  injectFakeQuote?: boolean;
  forceVerdict?: 'answered' | 'needs_live' | 'not_in_docs';
  simulatedPath?: 'on-device' | 'cloud';
}

/**
 * Deterministic Fake Engine strictly named FakeEngine (Hard Rule 4)
 * For unit tests and fallback verification
 */
export class FakeEngine implements InferenceEngine {
  constructor(public config: FakeEngineConfig = {}) {}

  async generateQA(
    question: string,
    facts: Fact[],
    _isRetry = false
  ): Promise<{ rawText: string; source: 'on-device' | 'cloud' }> {
    const source = this.config.simulatedPath || 'on-device';

    if (this.config.forceVerdict) {
      return {
        rawText: JSON.stringify({ verdict: this.config.forceVerdict }),
        source
      };
    }

    if (facts.length === 0) {
      return {
        rawText: JSON.stringify({ verdict: 'not_in_docs' }),
        source
      };
    }

    const qLower = question.toLowerCase();
    const matchedFact = facts.find(f => {
      const text = (f.title + ' ' + f.text).toLowerCase();
      if (qLower.includes('bus') && text.includes('bus')) return true;
      if (qLower.includes('petrol') || qLower.includes('fuel')) return text.includes('fuel') || text.includes('pump');
      if (qLower.includes('hotel') || qLower.includes('check-in')) return text.includes('hotel') || text.includes('check-in');
      if (qLower.includes('bike') || qLower.includes('deposit')) return text.includes('bike') || text.includes('deposit');
      if (qLower.includes('permit')) return text.includes('permit');
      return false;
    }) || facts[0];

    // Pick sentence from matched fact that best aligns with query tokens + synonyms
    const sentences = (matchedFact.text.match(/[^.!?]+[.!?]+/g) || [matchedFact.text]).map(s => s.trim());
    const expandedTokens = expandQueryTokens(tokenize(question));
    const scoredSentences = sentences.map((s, idx) => {
      const sTokens = tokenize(s);
      let matchCount = sTokens.filter(st => expandedTokens.includes(st)).length;
      if (/\b(time|when|at|hour)\b/i.test(question) && /\d+:\d+/.test(s)) matchCount += 3;
      if (/\b(where|location|station|pump)\b/i.test(question) && /\b(at|in|near|km|pump)\b/i.test(s)) matchCount += 2;
      return { sentence: s, score: matchCount, idx };
    });
    scoredSentences.sort((a, b) => b.score - a.score);
    const quote = scoredSentences[0].score > 0 ? scoredSentences[0].sentence : (sentences[1] || sentences[0]);

    if (this.config.injectInvalidFactId) {
      return {
        rawText: JSON.stringify({
          verdict: 'answered',
          factId: 'non-existent-fact-999',
          quote,
          answer: quote
        }),
        source
      };
    }

    if (this.config.injectFakeQuote) {
      return {
        rawText: JSON.stringify({
          verdict: 'answered',
          factId: matchedFact.id,
          quote: 'This sentence was completely hallucinated by model.',
          answer: 'Hallucinated response.'
        }),
        source
      };
    }

    if (this.config.injectInventedNumber) {
      // Intentionally insert an invented time/number not in the quote to test guard detection
      return {
        rawText: JSON.stringify({
          verdict: 'answered',
          factId: matchedFact.id,
          quote,
          answer: `${quote} Invented time is 09:45 PM with extra cost 9999.`
        }),
        source
      };
    }

    return {
      rawText: JSON.stringify({
        verdict: 'answered',
        factId: matchedFact.id,
        quote,
        answer: quote
      }),
      source
    };
  }
}
