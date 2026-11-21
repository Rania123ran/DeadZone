import { useRouter, type Href } from 'expo-router';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { IconTile, type IconName } from '../ui/IconTile';
import { SectionHeader } from '../ui/SectionHeader';

const actions: readonly { label: string; icon: IconName; href: Href }[] = [
  { label: 'My Trips', icon: 'map-outline', href: '/trips' },
  { label: 'Ask AI', icon: 'chatbubbles-outline', href: '/assistant' },
  { label: 'Offline Center', icon: 'cloud-offline-outline', href: '/offline' },
  { label: 'Emergency', icon: 'medkit-outline', href: '/emergency' },
];

export function QuickActionsGrid() {
  const router = useRouter();
  const { colors } = useAppTheme();

  return (
    <View style={styles.section}>
      <SectionHeader title="Quick Actions" />
      <View style={styles.grid}>
        {actions.map(({ label, icon, href }) => (
          <Pressable
            key={label}
            accessibilityRole="button"
            accessibilityLabel={label}
            onPress={() => router.navigate(href)}
            style={({ pressed }) => [styles.tile, {
              borderColor: colors.border,
              backgroundColor: pressed ? colors.surfaceSubtle : colors.surface,
            }]}
          >
            <IconTile name={icon} />
            <Text style={[typography.label, { color: colors.text }]}>{label}</Text>
          </Pressable>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  section: { gap: spacing.md },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.md },
  tile: {
    flexBasis: '44%', flexGrow: 1, minHeight: 100,
    padding: spacing.md, gap: spacing.sm, borderWidth: 1, borderRadius: radius.card,
  },
});
