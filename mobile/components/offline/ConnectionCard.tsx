import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { DemoConnection } from '../../types/offline';
import { AppCard } from '../ui/AppCard';
import { IconTile, type IconName } from '../ui/IconTile';
import { StatusBadge } from '../ui/StatusBadge';

const connections = [
  { value: 'online', label: 'Online', icon: 'wifi-outline', tone: 'success', description: 'Simulated connection with network access.' },
  { value: 'offline', label: 'Offline', icon: 'cloud-offline-outline', tone: 'warning', description: 'Simulated connection without network access.' },
  { value: 'limited', label: 'Limited', icon: 'warning-outline', tone: 'warning', description: 'Simulated connection with limited access.' },
  { value: 'checking', label: 'Checking', icon: 'time-outline', tone: 'neutral', description: 'Preview of a connection check in progress.' },
  { value: 'unknown', label: 'Unknown', icon: 'help-circle-outline', tone: 'neutral', description: 'No network status has been measured.' },
] as const satisfies readonly { value: DemoConnection; label: string; icon: IconName; tone: StatusTone; description: string }[];

export function ConnectionCard() {
  const { colors } = useAppTheme();
  const [state, setState] = useState<DemoConnection>('unknown');
  const selected = connections.find(option => option.value === state) ?? connections[4];

  return (
    <AppCard variant="hero">
      <View style={styles.heading}>
        <IconTile name={selected.icon} variant="hero" />
        <Text accessibilityRole="header" style={[typography.section, styles.title, { color: colors.onHero }]}>Connection Status</Text>
        <StatusBadge label="Demo Mode" />
      </View>
      <View style={styles.connection}>
        <StatusBadge label={selected.label} tone={selected.tone} />
        <Text accessibilityLiveRegion="polite" style={[typography.label, styles.title, { color: colors.onHeroSecondary }]}>{selected.description}</Text>
      </View>
      {__DEV__ && (
        <View style={[styles.demo, { borderTopColor: colors.heroBorder }]}>
          <Text style={[typography.label, { color: colors.onHeroSecondary }]}>Developer demo · Simulate connection</Text>
          <View accessibilityRole="radiogroup" accessibilityLabel="Simulated connection" style={styles.options}>
            {connections.map(option => {
              const checked = option.value === state;
              return (
                <Pressable
                  key={option.value} accessibilityRole="radio" accessibilityLabel={`Simulate ${option.label}`} accessibilityState={{ checked }}
                  onPress={() => setState(option.value)}
                  style={[styles.option, { backgroundColor: checked ? colors.selected : colors.hero, borderColor: checked ? colors.action : colors.heroBorder }]}
                >
                  <Text style={[typography.label, { color: checked ? colors.action : colors.onHero }]}>{option.label}</Text>
                </Pressable>
              );
            })}
          </View>
        </View>
      )}
    </AppCard>
  );
}

const styles = StyleSheet.create({
  heading: { flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: spacing.sm },
  title: { flexGrow: 1, flexShrink: 1 },
  connection: { flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: spacing.sm },
  demo: { borderTopWidth: 1, paddingTop: spacing.md, gap: spacing.sm },
  options: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  option: { minHeight: 48, justifyContent: 'center', borderWidth: 1, borderRadius: radius.control, paddingHorizontal: spacing.md },
});
