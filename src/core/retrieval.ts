import type { Fact } from './types';
import { loadConfig } from './config';

export interface FactChunk {
  chunkId: string;
  factId: string;
  tripId: string;
  kind: Fact['kind'];
  title: string;
  text: string;
  source: Fact['source'];
}

export interface ScoredChunk {
  chunk: FactChunk;
  score: number;
  matchedTerms: string[];
}

const STOPWORDS = new Set([
  'a', 'about', 'above', 'after', 'again', 'against', 'all', 'am', 'an', 'and', 'any', 'are', 'aren',
  'as', 'at', 'be', 'because', 'been', 'before', 'being', 'below', 'between', 'both', 'but', 'by',
  'can', 'could', 'did', 'do', 'does', 'doing', 'down', 'during', 'each', 'few', 'for', 'from',
  'further', 'had', 'has', 'have', 'having', 'he', 'her', 'here', 'hers', 'herself', 'him', 'himself',
  'his', 'how', 'i', 'if', 'in', 'into', 'is', 'it', 'its', 'itself', 'just', 'me', 'more', 'most',
  'my', 'myself', 'no', 'nor', 'not', 'now', 'of', 'off', 'on', 'once', 'only', 'or', 'other',
  'our', 'ours', 'ourselves', 'out', 'over', 'own', 'same', 'she', 'should', 'so', 'some', 'such',
  'than', 'that', 'the', 'their', 'theirs', 'them', 'themselves', 'then', 'there', 'these', 'they',
  'this', 'those', 'through', 'to', 'too', 'under', 'until', 'up', 'very', 'was', 'we', 'were',
  'what', 'when', 'where', 'which', 'while', 'who', 'whom', 'why', 'with', 'would', 'you', 'your'
]);

const SYNONYM_GROUPS: string[][] = [
  ['fuel', 'petrol', 'diesel', 'pump', 'gas', 'refuel', 'gasoline', 'oil', 'tank'],
  ['hotel', 'stay', 'checkin', 'check-in', 'checkout', 'check-out', 'room', 'booking', 'reservation', 'lodge', 'camp', 'homestay'],
  ['atm', 'cash', 'money', 'currency', 'bank', 'withdraw', 'notes'],
  ['bus', 'transit', 'transport', 'ticket', 'departure', 'depart', 'arrival', 'arrive', 'seat', 'timing', 'schedule', 'hrtc'],
  ['bike', 'motorcycle', 'rental', 'rent', 'deposit', 'himalayan', 'enfield', 'scooter', 'vehicle'],
  ['permit', 'pass', 'ilp', 'innerline', 'inner-line', 'checkpoint', 'rohtang', 'sarchu', 'koksar', 'barrier'],
  ['medical', 'doctor', 'altitude', 'ams', 'hospital', 'oxygen', 'clinic', 'emergency', 'chamber', 'medic', 'sick', 'health']
];

const SYNONYM_LOOKUP: Map<string, string[]> = new Map();
for (const group of SYNONYM_GROUPS) {
  for (const term of group) {
    SYNONYM_LOOKUP.set(term, group.filter(t => t !== term));
  }
}

/**
 * Light English stemmer (removing common suffixes)
 */
export function stem(word: string): string {
  let w = word.toLowerCase();
  if (w.endsWith('ing') && w.length > 5) return w.slice(0, -3);
  if (w.endsWith('ies') && w.length > 4) return w.slice(0, -3) + 'y';
  if (w.endsWith('ed') && w.length > 4) return w.slice(0, -2);
  if (w.endsWith('es') && w.length > 4) return w.slice(0, -2);
  if (w.endsWith('s') && !w.endsWith('ss') && w.length > 3) return w.slice(0, -1);
  return w;
}

export function tokenize(text: string): string[] {
  return text
    .toLowerCase()
    .replace(/[^a-z0-9\s-]/g, ' ')
    .split(/\s+/)
    .filter(t => t.length > 1 && !STOPWORDS.has(t))
    .map(t => stem(t));
}

/**
 * Expands query tokens using the travel synonyms map
 */
export function expandQueryTokens(tokens: string[]): string[] {
  const expanded = new Set<string>(tokens);
  for (const token of tokens) {
    const synonyms = SYNONYM_LOOKUP.get(token);
    if (synonyms) {
      for (const syn of synonyms) {
        expanded.add(stem(syn));
      }
    }
  }
  return Array.from(expanded);
}

/**
 * Chunks a single fact into segments of roughly maxChunkChars (~600 chars)
 */
export function chunkFact(fact: Fact, maxChars = 600): FactChunk[] {
  const text = fact.text.trim();
  if (text.length <= maxChars) {
    return [{
      chunkId: `${fact.id}-c0`,
      factId: fact.id,
      tripId: fact.tripId,
      kind: fact.kind,
      title: fact.title,
      text,
      source: fact.source
    }];
  }

  // Sentence-aware splitting
  const sentences = text.match(/[^.!?]+[.!?]+|\S+/g) || [text];
  const chunks: FactChunk[] = [];
  let currentChunk = '';
  let chunkIdx = 0;

  for (const sentence of sentences) {
    if ((currentChunk + ' ' + sentence).trim().length > maxChars && currentChunk.length > 0) {
      chunks.push({
        chunkId: `${fact.id}-c${chunkIdx++}`,
        factId: fact.id,
        tripId: fact.tripId,
        kind: fact.kind,
        title: fact.title,
        text: currentChunk.trim(),
        source: fact.source
      });
      currentChunk = sentence;
    } else {
      currentChunk = (currentChunk + ' ' + sentence).trim();
    }
  }

  if (currentChunk.trim().length > 0) {
    chunks.push({
      chunkId: `${fact.id}-c${chunkIdx}`,
      factId: fact.id,
      tripId: fact.tripId,
      kind: fact.kind,
      title: fact.title,
      text: currentChunk.trim(),
      source: fact.source
    });
  }

  return chunks;
}

/**
 * BM25-style scorer across fact chunks
 */
export function scoreChunks(chunks: FactChunk[], query: string, titleBoost = 1.5): ScoredChunk[] {
  const rawTokens = tokenize(query);
  const queryTokens = expandQueryTokens(rawTokens);

  if (queryTokens.length === 0 || chunks.length === 0) {
    return [];
  }

  // Document lengths & frequencies
  const docTokensList = chunks.map(c => ({
    bodyTokens: tokenize(c.text),
    titleTokens: tokenize(c.title)
  }));

  const totalDocs = chunks.length;
  const avgDocLen = docTokensList.reduce((acc, d) => acc + d.bodyTokens.length + d.titleTokens.length, 0) / (totalDocs || 1);

  // Document frequency per query term
  const dfMap = new Map<string, number>();
  for (const qTerm of queryTokens) {
    let count = 0;
    for (const d of docTokensList) {
      if (d.bodyTokens.includes(qTerm) || d.titleTokens.includes(qTerm)) {
        count++;
      }
    }
    dfMap.set(qTerm, count);
  }

  const k1 = 1.2;
  const b = 0.75;

  const scored: ScoredChunk[] = [];

  for (let i = 0; i < chunks.length; i++) {
    const chunk = chunks[i];
    const { bodyTokens, titleTokens } = docTokensList[i];
    const docLen = bodyTokens.length + titleTokens.length;

    let score = 0;
    const matched: string[] = [];

    for (const qTerm of queryTokens) {
      const df = dfMap.get(qTerm) || 0;
      if (df === 0) continue;

      // Inverse Document Frequency
      const idf = Math.log(1 + (totalDocs - df + 0.5) / (df + 0.5));

      // Term frequencies with title boost
      const bodyTf = bodyTokens.filter(t => t === qTerm).length;
      const titleTf = titleTokens.filter(t => t === qTerm).length;
      const effectiveTf = bodyTf + titleTf * titleBoost;

      if (effectiveTf > 0) {
        matched.push(qTerm);
        const tfComponent = (effectiveTf * (k1 + 1)) / (effectiveTf + k1 * (1 - b + b * (docLen / (avgDocLen || 1))));
        score += idf * tfComponent;
      }
    }

    if (score > 0) {
      scored.push({
        chunk,
        score,
        matchedTerms: matched
      });
    }
  }

  return scored.sort((a, b) => b.score - a.score);
}

/**
 * Top-k retrieval under a token budget (~3500 tokens, ~4 chars/token)
 */
export function retrieveTopFacts(
  facts: Fact[],
  query: string,
  options?: {
    topK?: number;
    tokenBudget?: number;
    titleBoost?: number;
    minScoreThreshold?: number;
  }
): ScoredChunk[] {
  const config = loadConfig();
  const topK = options?.topK ?? config.retrieval.topK;
  const tokenBudget = options?.tokenBudget ?? config.retrieval.tokenBudget;
  const titleBoost = options?.titleBoost ?? config.retrieval.titleBoost;
  const minScore = options?.minScoreThreshold ?? config.retrieval.minScoreThreshold;

  const allChunks: FactChunk[] = [];
  for (const f of facts) {
    allChunks.push(...chunkFact(f, config.retrieval.maxChunkChars));
  }

  const scored = scoreChunks(allChunks, query, titleBoost);
  const filtered = scored.filter(s => s.score >= minScore);

  // Select top-k within token budget
  const selected: ScoredChunk[] = [];
  let estimatedTokens = 0;

  for (const item of filtered) {
    if (selected.length >= topK) break;
    const itemTokens = Math.ceil((item.chunk.title.length + item.chunk.text.length) / 4);
    if (estimatedTokens + itemTokens > tokenBudget && selected.length > 0) {
      break;
    }
    selected.push(item);
    estimatedTokens += itemTokens;
  }

  return selected;
}
