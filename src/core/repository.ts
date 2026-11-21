import type { Fact, QueuedQuestion, RunLog, Repository } from './types';
import { openDB, type IDBPDatabase } from 'idb';

export class InMemoryRepository implements Repository {
  private facts: Map<string, Fact> = new Map();
  private queue: Map<string, QueuedQuestion> = new Map();
  private runLogs: RunLog[] = [];

  async saveFact(fact: Fact): Promise<void> {
    this.facts.set(fact.id, { ...fact, updatedAt: fact.updatedAt || Date.now() });
  }

  async saveFacts(facts: Fact[]): Promise<void> {
    for (const fact of facts) {
      await this.saveFact(fact);
    }
  }

  async getFact(id: string): Promise<Fact | undefined> {
    return this.facts.get(id);
  }

  async getFactsByTrip(tripId: string): Promise<Fact[]> {
    return Array.from(this.facts.values()).filter((f) => f.tripId === tripId);
  }

  async deleteFact(id: string): Promise<void> {
    this.facts.delete(id);
  }

  async enqueueQuestion(item: QueuedQuestion): Promise<void> {
    this.queue.set(item.id, { ...item });
  }

  async getQueue(tripId?: string): Promise<QueuedQuestion[]> {
    const all = Array.from(this.queue.values());
    if (tripId) {
      return all.filter((q) => q.tripId === tripId);
    }
    return all;
  }

  async updateQueueItem(id: string, updates: Partial<QueuedQuestion>): Promise<void> {
    const existing = this.queue.get(id);
    if (existing) {
      this.queue.set(id, { ...existing, ...updates });
    }
  }

  async clearResolvedQueue(tripId?: string): Promise<void> {
    for (const [id, item] of this.queue.entries()) {
      if (item.status === 'resolved' && (!tripId || item.tripId === tripId)) {
        this.queue.delete(id);
      }
    }
  }

  async appendRunLog(log: RunLog): Promise<void> {
    this.runLogs.push({ ...log });
  }

  async getRunLogs(tripId?: string): Promise<RunLog[]> {
    if (tripId) {
      return this.runLogs.filter((l) => l.tripId === tripId);
    }
    return [...this.runLogs];
  }

  clear(): void {
    this.facts.clear();
    this.queue.clear();
    this.runLogs = [];
  }
}

const DB_NAME = 'deadzone_copilot_db';
const DB_VERSION = 1;

interface DeadzoneSchema {
  facts: {
    key: string;
    value: Fact;
    indexes: { 'by-trip': string };
  };
  queue: {
    key: string;
    value: QueuedQuestion;
    indexes: { 'by-trip': string; 'by-status': string };
  };
  logs: {
    key: string;
    value: RunLog;
    indexes: { 'by-trip': string; 'by-ts': number };
  };
}

export class IndexedDBRepository implements Repository {
  private dbPromise: Promise<IDBPDatabase<DeadzoneSchema>> | null = null;

  private getDB(): Promise<IDBPDatabase<DeadzoneSchema>> {
    if (!this.dbPromise) {
      this.dbPromise = openDB<DeadzoneSchema>(DB_NAME, DB_VERSION, {
        upgrade(db) {
          if (!db.objectStoreNames.contains('facts')) {
            const factStore = db.createObjectStore('facts', { keyPath: 'id' });
            factStore.createIndex('by-trip', 'tripId');
          }
          if (!db.objectStoreNames.contains('queue')) {
            const queueStore = db.createObjectStore('queue', { keyPath: 'id' });
            queueStore.createIndex('by-trip', 'tripId');
            queueStore.createIndex('by-status', 'status');
          }
          if (!db.objectStoreNames.contains('logs')) {
            const logStore = db.createObjectStore('logs', { keyPath: 'id' });
            logStore.createIndex('by-trip', 'tripId');
            logStore.createIndex('by-ts', 'ts');
          }
        }
      });
    }
    return this.dbPromise;
  }

  async saveFact(fact: Fact): Promise<void> {
    const db = await this.getDB();
    await db.put('facts', { ...fact, updatedAt: fact.updatedAt || Date.now() });
  }

  async saveFacts(facts: Fact[]): Promise<void> {
    const db = await this.getDB();
    const tx = db.transaction('facts', 'readwrite');
    for (const fact of facts) {
      await tx.store.put({ ...fact, updatedAt: Date.now() });
    }
    await tx.done;
  }

  async getFact(id: string): Promise<Fact | undefined> {
    const db = await this.getDB();
    return db.get('facts', id);
  }

  async getFactsByTrip(tripId: string): Promise<Fact[]> {
    const db = await this.getDB();
    return db.getAllFromIndex('facts', 'by-trip', tripId);
  }

  async deleteFact(id: string): Promise<void> {
    const db = await this.getDB();
    await db.delete('facts', id);
  }

  async enqueueQuestion(item: QueuedQuestion): Promise<void> {
    const db = await this.getDB();
    await db.put('queue', item);
  }

  async getQueue(tripId?: string): Promise<QueuedQuestion[]> {
    const db = await this.getDB();
    if (tripId) {
      return db.getAllFromIndex('queue', 'by-trip', tripId);
    }
    return db.getAll('queue');
  }

  async updateQueueItem(id: string, updates: Partial<QueuedQuestion>): Promise<void> {
    const db = await this.getDB();
    const existing = await db.get('queue', id);
    if (existing) {
      await db.put('queue', { ...existing, ...updates });
    }
  }

  async clearResolvedQueue(tripId?: string): Promise<void> {
    const db = await this.getDB();
    const tx = db.transaction('queue', 'readwrite');
    let cursor = await tx.store.openCursor();
    while (cursor) {
      const item = cursor.value;
      if (item.status === 'resolved' && (!tripId || item.tripId === tripId)) {
        await cursor.delete();
      }
      cursor = await cursor.continue();
    }
    await tx.done;
  }

  async appendRunLog(log: RunLog): Promise<void> {
    const db = await this.getDB();
    await db.put('logs', log);
  }

  async getRunLogs(tripId?: string): Promise<RunLog[]> {
    const db = await this.getDB();
    if (tripId) {
      return db.getAllFromIndex('logs', 'by-trip', tripId);
    }
    return db.getAll('logs');
  }
}
