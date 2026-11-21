import {
  ask,
  getQueue,
  flushQueue,
  probeConnectivity,
  onConnectivityChange,
  getRepository,
  setForcedExecutionMode,
  getForcedExecutionMode,
  ingestText,
  type Fact,
  type ConnectivityState,
  type QueuedQuestion,
  type ExecutionEngineMode
} from '@core';
import { SAMPLE_FACTS, SAMPLE_TRIP_ID } from './sample-data';
import type { ChatMessage, ActiveTab } from './types';

export class DeadZoneUIApp {
  private container: HTMLElement;
  private currentTripId: string = SAMPLE_TRIP_ID;
  private activeTab: ActiveTab = 'chat';
  private connectivity: ConnectivityState = 'online';
  private simulatedOffline: boolean = false;
  private messages: ChatMessage[] = [];
  private queuedQuestions: QueuedQuestion[] = [];
  private facts: Fact[] = [];
  private isAsking: boolean = false;
  private unsubscribeConnectivity?: () => void;
  private activeFactFilter: 'all' | Fact['kind'] = 'all';

  constructor(container: HTMLElement) {
    this.container = container;
  }

  async init(): Promise<void> {
    const probe = await probeConnectivity();
    this.connectivity = probe.state;

    this.unsubscribeConnectivity = onConnectivityChange((state) => {
      if (!this.simulatedOffline) {
        this.connectivity = state;
        void this.refreshQueue();
        this.render();
      }
    });

    const repo = getRepository();
    const existing = await repo.getFactsByTrip(this.currentTripId);
    if (existing.length === 0) {
      await repo.saveFacts(SAMPLE_FACTS);
      this.facts = SAMPLE_FACTS;
    } else {
      this.facts = existing;
    }

    this.messages = [
      {
        id: 'msg-welcome',
        sender: 'assistant',
        text: 'Greetings traveler! I am DeadZone Co-Pilot, your offline-first Himalayan expedition assistant. Ask me anything about your bus timings, hotel check-ins, bike deposit, Tandi fuel advisory, or emergency medical posts. In zero-signal areas, I answer using on-device Gemini Nano with strict verbatim citations.',
        timestamp: Date.now()
      }
    ];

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
        responseText = 'This detail was not found in your saved itinerary documents. To prevent false information, DeadZone Co-Pilot does not invent details.';
      } else if (result.status === 'queued') {
        responseText = 'This question requires live road/weather telemetry (e.g. current conditions). It has been added to your offline queue and will sync automatically as ONE batched cloud request upon reconnect.';
      } else if (result.status === 'error') {
        responseText = 'An error occurred while evaluating your question.';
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
      await this.refreshQueue();
      await this.refreshFacts();
      this.messages.push({
        id: 'msg-sync-' + Date.now(),
        sender: 'assistant',
        text: `⚡ Reconnect sync complete! Received ${res.answers.length} live update(s) and applied ${res.itineraryPatches.length} itinerary patch: "${res.itineraryPatches[0]?.description || 'Clear road'}"`,
        timestamp: Date.now()
      });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : String(err);
      alert(`Sync error: ${msg}`);
    } finally {
      this.render();
    }
  }

  private async handleAddCustomFact(title: string, text: string, kind: Fact['kind']): Promise<void> {
    if (!title || !text) return;
    await ingestText(text, this.currentTripId, kind);
    await this.refreshFacts();
    alert(`Document "${title}" saved to local vault!`);
    this.render();
  }

  render(): void {
    const connState = this.simulatedOffline ? 'offline' : this.connectivity;
    const connBg = connState === 'online' ? '#064e3b' : (connState === 'weak' ? '#713f12' : '#7f1d1d');
    const connText = connState === 'online' ? '#34d399' : (connState === 'weak' ? '#fbbf24' : '#f87171');
    const connDot = connState === 'online' ? '#10b981' : (connState === 'weak' ? '#f59e0b' : '#ef4444');
    const connLabel = connState === 'online' ? 'CELLULAR ONLINE' : (connState === 'weak' ? 'WEAK 2G SIGNAL' : 'DEAD-ZONE (OFFLINE NANO)');
    const pendingCount = this.queuedQuestions.filter(q => q.status === 'pending').length;
    const currentMode = getForcedExecutionMode();

    this.container.innerHTML = `
      <div class="dz-app" style="display: flex; flex-direction: column; gap: 20px;">
        <!-- EXPEDITION HERO & TELEMETRY BAR -->
        <div style="background: linear-gradient(135deg, #1e293b 0%, #0f172a 100%); border: 1px solid #334155; border-radius: 14px; padding: 20px; box-shadow: 0 8px 24px rgba(0,0,0,0.3);">
          <div style="display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: 14px;">
            <div>
              <div style="display: flex; align-items: center; gap: 8px;">
                <span style="background: #0284c7; color: #e0f2fe; font-size: 0.7rem; font-weight: 700; padding: 3px 8px; border-radius: 9999px; letter-spacing: 0.05em; text-transform: uppercase;">Expedition Active</span>
                <span style="color: #94a3b8; font-size: 0.85rem;">Trip ID: <strong>${this.currentTripId}</strong></span>
              </div>
              <h2 style="font-size: 1.45rem; font-weight: 700; color: #f8fafc; margin-top: 6px; letter-spacing: -0.02em;">
                🏔️ Manali &rarr; Leh Himalayan Traverse
              </h2>
              <p style="color: #94a3b8; font-size: 0.85rem; margin-top: 2px;">
                474 km high-altitude highway &bull; Atal Tunnel &bull; Keylong &bull; Sarchu &bull; Tanglang La (5,328m)
              </p>
            </div>

            <!-- Connectivity & Engine Controller -->
            <div style="display: flex; flex-direction: column; align-items: flex-end; gap: 8px;">
              <div style="display: flex; align-items: center; gap: 8px;">
                <!-- Signal Status Badge -->
                <div style="background: ${connBg}; border: 1px solid ${connText}40; color: ${connText}; padding: 6px 12px; border-radius: 8px; font-size: 0.75rem; font-weight: 700; display: flex; align-items: center; gap: 6px;">
                  <span style="width: 8px; height: 8px; border-radius: 50%; background: ${connDot}; display: inline-block; box-shadow: 0 0 8px ${connDot};"></span>
                  ${connLabel}
                </div>

                <!-- Simulation Toggle -->
                <button id="dz-btn-toggle-offline" style="background: #334155; color: #f8fafc; border: 1px solid #475569; padding: 6px 12px; border-radius: 8px; font-size: 0.75rem; cursor: pointer; font-weight: 600;">
                  ${this.simulatedOffline ? '🔌 Restore Signal' : '📵 Simulate Dead-Zone'}
                </button>
              </div>

              <!-- Engine Mode Dropdown -->
              <div style="display: flex; align-items: center; gap: 6px;">
                <label style="font-size: 0.75rem; color: #64748b; font-weight: 600;">INFERENCE:</label>
                <select id="dz-select-engine-mode" style="background: #0f172a; color: #38bdf8; border: 1px solid #334155; border-radius: 6px; padding: 4px 8px; font-size: 0.75rem; font-weight: 600; cursor: pointer;">
                  <option value="auto" ${currentMode === 'auto' ? 'selected' : ''}>Hybrid (Prefer On-Device Nano)</option>
                  <option value="nano_only" ${currentMode === 'nano_only' ? 'selected' : ''}>Strict Gemini Nano Only</option>
                  <option value="cloud_only" ${currentMode === 'cloud_only' ? 'selected' : ''}>Cloud Gemini Only</option>
                  <option value="fake" ${currentMode === 'fake' ? 'selected' : ''}>Deterministic FakeEngine</option>
                </select>
              </div>
            </div>
          </div>

          <!-- ALTITUDE & ROUTE CHECKPOINT TRACKER -->
          <div style="margin-top: 18px; padding-top: 16px; border-top: 1px solid #334155; display: flex; justify-content: space-between; overflow-x: auto; gap: 12px; font-size: 0.75rem;">
            <div style="display: flex; flex-direction: column; align-items: center; min-width: 65px;">
              <span style="color: #38bdf8; font-weight: 700;">Manali</span>
              <span style="color: #64748b;">2,050m</span>
              <span style="color: #10b981; font-size: 0.65rem;">📶 4G Online</span>
            </div>
            <div style="color: #475569; display: flex; align-items: center;">&rarr;</div>
            <div style="display: flex; flex-direction: column; align-items: center; min-width: 75px;">
              <span style="color: #f8fafc; font-weight: 600;">Atal Tunnel</span>
              <span style="color: #64748b;">3,120m</span>
              <span style="color: #94a3b8; font-size: 0.65rem;">Tunnel Pass</span>
            </div>
            <div style="color: #475569; display: flex; align-items: center;">&rarr;</div>
            <div style="display: flex; flex-direction: column; align-items: center; min-width: 65px;">
              <span style="color: #f8fafc; font-weight: 600;">Keylong</span>
              <span style="color: #64748b;">3,080m</span>
              <span style="color: #f59e0b; font-size: 0.65rem;">🏨 Check-in</span>
            </div>
            <div style="color: #475569; display: flex; align-items: center;">&rarr;</div>
            <div style="display: flex; flex-direction: column; align-items: center; min-width: 75px; background: rgba(239, 68, 68, 0.1); padding: 4px; border-radius: 6px; border: 1px dashed #ef444460;">
              <span style="color: #f87171; font-weight: 700;">Tandi Pump</span>
              <span style="color: #64748b;">3,160m</span>
              <span style="color: #f87171; font-size: 0.65rem; font-weight: 700;">⛽ LAST FUEL</span>
            </div>
            <div style="color: #475569; display: flex; align-items: center;">&rarr;</div>
            <div style="display: flex; flex-direction: column; align-items: center; min-width: 70px;">
              <span style="color: #f8fafc; font-weight: 600;">Sarchu</span>
              <span style="color: #64748b;">4,290m</span>
              <span style="color: #ef4444; font-size: 0.65rem;">📵 Dead-Zone</span>
            </div>
            <div style="color: #475569; display: flex; align-items: center;">&rarr;</div>
            <div style="display: flex; flex-direction: column; align-items: center; min-width: 80px;">
              <span style="color: #f8fafc; font-weight: 600;">Tanglang La</span>
              <span style="color: #64748b;">5,328m</span>
              <span style="color: #ef4444; font-size: 0.65rem;">Highest Pass</span>
            </div>
            <div style="color: #475569; display: flex; align-items: center;">&rarr;</div>
            <div style="display: flex; flex-direction: column; align-items: center; min-width: 65px;">
              <span style="color: #38bdf8; font-weight: 700;">Leh</span>
              <span style="color: #64748b;">3,500m</span>
              <span style="color: #10b981; font-size: 0.65rem;">📶 Reconnect</span>
            </div>
          </div>
        </div>

        <!-- NAVIGATION TABS -->
        <div style="display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid #334155; padding-bottom: 4px;">
          <div style="display: flex; gap: 8px;">
            <button id="dz-tab-chat" style="padding: 10px 18px; border-radius: 8px 8px 0 0; font-weight: 700; font-size: 0.9rem; cursor: pointer; border: none; background: ${this.activeTab === 'chat' ? '#0284c7' : '#1e293b'}; color: #f8fafc; transition: all 0.2s;">
              💬 Offline Travel Assistant
            </button>
            <button id="dz-tab-facts" style="padding: 10px 18px; border-radius: 8px 8px 0 0; font-weight: 700; font-size: 0.9rem; cursor: pointer; border: none; background: ${this.activeTab === 'facts' ? '#0284c7' : '#1e293b'}; color: #f8fafc; transition: all 0.2s;">
              📄 Stored Facts Vault (${this.facts.length})
            </button>
            <button id="dz-tab-queue" style="padding: 10px 18px; border-radius: 8px 8px 0 0; font-weight: 700; font-size: 0.9rem; cursor: pointer; border: none; background: ${this.activeTab === 'queue' ? '#0284c7' : '#1e293b'}; color: #f8fafc; transition: all 0.2s;">
              ⏳ Offline Sync Queue (${this.queuedQuestions.length})
            </button>
          </div>

          ${pendingCount > 0 ? `
            <div style="display: flex; align-items: center; gap: 6px; font-size: 0.75rem; color: #fbbf24; font-weight: 600;">
              <span>⚠️ ${pendingCount} query needs cloud sync</span>
            </div>
          ` : ''}
        </div>

        <!-- ACTIVE TAB CONTENT -->
        ${this.activeTab === 'chat' ? this.renderChatSection() : ''}
        ${this.activeTab === 'facts' ? this.renderFactsSection() : ''}
        ${this.activeTab === 'queue' ? this.renderQueueSection() : ''}
      </div>
    `;

    this.bindEvents();
  }

  private renderChatSection(): string {
    const quickPrompts = [
      { text: "What time does the bus leave?", icon: "🚌", category: "Transit" },
      { text: "Where is the last petrol pump?", icon: "⛽", category: "Fuel Pack" },
      { text: "What is the hotel check-in time?", icon: "🏨", category: "Hotel" },
      { text: "What is the mountain bike deposit?", icon: "🏍️", category: "Rental" },
      { text: "What is the emergency helpline number?", icon: "🚨", category: "Emergency" },
      { text: "Is Rohtang Pass open right now?", icon: "🚧", category: "Live Intent (Queues)" },
      { text: "Where can I buy scuba diving gear?", icon: "❓", category: "Safe Not-In-Docs" }
    ];

    const messagesHtml = this.messages.map(m => {
      const isUser = m.sender === 'user';
      let citationHtml = '';
      let badgeHtml = '';

      if (m.result) {
        const pathColor = m.result.path === 'on-device' ? '#10b981' : (m.result.path === 'cloud' ? '#0ea5e9' : (m.result.path === 'static' ? '#f59e0b' : '#a855f7'));
        const pathIcon = m.result.path === 'on-device' ? '⚡ Gemini Nano (On-Device)' : (m.result.path === 'cloud' ? '☁️ Cloud Gemini' : (m.result.path === 'static' ? '🏛️ Official Static Card' : '🔍 Retrieval Scored'));

        const statusColor = m.result.status === 'answered' ? '#10b981' : (m.result.status === 'queued' ? '#f59e0b' : '#94a3b8');

        badgeHtml = `
          <div style="display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; font-size: 0.75rem; border-top: 1px solid rgba(255,255,255,0.08); padding-top: 8px;">
            <span style="background: rgba(0,0,0,0.3); border: 1px solid ${pathColor}; color: ${pathColor}; padding: 2px 8px; border-radius: 6px; font-weight: 600;">
              ${pathIcon} &bull; ${m.result.latencyMs} ms
            </span>
            <span style="background: rgba(0,0,0,0.3); border: 1px solid ${statusColor}; color: ${statusColor}; padding: 2px 8px; border-radius: 6px; font-weight: 600; text-transform: uppercase;">
              Status: ${m.result.status}
            </span>
            ${m.result.citation ? `
              <span style="background: rgba(16, 185, 129, 0.1); border: 1px solid #10b981; color: #34d399; padding: 2px 8px; border-radius: 6px; font-weight: 600;">
                🛡️ Verbatim Guard: Verified
              </span>
            ` : ''}
          </div>
        `;

        if (m.result.citation) {
          citationHtml = `
            <div style="margin-top: 10px; background: rgba(15, 23, 42, 0.9); border: 1px solid #0284c7; border-left: 4px solid #38bdf8; border-radius: 6px; padding: 10px 14px;">
              <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                <span style="color: #38bdf8; font-weight: 700; font-size: 0.7rem; text-transform: uppercase; letter-spacing: 0.05em;">
                  📖 Verbatim Grounding Citation (Fact #${m.result.citation.factId})
                </span>
                <span style="color: #64748b; font-size: 0.7rem;">Character-for-character verified</span>
              </div>
              <div style="font-style: italic; color: #e2e8f0; font-size: 0.85rem; line-height: 1.4;">
                "${m.result.citation.quote}"
              </div>
            </div>
          `;
        }
      }

      return `
        <div style="display: flex; justify-content: ${isUser ? 'flex-end' : 'flex-start'}; margin-bottom: 16px;">
          <div style="max-width: 82%; background: ${isUser ? '#0284c7' : '#1e293b'}; color: #f8fafc; padding: 14px 18px; border-radius: ${isUser ? '16px 16px 4px 16px' : '16px 16px 16px 4px'}; border: 1px solid ${isUser ? '#38bdf8' : '#334155'}; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            <div style="font-size: 0.75rem; color: ${isUser ? '#bae6fd' : '#94a3b8'}; margin-bottom: 6px; font-weight: 600; display: flex; align-items: center; gap: 6px;">
              <span>${isUser ? '👤 You' : '🏔️ DeadZone Co-Pilot'}</span>
              <span style="color: ${isUser ? '#7dd3fc' : '#64748b'}; font-size: 0.65rem;">${new Date(m.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span>
            </div>
            <div style="font-size: 0.95rem; line-height: 1.5; color: #f8fafc;">
              ${m.text}
            </div>
            ${citationHtml}
            ${badgeHtml}
          </div>
        </div>
      `;
    }).join('');

    const promptChipsHtml = quickPrompts.map(p => `
      <button class="dz-prompt-chip" data-query="${p.text}" style="background: #1e293b; color: #e2e8f0; border: 1px solid #334155; padding: 6px 12px; border-radius: 9999px; font-size: 0.75rem; font-weight: 600; cursor: pointer; display: flex; align-items: center; gap: 6px; white-space: nowrap; transition: all 0.2s;">
        <span>${p.icon}</span>
        <span>${p.text}</span>
      </button>
    `).join('');

    return `
      <div style="display: flex; flex-direction: column; gap: 14px;">
        <!-- Chat History Box -->
        <div id="dz-chat-history" style="height: 440px; overflow-y: auto; background: #0f172a; padding: 20px; border-radius: 12px; border: 1px solid #334155; scroll-behavior: smooth;">
          ${messagesHtml}
        </div>

        <!-- Quick Prompts Scroller -->
        <div>
          <div style="font-size: 0.7rem; color: #64748b; font-weight: 700; text-transform: uppercase; margin-bottom: 6px; letter-spacing: 0.05em;">
            Suggested Travel Queries:
          </div>
          <div style="display: flex; gap: 8px; overflow-x: auto; padding-bottom: 4px;">
            ${promptChipsHtml}
          </div>
        </div>

        <!-- Input Bar -->
        <div style="display: flex; gap: 10px; background: #1e293b; padding: 8px; border-radius: 12px; border: 1px solid #334155;">
          <input
            id="dz-chat-input"
            type="text"
            placeholder="Ask about tickets, hotels, fuel at Tandi, bike rental, permits..."
            style="flex: 1; background: transparent; border: none; outline: none; color: #f8fafc; font-size: 0.95rem; padding: 8px 12px;"
            ${this.isAsking ? 'disabled' : ''}
          />
          <button
            id="dz-chat-submit"
            style="background: #0284c7; color: #f8fafc; border: none; padding: 10px 22px; border-radius: 8px; font-weight: 700; cursor: pointer; display: flex; align-items: center; gap: 6px; transition: opacity 0.2s;"
            ${this.isAsking ? 'disabled' : ''}
          >
            ${this.isAsking ? 'Thinking...' : 'Send &rarr;'}
          </button>
        </div>
      </div>
    `;
  }

  private renderFactsSection(): string {
    const filtered = this.activeFactFilter === 'all'
      ? this.facts
      : this.facts.filter(f => f.kind === this.activeFactFilter);

    const filterBtns = ['all', 'ticket', 'hotel', 'pack', 'emergency'].map(k => `
      <button class="dz-fact-filter-btn" data-kind="${k}" style="background: ${this.activeFactFilter === k ? '#0284c7' : '#1e293b'}; color: #f8fafc; border: 1px solid #334155; padding: 6px 12px; border-radius: 6px; font-size: 0.75rem; font-weight: 600; cursor: pointer; text-transform: capitalize;">
        ${k}
      </button>
    `).join('');

    const factsCardsHtml = filtered.map(f => {
      const kindColor = f.kind === 'ticket' ? '#38bdf8' : (f.kind === 'hotel' ? '#a855f7' : (f.kind === 'emergency' ? '#ef4444' : '#f59e0b'));
      return `
        <div style="background: #1e293b; border: 1px solid #334155; border-radius: 10px; padding: 16px; margin-bottom: 12px; transition: border-color 0.2s;">
          <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px;">
            <div>
              <span style="background: ${kindColor}20; color: ${kindColor}; border: 1px solid ${kindColor}40; padding: 2px 8px; border-radius: 4px; font-size: 0.65rem; font-weight: 700; text-transform: uppercase;">
                ${f.kind} &bull; ${f.source}
              </span>
              <h4 style="color: #f8fafc; font-size: 1.05rem; font-weight: 700; margin-top: 4px;">${f.title}</h4>
            </div>
            <span style="font-size: 0.7rem; color: #64748b; font-family: monospace;">#${f.id}</span>
          </div>
          <p style="color: #cbd5e1; font-size: 0.9rem; line-height: 1.5;">${f.text}</p>
        </div>
      `;
    }).join('');

    return `
      <div>
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; flex-wrap: wrap; gap: 10px;">
          <div style="display: flex; gap: 6px;">
            ${filterBtns}
          </div>
          <button id="dz-btn-add-fact" style="background: #10b981; color: #0f172a; border: none; padding: 8px 14px; border-radius: 6px; font-weight: 700; font-size: 0.8rem; cursor: pointer;">
            + Ingest New Document / Ticket
          </button>
        </div>

        <div id="dz-add-fact-form" style="display: none; background: #0f172a; padding: 16px; border-radius: 10px; border: 1px solid #0284c7; margin-bottom: 16px;">
          <h4 style="color: #38bdf8; margin-bottom: 10px; font-size: 0.95rem;">Ingest Ticket or Note into Local Facts Vault</h4>
          <input id="dz-input-fact-title" type="text" placeholder="Title (e.g. Sarchu Tent Booking)" style="width: 100%; box-sizing: border-box; padding: 8px 12px; margin-bottom: 8px; background: #1e293b; border: 1px solid #334155; color: #f8fafc; border-radius: 6px;" />
          <textarea id="dz-input-fact-text" placeholder="Full text (e.g. Booking #ST-99. Camp check-in 17:00. Dinner included at 20:00.)" rows="3" style="width: 100%; box-sizing: border-box; padding: 8px 12px; margin-bottom: 8px; background: #1e293b; border: 1px solid #334155; color: #f8fafc; border-radius: 6px;"></textarea>
          <div style="display: flex; justify-content: flex-end; gap: 8px;">
            <button id="dz-btn-cancel-add-fact" style="background: #334155; color: #f8fafc; border: none; padding: 6px 12px; border-radius: 6px; cursor: pointer;">Cancel</button>
            <button id="dz-btn-save-fact" style="background: #0284c7; color: #f8fafc; border: none; padding: 6px 14px; border-radius: 6px; font-weight: 700; cursor: pointer;">Save to Vault</button>
          </div>
        </div>

        <div>${factsCardsHtml}</div>
      </div>
    `;
  }

  private renderQueueSection(): string {
    const queueCards = this.queuedQuestions.map(q => {
      const statusColor = q.status === 'resolved' ? '#10b981' : (q.status === 'pending' ? '#f59e0b' : '#ef4444');
      return `
        <div style="background: #1e293b; border: 1px solid #334155; border-radius: 10px; padding: 16px; margin-bottom: 12px;">
          <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 6px;">
            <div style="font-weight: 700; color: #f8fafc; font-size: 0.95rem;">"${q.question}"</div>
            <span style="background: ${statusColor}20; color: ${statusColor}; border: 1px solid ${statusColor}40; padding: 2px 8px; border-radius: 4px; font-size: 0.7rem; font-weight: 700; text-transform: uppercase;">
              ${q.status}
            </span>
          </div>
          <div style="font-size: 0.75rem; color: #64748b;">
            Queued: ${new Date(q.createdAt).toLocaleTimeString()} &bull; Attempts: ${q.attempts} &bull; ID: ${q.id}
          </div>
          ${q.answer ? `
            <div style="margin-top: 10px; padding: 8px 12px; background: rgba(16, 185, 129, 0.1); border-left: 3px solid #10b981; border-radius: 4px; font-size: 0.85rem; color: #34d399;">
              <strong>Batched Cloud Answer:</strong> ${q.answer}
            </div>
          ` : ''}
        </div>
      `;
    }).join('');

    return `
      <div>
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; flex-wrap: wrap; gap: 10px; background: #1e293b; padding: 16px; border-radius: 10px; border: 1px solid #334155;">
          <div>
            <h3 style="color: #f8fafc; font-size: 1.1rem; font-weight: 700;">📡 Batch Sync Protocol</h3>
            <p style="color: #94a3b8; font-size: 0.85rem; margin-top: 2px;">
              Questions needing live internet telemetry (delays, traffic, price) are batched into <strong>ONE single cloud request</strong> upon reconnecting.
            </p>
          </div>
          <button id="btn-manual-sync" style="background: #0284c7; color: #f8fafc; border: none; padding: 10px 18px; border-radius: 8px; font-weight: 700; cursor: pointer; font-size: 0.85rem;">
            🔄 Simulate Reconnect & Flush Queue
          </button>
        </div>

        ${this.queuedQuestions.length === 0 ? `
          <div style="text-align: center; padding: 40px; background: #0f172a; border-radius: 10px; border: 1px dashed #334155; color: #64748b;">
            <div style="font-size: 1.8rem; margin-bottom: 6px;">⏳</div>
            <p>Queue is empty. Questions that require live telemetry will automatically queue here.</p>
          </div>
        ` : queueCards}
      </div>
    `;
  }

  private bindEvents(): void {
    // Tabs
    const tabChat = document.getElementById('dz-tab-chat');
    const tabFacts = document.getElementById('dz-tab-facts');
    const tabQueue = document.getElementById('dz-tab-queue');

    if (tabChat) tabChat.onclick = () => { this.activeTab = 'chat'; this.render(); };
    if (tabFacts) tabFacts.onclick = () => { this.activeTab = 'facts'; this.render(); };
    if (tabQueue) tabQueue.onclick = () => { this.activeTab = 'queue'; this.render(); };

    // Toggle offline
    const toggleOfflineBtn = document.getElementById('dz-btn-toggle-offline');
    if (toggleOfflineBtn) {
      toggleOfflineBtn.onclick = () => {
        this.simulatedOffline = !this.simulatedOffline;
        this.render();
      };
    }

    // Engine mode selector
    const modeSelect = document.getElementById('dz-select-engine-mode') as HTMLSelectElement | null;
    if (modeSelect) {
      modeSelect.onchange = () => {
        setForcedExecutionMode(modeSelect.value as ExecutionEngineMode);
        this.render();
      };
    }

    // Chat submit
    const submitBtn = document.getElementById('dz-chat-submit');
    const input = document.getElementById('dz-chat-input') as HTMLInputElement | null;

    if (submitBtn && input) {
      submitBtn.onclick = () => {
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

    // Prompt chips
    const chips = document.querySelectorAll('.dz-prompt-chip');
    chips.forEach(chip => {
      chip.addEventListener('click', (e) => {
        const query = (e.currentTarget as HTMLElement).getAttribute('data-query');
        if (query) void this.handleAsk(query);
      });
    });

    // Fact filter buttons
    const filterBtns = document.querySelectorAll('.dz-fact-filter-btn');
    filterBtns.forEach(btn => {
      btn.addEventListener('click', (e) => {
        const kind = (e.currentTarget as HTMLElement).getAttribute('data-kind') as 'all' | Fact['kind'];
        if (kind) {
          this.activeFactFilter = kind;
          this.render();
        }
      });
    });

    // Ingest fact modal/form
    const addFactBtn = document.getElementById('dz-btn-add-fact');
    const addFactForm = document.getElementById('dz-add-fact-form');
    const cancelFactBtn = document.getElementById('dz-btn-cancel-add-fact');
    const saveFactBtn = document.getElementById('dz-btn-save-fact');

    if (addFactBtn && addFactForm) {
      addFactBtn.onclick = () => { addFactForm.style.display = 'block'; };
    }
    if (cancelFactBtn && addFactForm) {
      cancelFactBtn.onclick = () => { addFactForm.style.display = 'none'; };
    }
    if (saveFactBtn && addFactForm) {
      saveFactBtn.onclick = () => {
        const titleInput = document.getElementById('dz-input-fact-title') as HTMLInputElement | null;
        const textInput = document.getElementById('dz-input-fact-text') as HTMLTextAreaElement | null;
        if (titleInput && textInput) {
          void this.handleAddCustomFact(titleInput.value, textInput.value, 'ticket');
          titleInput.value = '';
          textInput.value = '';
          addFactForm.style.display = 'none';
        }
      };
    }

    // Sync flush
    const flushBtn = document.getElementById('btn-manual-sync');
    if (flushBtn) {
      flushBtn.onclick = () => void this.handleFlush();
    }

    // Auto-scroll chat
    const chatContainer = document.getElementById('dz-chat-history');
    if (chatContainer) {
      chatContainer.scrollTop = chatContainer.scrollHeight;
    }
  }
}
