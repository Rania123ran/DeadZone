import {
  initFirebase,
  createNanoOnlyModel,
  createQAModel,
  resolveInferenceSource,
  getSystemCapabilities,
  prepareDeviceModel,
  loadConfig
} from '../core';

async function updateCapabilityUI(): Promise<void> {
  const caps = await getSystemCapabilities();
  const config = loadConfig();

  const isChromeEl = document.getElementById('is-chrome');
  const nanoStatusEl = document.getElementById('nano-status');
  const onlineEl = document.getElementById('online-status');
  const detailsEl = document.getElementById('capability-details');
  const cloudModelEl = document.getElementById('cloud-model-name');
  const appCheckDebugEl = document.getElementById('app-check-debug');

  if (isChromeEl) isChromeEl.textContent = caps.isChromeDesktop ? '✅ Yes (Desktop)' : '❌ No (Chrome Desktop Required)';
  if (nanoStatusEl) {
    const badgeColor = caps.nanoStatus === 'readily' ? '#22c55e' : (caps.nanoStatus === 'after-download' || caps.nanoStatus === 'downloading' ? '#eab308' : '#ef4444');
    nanoStatusEl.innerHTML = `<span style="color: ${badgeColor}; font-weight: bold;">${caps.nanoStatus.toUpperCase()}</span>`;
  }
  if (onlineEl) onlineEl.textContent = caps.isOnline ? '🟢 Online' : '🔴 Offline';
  if (detailsEl) detailsEl.textContent = caps.details;
  if (cloudModelEl) cloudModelEl.textContent = config.models.cloudModelName;
  if (appCheckDebugEl) {
    appCheckDebugEl.textContent = config.appCheck.debugToken ? `Active (Debug Token: ${config.appCheck.debugToken})` : 'Standard App Check Provider';
  }
}

export function initCapabilityPage(): void {
  // Initialize Firebase and App Check
  try {
    initFirebase();
  } catch (err) {
    console.warn('Firebase init notice:', err);
  }

  void updateCapabilityUI();

  const testNanoBtn = document.getElementById('btn-test-nano') as HTMLButtonElement | null;
  const testQaBtn = document.getElementById('btn-test-qa') as HTMLButtonElement | null;
  const downloadBtn = document.getElementById('btn-download-nano') as HTMLButtonElement | null;
  const outputEl = document.getElementById('test-output') as HTMLElement | null;

  if (downloadBtn) {
    downloadBtn.addEventListener('click', async () => {
      if (!outputEl) return;
      outputEl.textContent = 'Calling GenerativeModel.initializeDeviceModel() via Firebase AI Logic...\n';
      try {
        await prepareDeviceModel((progress) => {
          outputEl.textContent += `Download progress: ${(progress * 100).toFixed(1)}%\n`;
        });
        outputEl.textContent += '✅ Device model initialized!\n';
        await updateCapabilityUI();
      } catch (err: unknown) {
        const message = err instanceof Error ? err.message : String(err);
        outputEl.textContent += `❌ Initialization error: ${message}\n`;
      }
    });
  }

  if (testNanoBtn) {
    testNanoBtn.addEventListener('click', async () => {
      if (!outputEl) return;
      outputEl.textContent = 'Executing real ONLY_ON_DEVICE call via Firebase AI Logic...\n';
      const prompt = 'State in 10 words or fewer: What is the altitude of Rohtang Pass?';
      outputEl.textContent += `Prompt: "${prompt}"\n`;

      const t0 = performance.now();
      try {
        const nanoModel = createNanoOnlyModel();
        const res = await nanoModel.generateContent(prompt);
        const latency = Math.round(performance.now() - t0);
        const source = resolveInferenceSource(res);
        const answerText = res.response.text();

        outputEl.innerHTML = `
<div style="background: #111827; color: #f9fafb; padding: 16px; border-radius: 8px; border-left: 4px solid #22c55e;">
  <div style="font-weight: bold; margin-bottom: 8px;">✅ Real On-Device Inference Succeeded!</div>
  <div><strong>Inference Mode:</strong> ONLY_ON_DEVICE</div>
  <div><strong>Inference Source (Firebase AI SDK):</strong> <span style="color: #4ade80; font-weight: bold;">${source}</span> (${res.response.inferenceSource || 'unknown'})</div>
  <div><strong>Latency:</strong> ${latency} ms</div>
  <div style="margin-top: 10px;"><strong>Prompt:</strong> ${prompt}</div>
  <div style="margin-top: 10px;"><strong>Model Response:</strong></div>
  <div style="background: #1f2937; padding: 10px; margin-top: 4px; border-radius: 4px; font-family: monospace;">${answerText}</div>
</div>`;
      } catch (err: unknown) {
        const latency = Math.round(performance.now() - t0);
        const message = err instanceof Error ? err.message : String(err);
        outputEl.innerHTML = `
<div style="background: #111827; color: #f9fafb; padding: 16px; border-radius: 8px; border-left: 4px solid #ef4444;">
  <div style="font-weight: bold; margin-bottom: 8px;">❌ ONLY_ON_DEVICE Call Result:</div>
  <div><strong>Latency:</strong> ${latency} ms</div>
  <div style="margin-top: 6px; color: #fca5a5;"><strong>Error:</strong> ${message}</div>
  <div style="margin-top: 12px; font-size: 0.9em; line-height: 1.5; color: #9ca3af;">
    <strong>To enable Gemini Nano in Chrome:</strong><br/>
    1. Visit <code>chrome://flags/#prompt-api-for-gemini-nano</code> &rarr; set to <strong>Enabled</strong>.<br/>
    2. Visit <code>chrome://flags/#optimization-guide-on-device-model</code> &rarr; set to <strong>Enabled BypassPerfRequirement</strong>.<br/>
    3. Restart Chrome.<br/>
    4. Visit <code>chrome://components</code> &rarr; find <strong>Optimization Guide On Device Model</strong> &rarr; click <strong>Check for update</strong> until downloaded.
  </div>
</div>`;
      }
    });
  }

  if (testQaBtn) {
    testQaBtn.addEventListener('click', async () => {
      if (!outputEl) return;
      outputEl.textContent = 'Executing PREFER_ON_DEVICE call via Firebase AI Logic...\n';
      const prompt = 'State in 10 words or fewer: What emergency gear is needed for high-altitude passes?';
      outputEl.textContent += `Prompt: "${prompt}"\n`;

      const t0 = performance.now();
      try {
        const qaModel = createQAModel();
        const res = await qaModel.generateContent(prompt);
        const latency = Math.round(performance.now() - t0);
        const source = resolveInferenceSource(res);
        const answerText = res.response.text();

        outputEl.innerHTML = `
<div style="background: #111827; color: #f9fafb; padding: 16px; border-radius: 8px; border-left: 4px solid #3b82f6;">
  <div style="font-weight: bold; margin-bottom: 8px;">✅ Hybrid Inference Call Succeeded!</div>
  <div><strong>Inference Mode:</strong> PREFER_ON_DEVICE</div>
  <div><strong>Inference Source (Firebase AI SDK):</strong> <span style="color: #60a5fa; font-weight: bold;">${source}</span> (${res.response.inferenceSource || 'unknown'})</div>
  <div><strong>Latency:</strong> ${latency} ms</div>
  <div style="margin-top: 10px;"><strong>Prompt:</strong> ${prompt}</div>
  <div style="margin-top: 10px;"><strong>Model Response:</strong></div>
  <div style="background: #1f2937; padding: 10px; margin-top: 4px; border-radius: 4px; font-family: monospace;">${answerText}</div>
</div>`;
      } catch (err: unknown) {
        const latency = Math.round(performance.now() - t0);
        const message = err instanceof Error ? err.message : String(err);
        outputEl.innerHTML = `
<div style="background: #111827; color: #f9fafb; padding: 16px; border-radius: 8px; border-left: 4px solid #ef4444;">
  <div style="font-weight: bold; margin-bottom: 8px;">❌ PREFER_ON_DEVICE Call Result:</div>
  <div><strong>Latency:</strong> ${latency} ms</div>
  <div style="margin-top: 6px; color: #fca5a5;"><strong>Error:</strong> ${message}</div>
</div>`;
      }
    });
  }
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => initCapabilityPage());
  } else {
    initCapabilityPage();
  }
}
