import type { PropsWithChildren } from 'react';
import { StyleSheet, View } from 'react-native';
import { radius, spacing } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

type AppCardProps = PropsWithChildren<{ variant?: 'surface' | 'hero' }>;

export function AppCard({ children, variant = 'surface' }: AppCardProps) {
  const { colors } = useAppTheme();
  const backgroundColor = variant === 'hero' ? colors.hero : colors.surface;
  const borderColor = variant === 'hero' ? colors.heroBorder : colors.border;

  return <View style={[styles.card, { backgroundColor, borderColor }]}>{children}</View>;
}

const styles = StyleSheet.create({
  card: { borderWidth: 1, borderRadius: radius.card, padding: spacing.lg, gap: spacing.md },
});
