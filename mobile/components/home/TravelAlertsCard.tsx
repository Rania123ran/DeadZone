import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { TravelAlert } from '../../types/travel';
import { AppCard } from '../ui/AppCard';
import { SectionHeader } from '../ui/SectionHeader';

export function TravelAlertsCard({ alerts }: { alerts: readonly TravelAlert[] }) {
  const { colors } = useAppTheme();

  return (
    <AppCard>
      <SectionHeader title="Smart Travel Alerts" />
      {alerts.length > 0 ? (
        <View style={styles.list}>
          {alerts.map(({ id, message }) => (
            <View key={id} style={styles.row}>
              <Ionicons name="alert-circle-outline" size={20} color={colors.statuses.warning.indicator} />
              <Text style={[typography.body, styles.message, { color: colors.text }]}>{message}</Text>
            </View>
          ))}
        </View>
      ) : (
        <View style={styles.row}>
          <Ionicons name="checkmark-circle-outline" size={20} color={colors.statuses.success.indicator} />
          <Text style={[typography.body, styles.message, { color: colors.text }]}>
            No issues detected in saved trip information.
          </Text>
        </View>
      )}
      <Text style={[typography.badge, { color: colors.secondaryText }]}>
        Checks cover saved details only. Travel risks may still exist.
      </Text>
    </AppCard>
  );
}

const styles = StyleSheet.create({
  list: { gap: spacing.sm },
  row: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm },
  message: { flex: 1 },
});
