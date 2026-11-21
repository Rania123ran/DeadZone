import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { IconTile, type IconName } from './IconTile';

interface EmptyStateProps {
  icon: IconName;
  title: string;
  description: string;
}

export function EmptyState({ icon, title, description }: EmptyStateProps) {
  const { colors } = useAppTheme();

  return (
    <View style={styles.state}>
      <IconTile name={icon} />
      <Text accessibilityRole="header" style={[typography.section, styles.text, { color: colors.text }]}>
        {title}
      </Text>
      <Text style={[typography.body, styles.text, { color: colors.secondaryText }]}>{description}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  state: { alignItems: 'center', gap: spacing.md, paddingVertical: spacing.xl, paddingHorizontal: spacing.sm },
  text: { textAlign: 'center' },
});
