import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { ResponseSource } from '../../types/chat';

export function ResponseSourceCard({ source }: { source: ResponseSource }) {
  const { colors } = useAppTheme();
  const context = [source.type, source.tripName, source.label].filter(Boolean).join(' · ');

  return (
    <View style={[styles.source, { backgroundColor: colors.surfaceSubtle, borderColor: colors.border }]}>
      <Ionicons name="document-text-outline" size={17} color={colors.action} />
      <View style={styles.copy}>
        <Text style={[typography.label, { color: colors.text }]}>Source: {source.title}</Text>
        <Text style={[typography.badge, { color: colors.secondaryText }]}>{context}</Text>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  source: { flexDirection: 'row', gap: spacing.sm, padding: spacing.sm, borderWidth: 1, borderRadius: radius.control },
  copy: { flex: 1, gap: spacing.xs },
});
