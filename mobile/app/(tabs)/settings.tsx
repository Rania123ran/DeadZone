import Constants from 'expo-constants';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import { SettingsLink, SettingsSelector, SettingsToggle } from '../../components/settings/SettingsControls';
import { TripFact } from '../../components/trips/TripContent';
import { AppCard } from '../../components/ui/AppCard';
import { AppHeader } from '../../components/ui/AppHeader';
import { IconTile } from '../../components/ui/IconTile';
import { PrimaryButton } from '../../components/ui/PrimaryButton';
import { ScreenContainer } from '../../components/ui/ScreenContainer';
import { SectionHeader } from '../../components/ui/SectionHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme, type Appearance } from '../../hooks/useAppTheme';
import { useTrips } from '../../hooks/useTrips';
import { summarizeDemoTrips } from '../../mocks/offlineReadiness';
import type { DemoLanguage, PreferredAIMode } from '../../types/settings';

const appearances = [
  { value: 'system', label: 'System Default' }, { value: 'light', label: 'Light Mode' }, { value: 'dark', label: 'Dark Mode' },
] as const;
const languages = [{ value: 'en', label: 'English' }, { value: 'fr', label: 'French' }] as const;
const aiModes = [
  { value: 'automatic', label: 'Automatic' },
  { value: 'on-device-preferred', label: 'On-device Preferred' },
  { value: 'cloud-preferred', label: 'Cloud Preferred' },
] as const;

export default function SettingsScreen() {
  const router = useRouter();
  const { appearance, setAppearance, colors } = useAppTheme();
  const { trips } = useTrips();
  const summary = summarizeDemoTrips(trips);
  const [language, setLanguage] = useState<DemoLanguage>('en');
  const [aiMode, setAIMode] = useState<PreferredAIMode>('automatic');
  const [askBeforeCloud, setAskBeforeCloud] = useState(true);
  const [autoProcess, setAutoProcess] = useState(false);
  const [cloudConsent, setCloudConsent] = useState(false);

  function changeConsent(enabled: boolean) {
    if (!enabled) {
      setCloudConsent(false);
      return;
    }
    Alert.alert('Enable demo cloud consent?', 'This changes a preference for this session only. The demo does not send any data.', [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Enable Demo Consent', onPress: () => setCloudConsent(true) },
    ], { cancelable: true });
  }

  const secondary = { color: colors.secondaryText };
  return (
    <ScreenContainer>
      <View style={styles.brand}>
        <IconTile name="compass-outline" variant="hero" />
        <View style={styles.copy}><AppHeader title="Settings" subtitle="Customize your DeadZone experience" /></View>
      </View>
      <SettingsLink label="AI Diagnostics" description="View model and execution status." icon="pulse-outline" onPress={() => router.push('/ai-diagnostics')} />
      <AppCard>
        <SectionHeader title="Appearance" />
        <SettingsSelector<Appearance> label="Appearance" choices={appearances} value={appearance} onChange={setAppearance} />
      </AppCard>
      <AppCard>
        <SectionHeader title="Language" />
        <StatusBadge label="Demo Preference" />
        <Text style={[typography.body, secondary]}>The interface stays in English. This preference lasts for the current session.</Text>
        <SettingsSelector<DemoLanguage> label="Language" choices={languages} value={language} onChange={setLanguage} />
      </AppCard>
      <AppCard>
        <SectionHeader title="AI Preferences" />
        <StatusBadge label="Demo Preferences" />
        <Text style={[typography.label, { color: colors.text }]}>Preferred AI Mode</Text>
        <SettingsSelector<PreferredAIMode> label="Preferred AI Mode" choices={aiModes} value={aiMode} onChange={setAIMode} />
        <Text style={[typography.body, secondary]}>AI services are not connected. These preferences do not change demo chat or question processing.</Text>
        <SettingsToggle label="Ask Before Using Cloud AI" value={askBeforeCloud} onChange={setAskBeforeCloud} />
        <SettingsToggle label="Automatic Pending Question Processing" value={autoProcess} onChange={setAutoProcess} />
      </AppCard>
      <AppCard>
        <SectionHeader title="Privacy Preferences" />
        <StatusBadge label="Demo Preferences" />
        <SettingsToggle label="Cloud Data Sharing Consent" value={cloudConsent} onChange={changeConsent} />
        <Text style={[typography.body, secondary]}>Cloud sharing is unavailable in this demo.</Text>
        <PrimaryButton label="Clear Conversation History" disabled />
        <Text style={[typography.label, secondary]}>History clearing is unavailable from Settings. Demo conversations reset when the app restarts.</Text>
      </AppCard>
      <AppCard>
        <SectionHeader title="Offline Storage" />
        <StatusBadge label="Demo Data" />
        <TripFact label="Saved Trips" value={`${summary.tripCount} demo trips in this session`} />
        <TripFact label="Available Local Information" value={`${summary.itineraryCount} itinerary stages · ${summary.accommodationCount} accommodations · ${summary.contactCount} trip contacts`} />
        <TripFact label="Storage Usage" value="Not available in demo mode" />
        <PrimaryButton label="Manage Data" onPress={() => router.navigate('/offline')} />
      </AppCard>
      <AppCard>
        <SectionHeader title="About DeadZone" />
        <TripFact label="App Name" value={Constants.expoConfig?.name ?? 'DeadZone Co-Pilot'} />
        <TripFact label="App Version" value={Constants.expoConfig?.version ?? 'Not configured'} />
        <TripFact label="Platform" value="Android" />
        <TripFact label="Description" value="An offline-first travel companion for organizing trip information and planning ahead." />
        <TripFact label="Repository License" value="Apache License 2.0" />
      </AppCard>
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({ brand: { flexDirection: 'row', alignItems: 'center', gap: spacing.md }, copy: { flex: 1 } });
