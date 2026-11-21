import type { DemoExecutionRecord } from '../types/diagnostics';

// The local demo chat does not execute models and contributes no inference records.
export const demoExecutionRecords: readonly DemoExecutionRecord[] = [];

export function summarizeDemoExecutions(records: readonly DemoExecutionRecord[]) {
  const durations = records.flatMap(record => record.durationMs !== undefined && Number.isFinite(record.durationMs) && record.durationMs >= 0 ? [record.durationMs] : []);
  return {
    total: records.length,
    onDevice: records.filter(record => record.mode === 'on-device').length,
    cloud: records.filter(record => record.mode === 'cloud').length,
    failed: records.filter(record => record.status === 'failed').length,
    averageMs: durations.length ? Math.round(durations.reduce((sum, duration) => sum + duration, 0) / durations.length) : undefined,
    last: records.at(-1),
    lastError: records.findLast(record => record.status === 'failed' && record.error)?.error,
  };
}
