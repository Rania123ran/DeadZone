import Ionicons from '@expo/vector-icons/Ionicons';
import { useState, type PropsWithChildren } from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { AppCard } from '../ui/AppCard';

export function TripDetailSection({ title, children, initiallyExpanded = true }: PropsWithChildren<{
  title: string; initiallyExpanded?: boolean;
}>) {
  const { colors } = useAppTheme();
  const [expanded, setExpanded] = useState(initiallyExpanded);

  return (
    <AppCard>
      <Pressable accessibilityRole="button" accessibilityLabel={title} accessibilityState={{ expanded }} onPress={() => setExpanded(value => !value)} style={styles.toggle}>
        <Text style={[typography.section, styles.title, { color: colors.text }]}>{title}</Text>
        <Ionicons name={expanded ? 'chevron-up-outline' : 'chevron-down-outline'} size={20} color={colors.icon} />
      </Pressable>
      {expanded && children}
    </AppCard>
  );
}

const styles = StyleSheet.create({
  toggle: { flexDirection: 'row', alignItems: 'center', minHeight: 48, gap: spacing.md },
  title: { flex: 1 },
});
