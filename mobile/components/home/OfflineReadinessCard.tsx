import { useRouter } from 'expo-router';
import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { OfflineReadiness, ReadinessStatus } from '../../types/travel';
import { AppCard } from '../ui/AppCard';
import { PrimaryButton } from '../ui/PrimaryButton';
import { SectionHeader } from '../ui/SectionHeader';
import { StatusBadge } from '../ui/StatusBadge';

const items = [
  ['offlineAvailability', 'Offline availability'],
  ['savedTripData', 'Saved trip data'],
  ['emergencyContacts', 'Emergency contacts'],
  ['localAI', 'Local AI'],
] as const satisfies readonly (readonly [keyof OfflineReadiness, string])[];

const statuses: Record<ReadinessStatus, { label: string; tone: StatusTone }> = {
  available: { label: 'Available', tone: 'success' },
  unavailable: { label: 'Unavailable', tone: 'warning' },
  'not-checked': { label: 'Not checked', tone: 'neutral' },
  'setup-required': { label: 'Setup required', tone: 'warning' },
};

export function OfflineReadinessCard({ readiness }: { readiness: OfflineReadiness }) {
  const { colors } = useAppTheme();
  const router = useRouter();

  return (
    <AppCard>
      <SectionHeader title="Offline Readiness" />
      <View style={styles.list}>
        {items.map(([key, title]) => {
          const { label, tone } = statuses[readiness[key]];
          return (
            <View key={key} style={[styles.row, { borderColor: colors.border }]}>
              <Text style={[typography.label, styles.label, { color: colors.text }]}>{title}</Text>
              <StatusBadge label={label} tone={tone} />
            </View>
          );
        })}
      </View>
      <PrimaryButton label="Open Offline Center" onPress={() => router.navigate('/offline')} />
    </AppCard>
  );
}

const styles = StyleSheet.create({
  list: { gap: spacing.xs },
  row: {
    flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between',
    columnGap: spacing.sm, rowGap: spacing.xs, borderBottomWidth: 1, paddingVertical: spacing.sm,
  },
  label: { flexGrow: 1, flexShrink: 1 },
});
