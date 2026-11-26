import { initializeApp, getApps, getApp, type FirebaseApp } from 'firebase/app';
import {
  initializeAppCheck,
  ReCaptchaV3Provider,
  CustomProvider,
  type AppCheck
} from 'firebase/app-check';
import {
  getAI,
  getGenerativeModel,
  InferenceMode,
  InferenceSource,
  Schema,
  type AI,
  type GenerativeModel,
  type GenerateContentResult,
  type OnDeviceParams,
  type GenerationConfig,
  type Tool
} from 'firebase/ai';
import { loadConfig, type AppConfig } from './config';

export { InferenceMode, InferenceSource, Schema };

let currentApp: FirebaseApp | null = null;
let currentAppCheck: AppCheck | null = null;
let currentAI: AI | null = null;

// Ensure Chrome's window.LanguageModel is accessible to Firebase AI if window.ai.languageModel exists
function ensurePromptApiGlobalBridge(): void {
  if (typeof window === 'undefined') return;
  const win = window as unknown as {
    LanguageModel?: unknown;
    ai?: { languageModel?: unknown };
  };
  if (!win.LanguageModel && win.ai?.languageModel) {
    win.LanguageModel = win.ai.languageModel;
  }
}

export function initFirebase(customConfig?: Partial<AppConfig>): {
  app: FirebaseApp;
  appCheck: AppCheck | null;
  ai: AI;
} {
  ensurePromptApiGlobalBridge();
  const config = { ...loadConfig(), ...customConfig };

  if (getApps().length > 0) {
    currentApp = getApp();
  } else {
    currentApp = initializeApp(config.firebase);
  }

  // App Check initialization
  if (!currentAppCheck && typeof window !== 'undefined') {
    const debugToken = config.appCheck.debugToken;
    if (debugToken !== undefined) {
      (window as unknown as { FIREBASE_APPCHECK_DEBUG_TOKEN: boolean | string }).FIREBASE_APPCHECK_DEBUG_TOKEN = debugToken;
    }

    try {
      if (config.appCheck.recaptchaSiteKey) {
        currentAppCheck = initializeAppCheck(currentApp, {
          provider: new ReCaptchaV3Provider(config.appCheck.recaptchaSiteKey),
          isTokenAutoRefreshEnabled: true
        });
      } else if (debugToken !== undefined) {
        // Local/judging debug provider
        currentAppCheck = initializeAppCheck(currentApp, {
          provider: new CustomProvider({
            getToken: async () => ({
              token: typeof debugToken === 'string' ? debugToken : 'deadzone-debug-token-local',
              expireTimeMillis: Date.now() + 3600 * 1000
            })
          }),
          isTokenAutoRefreshEnabled: true
        });
      }
    } catch {
      // App Check might already be initialized or environment is restricted
    }
  }

  if (!currentAI) {
    currentAI = getAI(currentApp);
  }

  return {
    app: currentApp,
    appCheck: currentAppCheck,
    ai: currentAI
  };
}

export function getAIInstance(): AI {
  if (!currentAI) {
    const { ai } = initFirebase();
    return ai;
  }
  return currentAI;
}

export interface ModelFactoryOptions {
  systemInstruction?: string;
  generationConfig?: GenerationConfig;
  tools?: Tool[];
  onDeviceParams?: OnDeviceParams;
  cloudModelOverride?: string;
}

/**
 * QA Model: Prefers on-device Gemini Nano in Chrome, falls back to Cloud Gemini
 */
export function createQAModel(options?: ModelFactoryOptions): GenerativeModel {
  const ai = getAIInstance();
  const config = loadConfig();
  const cloudModel = options?.cloudModelOverride || config.models.cloudModelName;

  return getGenerativeModel(ai, {
    mode: InferenceMode.PREFER_ON_DEVICE,
    inCloudParams: {
      model: cloudModel,
      systemInstruction: options?.systemInstruction,
      generationConfig: options?.generationConfig,
      tools: options?.tools
    },
    onDeviceParams: options?.onDeviceParams
  });
}

/**
 * NANO_ONLY Model: Strict on-device Gemini Nano; throws if on-device model unavailable
 */
export function createNanoOnlyModel(options?: ModelFactoryOptions): GenerativeModel {
  const ai = getAIInstance();
  const config = loadConfig();
  const cloudModel = options?.cloudModelOverride || config.models.cloudModelName;

  return getGenerativeModel(ai, {
    mode: InferenceMode.ONLY_ON_DEVICE,
    inCloudParams: {
      model: cloudModel,
      systemInstruction: options?.systemInstruction,
      generationConfig: options?.generationConfig
    },
    onDeviceParams: options?.onDeviceParams
  });
}

/**
 * CLOUD_ONLY Model: Forces cloud Gemini
 */
export function createCloudOnlyModel(options?: ModelFactoryOptions): GenerativeModel {
  const ai = getAIInstance();
  const config = loadConfig();
  const cloudModel = options?.cloudModelOverride || config.models.cloudModelName;

  return getGenerativeModel(ai, {
    mode: InferenceMode.ONLY_IN_CLOUD,
    inCloudParams: {
      model: cloudModel,
      systemInstruction: options?.systemInstruction,
      generationConfig: options?.generationConfig,
      tools: options?.tools
    }
  });
}

/**
 * Resolves whether the inference response was executed on-device or in-cloud
 */
export function resolveInferenceSource(result: GenerateContentResult): 'on-device' | 'cloud' {
  const src = result.response.inferenceSource;
  if (src === InferenceSource.ON_DEVICE) {
    return 'on-device';
  }
  return 'cloud';
}
