import type { RunLog, Repository, AskStatus, InferencePath } from './types';

export function createRunLog(params: {
  question: string;
  tripId: string;
  path: InferencePath;
  status: AskStatus;
  latencyMs: number;
  retrievedFactIds: string[];
  verdict?: 'answered' | 'needs_live' | 'not_in_docs' | 'error';
  guardDowngrade?: boolean;
  guardError?: string;
}): RunLog {
  return {
    id: 'log-' + Date.now() + '-' + Math.random().toString(36).slice(2, 7),
    ts: Date.now(),
    ...params
  };
}

export async function recordRunLog(repo: Repository, log: RunLog): Promise<void> {
  await repo.appendRunLog(log);
}

export async function fetchRunLogs(repo: Repository, tripId?: string): Promise<RunLog[]> {
  return repo.getRunLogs(tripId);
}
