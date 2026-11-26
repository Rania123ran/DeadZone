import { describe, it, expect } from 'vitest';
import {
  loadConfig,
  initFirebase,
  createQAModel,
  createNanoOnlyModel,
  createCloudOnlyModel,
  getSystemCapabilities,
  InMemoryRepository,
  type Fact
} from '../src/core';

describe('Phase 0: Scaffold & Core Verification', () => {
  it('loads configuration with cloud model name', () => {
    const config = loadConfig();
    expect(config.firebase.apiKey).toBeDefined();
    expect(config.models.cloudModelName).toBe('gemini-2.5-flash');
    expect(config.probe.pingUrl).toBe('/ping.txt');
  });

  it('initializes Firebase and instantiates model factories', () => {
    const { app, ai } = initFirebase();
    expect(app).toBeDefined();
    expect(ai).toBeDefined();

    const qaModel = createQAModel();
    expect(qaModel).toBeDefined();

    const nanoModel = createNanoOnlyModel();
    expect(nanoModel).toBeDefined();

    const cloudModel = createCloudOnlyModel();
    expect(cloudModel).toBeDefined();
  });

  it('checks system capabilities gracefully in non-browser test environment', async () => {
    const caps = await getSystemCapabilities();
    expect(caps).toBeDefined();
    expect(typeof caps.isChromeDesktop).toBe('boolean');
    expect(typeof caps.isOnline).toBe('boolean');
  });

  it('supports in-memory repository fact storage', async () => {
    const repo = new InMemoryRepository();
    const fact: Fact = {
      id: 'fact-1',
      tripId: 'manali-leh-2026',
      kind: 'ticket',
      title: 'Bus Ticket',
      text: 'Departs Manali at 06:00 AM',
      source: 'user',
      updatedAt: Date.now()
    };

    await repo.saveFact(fact);
    const retrieved = await repo.getFact('fact-1');
    expect(retrieved).toEqual(fact);

    const tripFacts = await repo.getFactsByTrip('manali-leh-2026');
    expect(tripFacts).toHaveLength(1);
    expect(tripFacts[0].title).toBe('Bus Ticket');
  });
});
