import { Schema, type GenerationConfig } from 'firebase/ai';
import type { Fact } from './types';

export interface QAResponseSchema {
  verdict: 'answered' | 'needs_live' | 'not_in_docs';
  answer?: string;
  factId?: string;
  quote?: string;
}

export const QA_JSON_SCHEMA = Schema.object({
  properties: {
    verdict: Schema.enumString({ enum: ['answered', 'needs_live', 'not_in_docs'] }),
    answer: Schema.string(),
    factId: Schema.string(),
    quote: Schema.string()
  },
  optionalProperties: ['answer', 'factId', 'quote']
});

export const QA_GENERATION_CONFIG: GenerationConfig = {
  responseMimeType: 'application/json',
  responseSchema: QA_JSON_SCHEMA
};

export function buildQAPrompt(question: string, facts: Fact[], isRetry = false): string {
  const formattedFacts = facts
    .map(f => `FACT [${f.id}]: ${f.title}\n${f.text}`)
    .join('\n\n');

  const retryWarning = isRetry
    ? '\nWARNING: Your previous answer failed strict citation verification. Ensure your quote is 100% VERBATIM character-for-character from the chosen fact, and every single number/time in your answer is present in that quote.'
    : '';

  return `You are DeadZone Co-Pilot, an offline travel assistant. Answer the traveler's question ONLY from the verified facts provided below. Do NOT use any external knowledge.

PROVIDED FACTS:
${formattedFacts}
${retryWarning}

INSTRUCTIONS:
1. If the question cannot be answered from the provided facts, return:
   {"verdict": "not_in_docs"}
2. If the question asks for live, real-time info (e.g. current delays, weather right now, traffic), return:
   {"verdict": "needs_live"}
3. If answered, return:
   - "verdict": "answered"
   - "factId": the exact ID of the fact used (e.g. "ticket-bus-01")
   - "quote": an exact, VERBATIM excerpt copied word-for-word from that fact
   - "answer": concise answer. EVERY number, time, and date in "answer" MUST appear in your "quote".

Return ONLY raw JSON with no markdown backticks or commentary.

Question: ${question}`;
}

/**
 * Robust JSON parser handling both pure JSON and markdown-wrapped JSON code blocks
 */
export function parseQAResponse(rawText: string): QAResponseSchema {
  const cleaned = rawText
    .replace(/^```(?:json)?\s*/i, '')
    .replace(/\s*```$/, '')
    .trim();

  try {
    const parsed = JSON.parse(cleaned) as unknown;
    if (parsed && typeof parsed === 'object') {
      const obj = parsed as Record<string, unknown>;
      const verdict = (obj.verdict === 'answered' || obj.verdict === 'needs_live' || obj.verdict === 'not_in_docs')
        ? obj.verdict
        : 'not_in_docs';

      return {
        verdict,
        answer: typeof obj.answer === 'string' ? obj.answer.trim() : undefined,
        factId: typeof obj.factId === 'string' ? obj.factId.trim() : undefined,
        quote: typeof obj.quote === 'string' ? obj.quote.trim() : undefined
      };
    }
  } catch {
    // If JSON parsing fails, regex fallback
    const verdictMatch = cleaned.match(/"verdict"\s*:\s*"(answered|needs_live|not_in_docs)"/i);
    const answerMatch = cleaned.match(/"answer"\s*:\s*"([^"]+)"/i);
    const factIdMatch = cleaned.match(/"factId"\s*:\s*"([^"]+)"/i);
    const quoteMatch = cleaned.match(/"quote"\s*:\s*"([^"]+)"/i);

    if (verdictMatch) {
      return {
        verdict: verdictMatch[1].toLowerCase() as QAResponseSchema['verdict'],
        answer: answerMatch ? answerMatch[1] : undefined,
        factId: factIdMatch ? factIdMatch[1] : undefined,
        quote: quoteMatch ? quoteMatch[1] : undefined
      };
    }
  }

  return { verdict: 'not_in_docs' };
}
