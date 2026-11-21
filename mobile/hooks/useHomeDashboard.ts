import { useEffect, useState } from 'react';
import type { HomeDashboardData, HomeDashboardProvider } from '../types/travel';

type DashboardState =
  | { status: 'loading' }
  | { status: 'ready'; data: HomeDashboardData }
  | { status: 'error' };

export function useHomeDashboard(provider: HomeDashboardProvider) {
  const [state, setState] = useState<DashboardState>({ status: 'loading' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let current = true;

    async function load() {
      try {
        const data = await provider.load();
        if (current) setState({ status: 'ready', data });
      } catch {
        if (current) setState({ status: 'error' });
      }
    }

    void load();
    return () => { current = false; };
  }, [provider, attempt]);

  function retry() {
    setState({ status: 'loading' });
    setAttempt(previous => previous + 1);
  }

  return { state, retry };
}
