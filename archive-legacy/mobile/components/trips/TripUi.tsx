import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { TripStatus, TransportationType } from '../../types/travel';
import type { IconName } from '../ui/IconTile';
import { StatusBadge } from '../ui/StatusBadge';

export const tripStatuses = ['active', 'upcoming', 'completed'] as const satisfies readonly TripStatus[];

export const tripStatusLabel: Record<TripStatus, string> = {
  active: 'Active', upcoming: 'Upcoming', completed: 'Completed',
};

export const transportIcon: Record<TransportationType, IconName> = {
  Flight: 'airplane-outline', Train: 'train-outline', Bus: 'bus-outline', Car: 'car-outline',
  Ferry: 'boat-outline', Other: 'navigate-outline',
};

export function TripStatusBadge({ status }: { status: TripStatus }) {
  const tone: StatusTone = status === 'active' ? 'success' : 'neutral';
  return <StatusBadge label={tripStatusLabel[status]} tone={tone} />;
}

export function DemoNotice() {
  const { colors } = useAppTheme();
  return (
    <View style={[styles.notice, { backgroundColor: colors.surfaceSubtle }]}>
      <Ionicons name="information-circle-outline" size={19} color={colors.icon} />
      <Text style={[styles.noticeText, typography.label, { color: colors.secondaryText }]}>Demo data · Changes last for this app session only.</Text>
    </View>
  );
}

export function TripControl({ label, onPress, icon, danger = false }: {
  label: string; onPress: () => void; icon?: IconName; danger?: boolean;
}) {
  const { colors } = useAppTheme();
  const color = danger ? colors.statuses.error.text : colors.action;
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={label} onPress={onPress} style={({ pressed }) => [styles.control, {
      backgroundColor: danger ? colors.statuses.error.background : colors.surface,
      borderColor: colors.border,
      opacity: pressed ? 0.72 : 1,
    }]}>
      {icon && <Ionicons name={icon} size={18} color={color} />}
      <Text style={[typography.label, { color, flexShrink: 1 }]}>{label}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  notice: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, borderRadius: radius.control, padding: spacing.md },
  noticeText: { flex: 1 },
  control: {
    flexDirection: 'row', alignItems: 'center', gap: spacing.sm, alignSelf: 'flex-start', minHeight: 48,
    borderRadius: radius.control, borderWidth: 1, paddingHorizontal: spacing.md, paddingVertical: spacing.sm,
  },
});
