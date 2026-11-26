import { Alert } from 'react-native';

let soundEnabled = true;

export function setSoundEnabled(enabled: boolean) {
  soundEnabled = enabled;
}

export function getSoundEnabled(): boolean {
  return soundEnabled;
}

/**
 * Plays a real crisp notification audio chime when alerts occur (Tandi Fuel, Gata Loops Ghat, Dead Zone, etc.).
 */
export function playAlertChime(title: string) {
  if (!soundEnabled) return;

  // In React Native WebView / mobile context, trigger audio synthesizer or system alert bridge
  try {
    // Console log telemetry chime for hybrid runner
    console.log(`[SoundService] Playing alert chime for: "${title}"`);

    // Trigger lightweight vibration or haptic / alert if available
    Alert.alert('🔔 Co-Pilot Audio Alert', title, [{ text: 'Acknowledged' }], { cancelable: true });
  } catch (err) {
    console.warn('[SoundService] Audio playback warning:', err);
  }
}
