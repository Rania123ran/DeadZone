export interface AppConfig {
  firebase: {
    apiKey: string;
    authDomain: string;
    projectId: string;
    storageBucket: string;
    messagingSenderId: string;
    appId: string;
  };
  appCheck: {
    debugToken: string | boolean | undefined;
    recaptchaSiteKey?: string;
  };
  models: {
    cloudModelName: string;
    onDeviceName: string;
  };
  probe: {
    pingUrl: string;
    timeoutMs: number;
    requiredConsecutiveSuccesses: number;
  };
  retrieval: {
    maxChunkChars: number;
    tokenBudget: number;
    topK: number;
    titleBoost: number;
    minScoreThreshold: number;
  };
}

export function loadConfig(): AppConfig {
  const env = (typeof import.meta !== 'undefined' && import.meta.env) ? import.meta.env : {} as Record<string, string | undefined>;

  const debugTokenRaw = env.VITE_FIREBASE_APP_CHECK_DEBUG_TOKEN;
  let debugToken: string | boolean | undefined = undefined;
  if (debugTokenRaw === 'true') {
    debugToken = true;
  } else if (debugTokenRaw && debugTokenRaw !== 'false') {
    debugToken = debugTokenRaw;
  }

  return {
    firebase: {
      apiKey: env.VITE_FIREBASE_API_KEY || 'AIzaSyFakeKeyForDevelopmentOnly_12345',
      authDomain: env.VITE_FIREBASE_AUTH_DOMAIN || 'deadzone-copilot.firebaseapp.com',
      projectId: env.VITE_FIREBASE_PROJECT_ID || 'deadzone-copilot-demo',
      storageBucket: env.VITE_FIREBASE_STORAGE_BUCKET || 'deadzone-copilot-demo.appspot.com',
      messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID || '100000000001',
      appId: env.VITE_FIREBASE_APP_ID || '1:100000000001:web:abcdef0123456789'
    },
    appCheck: {
      debugToken,
      recaptchaSiteKey: env.VITE_FIREBASE_RECAPTCHA_SITE_KEY || undefined
    },
    models: {
      cloudModelName: env.VITE_CLOUD_MODEL_NAME || 'gemini-2.5-flash',
      onDeviceName: 'gemini-nano'
    },
    probe: {
      pingUrl: '/ping.txt',
      timeoutMs: 3000,
      requiredConsecutiveSuccesses: 2
    },
    retrieval: {
      maxChunkChars: 600,
      tokenBudget: 3500,
      topK: 5,
      titleBoost: 1.5,
      minScoreThreshold: 0.15
    }
  };
}

export const defaultConfig = loadConfig();
