import type { ExecutionEngineMode } from './types';
import { createQAModel } from './firebase';

export type NanoAvailabilityStatus =
  | 'readily'
  | 'after-download'
  | 'downloading'
  | 'no'
  | 'unsupported-browser'
  | 'unknown';

export interface SystemCapabilities {
  isChromeDesktop: boolean;
  nanoStatus: NanoAvailabilityStatus;
  isOnline: boolean;
  canRunOnDevice: boolean;
  details: string;
  forcedMode: ExecutionEngineMode;
}

let forcedExecutionMode: ExecutionEngineMode = 'auto';

export function setForcedExecutionMode(mode: ExecutionEngineMode): void {
  forcedExecutionMode = mode;
}

export function getForcedExecutionMode(): ExecutionEngineMode {
  return forcedExecutionMode;
}

/**
 * Checks if the current browser environment is Chrome Desktop
 */
export function isChromeDesktop(): boolean {
  if (typeof navigator === 'undefined') return false;
  const ua = navigator.userAgent;
  const isChrome = /Chrome\//i.test(ua) && !/Chromium\//i.test(ua);
  const isMobile = /Android|iPhone|iPad|iPod|Mobile/i.test(ua);
  return isChrome && !isMobile;
}

/**
 * Feature-detection only for Gemini Nano availability in Chrome.
 * (No inference calls made here - strictly complies with Hard Rule 1)
 */
export async function detectNanoAvailability(): Promise<NanoAvailabilityStatus> {
  if (typeof window === 'undefined') {
    return 'unsupported-browser';
  }

  // Feature detection for window.LanguageModel or window.ai.languageModel
  const win = window as unknown as {
    LanguageModel?: {
      availability?: (opts?: unknown) => Promise<string>;
    };
    ai?: {
      languageModel?: {
        availability?: (opts?: unknown) => Promise<string>;
        capabilities?: () => Promise<{ available: string }>;
      };
    };
  };

  const provider = win.LanguageModel || win.ai?.languageModel;
  if (!provider) {
    return isChromeDesktop() ? 'no' : 'unsupported-browser';
  }

  try {
    if (typeof provider.availability === 'function') {
      const avail = await provider.availability();
      if (avail === 'readily' || avail === 'available') return 'readily';
      if (avail === 'after-download' || avail === 'downloadable') return 'after-download';
      if (avail === 'downloading') return 'downloading';
      return 'no';
    }

    if (win.ai?.languageModel && typeof win.ai.languageModel.capabilities === 'function') {
      const caps = await win.ai.languageModel.capabilities();
      if (caps.available === 'readily') return 'readily';
      if (caps.available === 'after-download') return 'after-download';
      return 'no';
    }

    return 'readily';
  } catch {
    return 'no';
  }
}

/**
 * Checks current network connectivity flag
 */
export function isOnline(): boolean {
  if (typeof navigator === 'undefined' || typeof navigator.onLine !== 'boolean') return true;
  return navigator.onLine;
}

/**
 * Aggregates all capability checks for DeadZone Co-Pilot
 */
export async function getSystemCapabilities(): Promise<SystemCapabilities> {
  const isDesktop = isChromeDesktop();
  const nanoStatus = await detectNanoAvailability();
  const online = isOnline();

  const canRunOnDevice = nanoStatus === 'readily';

  let details = '';
  if (!isDesktop) {
    details = 'Gemini Nano requires Chrome Desktop on Mac/Windows/Linux.';
  } else if (nanoStatus === 'no') {
    details = 'Prompt API is disabled. Enable chrome://flags/#prompt-api-for-gemini-nano';
  } else if (nanoStatus === 'after-download' || nanoStatus === 'downloading') {
    details = 'Gemini Nano model is downloadable or currently downloading in Chrome.';
  } else if (nanoStatus === 'readily') {
    details = 'Gemini Nano is downloaded and ready for on-device inference.';
  } else {
    details = 'Browser does not expose the Prompt API.';
  }

  return {
    isChromeDesktop: isDesktop,
    nanoStatus,
    isOnline: online,
    canRunOnDevice,
    details,
    forcedMode: forcedExecutionMode
  };
}

/**
 * Triggers model download if needed via Firebase AI SDK's initializeDeviceModel
 */
export async function prepareDeviceModel(
  onProgress?: (progressValue: number) => void
): Promise<void> {
  const model = createQAModel();
  await model.initializeDeviceModel(onProgress);
}
