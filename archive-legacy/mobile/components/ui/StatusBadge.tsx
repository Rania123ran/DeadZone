import { StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

interface StatusBadgeProps {
  label: string;
  tone?: StatusTone;
}

export function StatusBadge({ label, tone = 'neutral' }: StatusBadgeProps) {
  const { colors } = useAppTheme();
  const status = colors.statuses[tone];

  return (
    <View style={[styles.badge, { backgroundColor: status.background }]}>
      <View style={[styles.dot, { backgroundColor: status.indicator }]} />
      <Text style={[typography.badge, { color: status.text }]}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  badge: {
    alignSelf: 'flex-start',
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.xs + 2,
    borderRadius: radius.pill,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.xs,
  },
  dot: { width: 6, height: 6, borderRadius: 3 },
});
