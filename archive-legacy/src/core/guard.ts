import type { Fact } from './types';

export interface GuardResult {
  isValid: boolean;
  error?: string;
  normalizedQuote?: string;
}

export function normalizeWhitespaceAndCase(str: string): string {
  return str.toLowerCase().replace(/\s+/g, ' ').trim();
}

/**
 * Extracts numbers and numerical quantities (integers, decimals, times, distances)
 */
export function extractNumbers(text: string): string[] {
  // Matches times (e.g. 06:00, 11:30), currencies, digits, percentages
  const matches = text.match(/\d+(?:[.:]\d+)?/g);
  return matches ? matches.map(m => m.trim()) : [];
}

/**
 * Strict Guard Validation:
 * 1. factId must be among retrieved facts.
 * 2. quote must appear (whitespace/case-normalized) in that fact.
 * 3. Every number/time in the answer must appear in the quote.
 */
export function validateAnswer(
  answer: string,
  factId: string | undefined,
  quote: string | undefined,
  retrievedFacts: Fact[]
): GuardResult {
  if (!factId || !quote || !answer) {
    return {
      isValid: false,
      error: 'Missing factId, quote, or answer from model response.'
    };
  }

  // Check 1: factId must be among retrieved facts
  const targetFact = retrievedFacts.find(f => f.id === factId);
  if (!targetFact) {
    return {
      isValid: false,
      error: `Quoted factId "${factId}" is not among retrieved facts.`
    };
  }

  // Check 2: quote must appear in target fact (case & whitespace normalized)
  const normFact = normalizeWhitespaceAndCase(targetFact.title + ' ' + targetFact.text);
  const normQuote = normalizeWhitespaceAndCase(quote);

  if (normQuote.length < 5) {
    return {
      isValid: false,
      error: 'Citation quote is too short to be verifiable.'
    };
  }

  if (!normFact.includes(normQuote)) {
    return {
      isValid: false,
      error: `Verbatim quote was not found in fact "${targetFact.title}".`
    };
  }

  // Check 3: Every number/time in the answer must appear in the quote
  const answerNumbers = extractNumbers(answer);
  const quoteNumbers = new Set(extractNumbers(quote));

  for (const num of answerNumbers) {
    if (!quoteNumbers.has(num)) {
      return {
        isValid: false,
        error: `Hallucination guard: Number/time "${num}" in answer is not supported by the verbatim quote.`
      };
    }
  }

  return {
    isValid: true,
    normalizedQuote: quote.trim()
  };
}
