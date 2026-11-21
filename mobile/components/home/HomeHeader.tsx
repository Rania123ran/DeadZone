import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { ConnectionStatus } from '../../types/travel';
import { AppHeader } from '../ui/AppHeader';
import { StatusBadge } from '../ui/StatusBadge';

const connectionLabels: Record<ConnectionStatus, { label: string; tone: StatusTone }> = {
  online: { label: 'Online', tone: 'success' },
  offline: { label: 'Offline', tone: 'warning' },
  checking: { label: 'Checking', tone: 'neutral' },
  limited: { label: 'Limited', tone: 'warning' },
  unknown: { label: 'Unknown', tone: 'neutral' },
  'not-checked': { label: 'Not checked', tone: 'neutral' },
};

interface HomeHeaderProps {
  connection: ConnectionStatus;
  demo?: boolean;
  onToggleDemo?: () => void;
}

export function HomeHeader({ connection, demo = false, onToggleDemo }: HomeHeaderProps) {
  const { colors } = useAppTheme();
  const { label, tone } = connectionLabels[connection];

  return (
    <View style={styles.header}>
      <AppHeader title="DeadZone Co-Pilot" subtitle="Ready for your next adventure?" />
      <View style={styles.connection}>
        <Ionicons name={connection === 'offline' ? 'cloud-offline-outline' : 'wifi-outline'} size={16} color={colors.icon} />
        <Text style={[typography.label, { color: colors.secondaryText }]}>Connection</Text>
        <StatusBadge label={label} tone={tone} />
      </View>
      {onToggleDemo && (
        <View style={styles.preview}>
          {demo && <StatusBadge label="Demo trip · Sample data" />}
          <Pressable accessibilityRole="button" onPress={onToggleDemo} style={styles.previewButton}>
            <Text style={[typography.label, { color: colors.action }]}>{demo ? 'Exit demo' : 'Preview demo trip'}</Text>
          </Pressable>
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  header: { gap: spacing.md },
  connection: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: spacing.sm },
  preview: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', columnGap: spacing.md },
  previewButton: { minHeight: 48, justifyContent: 'center', alignSelf: 'flex-start' },
});
