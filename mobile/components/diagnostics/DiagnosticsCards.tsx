import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { TripFact } from '../trips/TripContent';
import { AppCard } from '../ui/AppCard';
import { IconTile, type IconName } from '../ui/IconTile';
import { PrimaryButton } from '../ui/PrimaryButton';
import { SectionHeader } from '../ui/SectionHeader';

type Fact = readonly [label: string, value: string];

function DiagnosticFacts({ facts }: { facts: readonly Fact[] }) {
  return <>{facts.map(([label, value]) => <TripFact key={label} label={label} value={value} />)}</>;
}

export function AIAvailabilityCard({ title, icon, facts }: { title: string; icon: IconName; facts: readonly Fact[] }) {
  return (
    <AppCard>
      <View style={styles.heading}><IconTile name={icon} /><View style={styles.copy}><SectionHeader title={title} /></View></View>
      <DiagnosticFacts facts={facts} />
    </AppCard>
  );
}

export function DiagnosticStatCard({ title, value }: { title: string; value: number }) {
  const { colors } = useAppTheme();
  return (
    <View style={styles.stat}>
      <AppCard>
        <Text style={[typography.page, { color: colors.action }]}>{value}</Text>
        <Text style={[typography.label, { color: colors.text }]}>{title}</Text>
      </AppCard>
    </View>
  );
}

export function PerformanceMetricCard({ facts, hasMeasurements }: { facts: readonly Fact[]; hasMeasurements: boolean }) {
  const { colors } = useAppTheme();
  return (
    <AppCard>
      <SectionHeader title="Performance Metrics" />
      {!hasMeasurements && <Text style={[typography.body, { color: colors.secondaryText }]}>No measurements available</Text>}
      <DiagnosticFacts facts={facts} />
    </AppCard>
  );
}

export function DiagnosticTestCard({ label, reason }: { label: string; reason: string }) {
  const { colors } = useAppTheme();
  return (
    <AppCard>
      <PrimaryButton label={label} disabled />
      <Text style={[typography.label, { color: colors.secondaryText }]}>{reason}</Text>
    </AppCard>
  );
}

const styles = StyleSheet.create({
  heading: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  copy: { flex: 1 },
  stat: { flexBasis: '45%', flexGrow: 1 },
});
