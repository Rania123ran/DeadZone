import {
  ask,
  getQueue,
  flushQueue,
  probeConnectivity,
  onConnectivityChange,
  getRepository,
  type Fact,
  type ConnectivityState,
  type QueuedQuestion
} from '@core';
import { SAMPLE_FACTS, SAMPLE_TRIP_ID } from './sample-data';
import type { ChatMessage, ActiveTab } from './types';

export class DeadZoneUIApp {
  private container: HTMLElement;
  private currentTripId: string = SAMPLE_TRIP_ID;
  private activeTab: ActiveTab = 'chat';
  private connectivity: ConnectivityState = 'online';
  private messages: ChatMessage[] = [];
  private queuedQuestions: QueuedQuestion[] = [];
  private facts: Fact[] = [];
  private isAsking: boolean = false;
  private unsubscribeConnectivity?: () => void;

  constructor(container: HTMLElement) {
    this.container = container;
  }

  async init(): Promise<void> {
    // Initial probe
    const probe = await probeConnectivity();
    this.connectivity = probe.state;

    // Listen for connectivity changes
    this.unsubscribeConnectivity = onConnectivityChange((state) => {
      this.connectivity = state;
      void this.refreshQueue();
      this.render();
    });

    // Check if facts exist in repository; if not, load sample facts
    const repo = getRepository();
    const existing = await repo.getFactsByTrip(this.currentTripId);
    if (existing.length === 0) {
      await repo.saveFacts(SAMPLE_FACTS);
      this.facts = SAMPLE_FACTS;
    } else {
      this.facts = existing;
    }

    // Add initial welcome assistant message
    this.messages.push({
      id: 'welcome-msg',
      sender: 'assistant',
      text: 'Hello traveler! I am your DeadZone Co-Pilot. I run on-device Gemini Nano when you have zero signal, answering questions with verbatim citations from your saved itinerary documents.',
      timestamp: Date.now()
    });

    await this.refreshQueue();
    this.render();
  }

  destroy(): void {
    if (this.unsubscribeConnectivity) {
      this.unsubscribeConnectivity();
    }
  }

  private async refreshQueue(): Promise<void> {
    this.queuedQuestions = await getQueue(this.currentTripId);
  }

  private async refreshFacts(): Promise<void> {
    const repo = getRepository();
    this.facts = await repo.getFactsByTrip(this.currentTripId);
  }

  private async handleAsk(questionText: string): Promise<void> {
    const text = questionText.trim();
    if (!text || this.isAsking) return;

    this.isAsking = true;
    const userMsgId = 'msg-' + Date.now();
    this.messages.push({
      id: userMsgId,
      sender: 'user',
      text,
      timestamp: Date.now()
    });
    this.render();

    try {
      const result = await ask(text, this.currentTripId);
      const assistantMsgId = 'msg-ans-' + Date.now();
      let responseText = result.answer || '';

      if (result.status === 'not_in_docs') {
        responseText = 'This information was not found in your saved trip documents.';
      } else if (result.status === 'queued') {
        responseText = 'This question requires live information (e.g. road/weather conditions). It has been added to your offline queue and will sync automatically upon reconnecting.';
      } else if (result.status === 'error') {
        responseText = 'An error occurred while processing your question.';
      }

      this.messages.push({
        id: assistantMsgId,
        sender: 'assistant',
        text: responseText,
        timestamp: Date.now(),
        result
      });

      await this.refreshQueue();
    } catch (err: unknown) {
      const errMsg = err instanceof Error ? err.message : String(err);
      this.messages.push({
        id: 'msg-err-' + Date.now(),
        sender: 'assistant',
        text: `Error: ${errMsg}`,
        timestamp: Date.now()
      });
    } finally {
      this.isAsking = false;
      this.render();
    }
  }

  private async handleFlush(): Promise<void> {
    const btn = document.getElementById('btn-manual-sync') as HTMLButtonElement | null;
    if (btn) btn.disabled = true;

    try {
      const res = await flushQueue(this.currentTripId);
      alert(`Sync Complete!\n- Answers received: ${res.answers.length}\n- Patches applied: ${res.itineraryPatches.length}`);
      await this.refreshQueue();
      await this.refreshFacts();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : String(err);
      alert(`Sync error: ${msg}`);
    } finally {
      this.render();
    }
  }

  private async handleResetSampleFacts(): Promise<void> {
    const repo = getRepository();
    await repo.saveFacts(SAMPLE_FACTS);
    await this.refreshFacts();
    alert('Sample Manali &rarr; Leh travel facts reloaded!');
    this.render();
  }

  render(): void {
    const connColor = this.connectivity === 'online' ? '#22c55e' : (this.connectivity === 'weak' ? '#eab308' : '#ef4444');
    const connLabel = this.connectivity.toUpperCase();
    const pendingCount = this.queuedQuestions.filter(q => q.status === 'pending').length;

    this.container.innerHTML = `
      <div style="display: flex; flex-direction: column; gap: 16px;">
        <!-- Top Status Bar -->
        <div style="display: flex; justify-content: space-between; align-items: center; background: #1e293b; padding: 12px 16px; border-radius: 8px; border: 1px solid #334155;">
          <div style="display: flex; align-items: center; gap: 10px;">
            <div style="font-weight: 600; font-size: 1rem; color: #38bdf8;">🏔️ DeadZone Co-Pilot UI</div>
            <span style="font-size: 0.8rem; background: #0f172a; padding: 2px 8px; border-radius: 4px; border: 1px solid #334155; color: #94a3b8;">Trip: ${this.currentTripId}</span>
          </div>
          <div style="display: flex; align-items: center; gap: 12px;">
            <div style="font-size: 0.85rem; display: flex; align-items: center; gap: 6px;">
              <span style="display: inline-block; width: 10px; height: 10px; border-radius: 50%; background: ${connColor};"></span>
              <strong style="color: ${connColor};">${connLabel}</strong>
            </div>
            <button id="ui-tab-queue-badge" style="font-size: 0.75rem; padding: 4px 8px; border-radius: 6px; background: ${pendingCount > 0 ? '#f59e0b' : '#334155'}; color: #0f172a; font-weight: bold; cursor: pointer; border: none;">
              ${pendingCount} Queued
            </button>
          </div>
        </div>

        <!-- Navigation Tabs -->
        <div style="display: flex; gap: 8px; border-bottom: 1px solid #334155; padding-bottom: 8px;">
          <button id="tab-btn-chat" style="padding: 8px 16px; border-radius: 6px; font-weight: 600; cursor: pointer; border: none; background: ${this.activeTab === 'chat' ? '#38bdf8' : '#334155'}; color: ${this.activeTab === 'chat' ? '#0f172a' : '#f8fafc'};">
            💬 Travel Q&A
          </button>
          <button id="tab-btn-facts" style="padding: 8px 16px; border-radius: 6px; font-weight: 600; cursor: pointer; border: none; background: ${this.activeTab === 'facts' ? '#38bdf8' : '#334155'}; color: ${this.activeTab === 'facts' ? '#0f172a' : '#f8fafc'};">
            📄 Saved Facts Vault (${this.facts.length})
          </button>
          <button id="tab-btn-queue" style="padding: 8px 16px; border-radius: 6px; font-weight: 600; cursor: pointer; border: none; background: ${this.activeTab === 'queue' ? '#38bdf8' : '#334155'}; color: ${this.activeTab === 'queue' ? '#0f172a' : '#f8fafc'};">
            ⏳ Reconnect Queue (${this.queuedQuestions.length})
          </button>
        </div>

        <!-- Tab 1: Chat View -->
        ${this.activeTab === 'chat' ? this.renderChatView() : ''}

        <!-- Tab 2: Facts View -->
        ${this.activeTab === 'facts' ? this.renderFactsView() : ''}

        <!-- Tab 3: Queue View -->
        ${this.activeTab === 'queue' ? this.renderQueueView() : ''}
      </div>
    `;

    this.bindEvents();
  }

  private renderChatView(): string {
    const suggestions = [
      "What time does the bus leave?",
      "Where is the last petrol pump?",
      "What is the hotel check-in time?",
      "Is Rohtang Pass open right now?",
      "What is the mountain bike deposit?"
    ];

    const messagesHtml = this.messages.map(m => {
      const isUser = m.sender === 'user';
      let citationHtml = '';
      let badgeHtml = '';

      if (m.result) {
        const pathColor = m.result.path === 'on-device' ? '#22c55e' : (m.result.path === 'cloud' ? '#38bdf8' : '#a855f7');
        const statusColor = m.result.status === 'answered' ? '#22c55e' : (m.result.status === 'queued' ? '#f59e0b' : '#94a3b8');

        badgeHtml = `
          <div style="display: flex; gap: 6px; margin-top: 6px; font-size: 0.75rem;">
            <span style="background: rgba(0,0,0,0.3); border: 1px solid ${pathColor}; color: ${pathColor}; padding: 1px 6px; border-radius: 4px;">
              Path: ${m.result.path} (${m.result.latencyMs}ms)
            </span>
            <span style="background: rgba(0,0,0,0.3); border: 1px solid ${statusColor}; color: ${statusColor}; padding: 1px 6px; border-radius: 4px;">
              Status: ${m.result.status}
            </span>
          </div>
        `;

        if (m.result.citation) {
          citationHtml = `
            <div style="margin-top: 8px; padding: 8px; background: rgba(15, 23, 42, 0.7); border-left: 3px solid #38bdf8; border-radius: 4px; font-size: 0.8rem;">
              <div style="font-weight: 600; color: #38bdf8; font-size: 0.7rem; text-transform: uppercase;">Verbatim Quote Citation (Fact #${m.result.citation.factId}):</div>
              <div style="font-style: italic; color: #cbd5e1; margin-top: 2px;">"${m.result.citation.quote}"</div>
            </div>
          `;
        }
      }

      return `
        <div style="display: flex; justify-content: ${isUser ? 'flex-end' : 'flex-start'}; margin-bottom: 12px;">
          <div style="max-width: 85%; background: ${isUser ? '#0284c7' : '#1e293b'}; color: #f8fafc; padding: 12px 16px; border-radius: 10px; border: 1px solid ${isUser ? '#38bdf8' : '#334155'};">
            <div style="font-size: 0.75rem; color: ${isUser ? '#e0f2fe' : '#94a3b8'}; margin-bottom: 4px;">${isUser ? 'You' : 'DeadZone Co-Pilot'}</div>
            <div style="font-size: 0.95rem; line-height: 1.4;">${m.text}</div>
            ${badgeHtml}
            ${citationHtml}
          </div>
        </div>
      `;
    }).join('');

    const suggestionsHtml = suggestions.map(s => `
      <button class="ui-suggestion-chip" data-query="${s}" style="background: #334155; color: #e2e8f0; font-size: 0.75rem; border: none; padding: 5px 10px; border-radius: 12px; cursor: pointer; white-space: nowrap;">
        ${s}
      </button>
    `).join('');

    return `
      <div style="display: flex; flex-direction: column; gap: 12px;">
        <!-- Chat message box -->
        <div id="ui-chat-messages" style="height: 380px; overflow-y: auto; background: #0f172a; padding: 16px; border-radius: 8px; border: 1px solid #334155;">
          ${messagesHtml}
        </div>

        <!-- Suggestion Chips -->
        <div style="display: flex; gap: 6px; overflow-x: auto; padding-bottom: 4px;">
          ${suggestionsHtml}
        </div>

        <!-- Input Box -->
        <div style="display: flex; gap: 8px;">
          <input
            id="ui-question-input"
            type="text"
            placeholder="Ask a question about your trip..."
            style="flex: 1; padding: 12px; border-radius: 6px; background: #1e293b; color: #f8fafc; border: 1px solid #334155; font-size: 0.95rem;"
            ${this.isAsking ? 'disabled' : ''}
          />
          <button
            id="ui-btn-send"
            style="background: #38bdf8; color: #0f172a; font-weight: bold; padding: 12px 20px; border-radius: 6px; border: none; cursor: pointer;"
            ${this.isAsking ? 'disabled' : ''}
          >
            ${this.isAsking ? 'Thinking...' : 'Ask'}
          </button>
        </div>
      </div>
    `;
  }

  private renderFactsView(): string {
    const factsHtml = this.facts.map(f => `
      <div style="background: #1e293b; padding: 14px; border-radius: 8px; border: 1px solid #334155; margin-bottom: 10px;">
        <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 6px;">
          <strong style="color: #38bdf8; font-size: 1rem;">${f.title}</strong>
          <span style="font-size: 0.7rem; background: #334155; padding: 2px 6px; border-radius: 4px; text-transform: uppercase;">${f.kind} &bull; ${f.source}</span>
        </div>
        <p style="font-size: 0.9rem; color: #cbd5e1; line-height: 1.4;">${f.text}</p>
        <div style="margin-top: 8px; font-size: 0.75rem; color: #64748b;">ID: ${f.id}</div>
      </div>
    `).join('');

    return `
      <div>
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
          <h3 style="font-size: 1.1rem; color: #f8fafc;">Saved Facts in IndexedDB (${this.facts.length})</h3>
          <button id="ui-btn-reset-sample" style="background: #475569; color: #f8fafc; padding: 6px 12px; border-radius: 6px; border: none; font-size: 0.8rem; cursor: pointer;">
            Reload Sample Trip Facts
          </button>
        </div>
        <div>${factsHtml}</div>
      </div>
    `;
  }

  private renderQueueView(): string {
    const queueList = this.queuedQuestions.map(q => {
      const statusColor = q.status === 'resolved' ? '#22c55e' : (q.status === 'pending' ? '#f59e0b' : '#ef4444');
      return `
        <div style="background: #1e293b; padding: 14px; border-radius: 8px; border: 1px solid #334155; margin-bottom: 10px;">
          <div style="display: flex; justify-content: space-between; margin-bottom: 4px;">
            <strong style="color: #f8fafc;">${q.question}</strong>
            <span style="color: ${statusColor}; font-weight: bold; font-size: 0.8rem; text-transform: uppercase;">${q.status}</span>
          </div>
          <div style="font-size: 0.75rem; color: #64748b;">Queued at: ${new Date(q.createdAt).toLocaleTimeString()} &bull; Attempts: ${q.attempts}</div>
          ${q.answer ? `<div style="margin-top: 8px; font-size: 0.85rem; color: #4ade80;"><strong>Answer:</strong> ${q.answer}</div>` : ''}
        </div>
      `;
    }).join('');

    return `
      <div>
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
          <div>
            <h3 style="font-size: 1.1rem; color: #f8fafc;">Offline Sync Queue</h3>
            <p style="font-size: 0.8rem; color: #94a3b8;">Questions needing live info are batched into ONE cloud call upon reconnect.</p>
          </div>
          <button id="btn-manual-sync" style="background: #38bdf8; color: #0f172a; padding: 8px 16px; border-radius: 6px; font-weight: bold; border: none; cursor: pointer;">
            Sync / Flush Queue Now
          </button>
        </div>
        ${this.queuedQuestions.length === 0 ? '<p style="color: #64748b; font-size: 0.9rem;">Queue is empty.</p>' : queueList}
      </div>
    `;
  }

  private bindEvents(): void {
    // Tab switching
    const chatTabBtn = document.getElementById('tab-btn-chat');
    const factsTabBtn = document.getElementById('tab-btn-facts');
    const queueTabBtn = document.getElementById('tab-btn-queue');
    const queueBadgeBtn = document.getElementById('ui-tab-queue-badge');

    if (chatTabBtn) chatTabBtn.onclick = () => { this.activeTab = 'chat'; this.render(); };
    if (factsTabBtn) factsTabBtn.onclick = () => { this.activeTab = 'facts'; this.render(); };
    if (queueTabBtn) queueTabBtn.onclick = () => { this.activeTab = 'queue'; this.render(); };
    if (queueBadgeBtn) queueBadgeBtn.onclick = () => { this.activeTab = 'queue'; this.render(); };

    // Chat submit
    const sendBtn = document.getElementById('ui-btn-send');
    const input = document.getElementById('ui-question-input') as HTMLInputElement | null;

    if (sendBtn && input) {
      sendBtn.onclick = () => {
        void this.handleAsk(input.value);
        input.value = '';
      };
      input.onkeydown = (e) => {
        if (e.key === 'Enter') {
          void this.handleAsk(input.value);
          input.value = '';
        }
      };
    }

    // Suggestion chips
    const chips = document.querySelectorAll('.ui-suggestion-chip');
    chips.forEach(chip => {
      chip.addEventListener('click', (e) => {
        const query = (e.currentTarget as HTMLElement).getAttribute('data-query');
        if (query) void this.handleAsk(query);
      });
    });

    // Flush button
    const flushBtn = document.getElementById('btn-manual-sync');
    if (flushBtn) {
      flushBtn.onclick = () => void this.handleFlush();
    }

    // Reset sample facts
    const resetBtn = document.getElementById('ui-btn-reset-sample');
    if (resetBtn) {
      resetBtn.onclick = () => void this.handleResetSampleFacts();
    }

    // Auto-scroll chat to bottom
    const chatContainer = document.getElementById('ui-chat-messages');
    if (chatContainer) {
      chatContainer.scrollTop = chatContainer.scrollHeight;
    }
  }
}
