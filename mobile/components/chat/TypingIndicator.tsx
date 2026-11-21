import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

export function TypingIndicator() {
  const { colors } = useAppTheme();
  return (
    <View style={styles.row}>
      <ActivityIndicator size="small" color={colors.action} />
      <Text accessibilityLiveRegion="polite" style={[typography.label, { color: colors.secondaryText }]}>Assistant is responding...</Text>
    </View>
  );
}

const styles = StyleSheet.create({ row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginTop: spacing.md } });
