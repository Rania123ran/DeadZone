import { useRouter } from 'expo-router';
import { StyleSheet, Text, View } from 'react-native';
import { AIAvailabilityCard, DiagnosticStatCard, DiagnosticTestCard, PerformanceMetricCard } from '../components/diagnostics/DiagnosticsCards';
import { TripControl } from '../components/trips/TripUi';
import { AppCard } from '../components/ui/AppCard';
import { AppHeader } from '../components/ui/AppHeader';
import { ScreenContainer } from '../components/ui/ScreenContainer';
import { SectionHeader } from '../components/ui/SectionHeader';
import { StatusBadge } from '../components/ui/StatusBadge';
import { spacing, typography } from '../constants/theme';
import { useAppTheme } from '../hooks/useAppTheme';
import { demoExecutionRecords, summarizeDemoExecutions } from '../mocks/aiDiagnostics';

const stats = summarizeDemoExecutions(demoExecutionRecords);

export default function AIDiagnosticsScreen() {
  const router = useRouter();
  const { colors } = useAppTheme();

  return (
    <ScreenContainer>
      <TripControl label="Back" icon="arrow-back" onPress={() => router.canGoBack() ? router.back() : router.replace('/settings')} />
      <View style={styles.section}>
        <AppHeader title="AI Diagnostics" subtitle="Model availability and inference statistics" />
        <StatusBadge label="Demo Mode" />
      </View>
      <View style={styles.section}>
        <SectionHeader title="Model Availability" />
        <AIAvailabilityCard title="On-Device AI" icon="hardware-chip-outline" facts={[
          ['Model Name', 'Not connected'], ['Availability', 'Not checked'],
          ['Execution Status', 'Not connected'], ['Compatibility', 'Unknown'],
        ]} />
        <AIAvailabilityCard title="Cloud AI" icon="cloud-outline" facts={[
          ['Provider', 'Firebase AI Logic (planned)'], ['Availability', 'Not checked'],
          ['Execution Status', 'Not connected'], ['Network Requirement', 'Internet required'],
        ]} />
      </View>
      <View style={styles.section}>
        <SectionHeader title="AI Execution Statistics" />
        <StatusBadge label="Demo Data" />
        <View style={styles.stats}>
          <DiagnosticStatCard title="Total Requests" value={stats.total} />
          <DiagnosticStatCard title="On-device Requests" value={stats.onDevice} />
          <DiagnosticStatCard title="Cloud Requests" value={stats.cloud} />
          <DiagnosticStatCard title="Failed Requests" value={stats.failed} />
        </View>
      </View>
      <PerformanceMetricCard hasMeasurements={stats.averageMs !== undefined} facts={[
        ['Average Response Time', stats.averageMs === undefined ? 'No data' : `${stats.averageMs} ms`],
        ['Last Execution Mode', stats.last ? stats.last.mode === 'cloud' ? 'Cloud' : 'On-device' : 'No data'],
        ['Last Request Status', stats.last?.status ?? 'No data'], ['Last Error', stats.lastError ?? 'No data'],
      ]} />
      <View style={styles.section}>
        <SectionHeader title="AI Test Controls" />
        <DiagnosticTestCard label="Test On-Device AI" reason="Requires backend integration and a compatible local AI model." />
        <DiagnosticTestCard label="Test Cloud AI" reason="Requires backend integration and a cloud connection." />
      </View>
      <AppCard>
        <SectionHeader title="AI Execution Information" />
        <Text style={[typography.body, { color: colors.secondaryText }]}>
          On-device inference runs locally on compatible devices. Cloud inference requires internet. Hybrid inference may choose between them based on availability once backend integration is in place.
        </Text>
      </AppCard>
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({ section: { gap: spacing.md }, stats: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.md } });
