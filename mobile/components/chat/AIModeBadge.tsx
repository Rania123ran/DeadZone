import { StatusBadge } from '../ui/StatusBadge';
import type { AIExecutionMode } from '../../types/chat';

const labels: Record<AIExecutionMode, string> = {
  'on-device': 'On-device', cloud: 'Cloud', unknown: 'Unknown', demo: 'Demo',
};

export function AIModeBadge({ mode }: { mode: AIExecutionMode }) {
  return <StatusBadge label={labels[mode]} />;
}
