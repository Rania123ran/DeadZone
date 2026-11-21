import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

interface AppHeaderProps {
  title: string;
  subtitle: string;
}

export function AppHeader({ title, subtitle }: AppHeaderProps) {
  const { colors } = useAppTheme();

  return (
    <View style={styles.header}>
      <Text accessibilityRole="header" style={[typography.page, { color: colors.text }]}>{title}</Text>
      <Text style={[typography.body, { color: colors.secondaryText }]}>{subtitle}</Text>
    </View>
  );
}

const styles = StyleSheet.create({ header: { gap: spacing.xs } });
