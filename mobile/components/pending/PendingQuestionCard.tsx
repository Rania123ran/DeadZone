import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { PendingQuestion, PendingQuestionStatus } from '../../types/offline';
import { TripControl } from '../trips/TripUi';
import { AppCard } from '../ui/AppCard';
import { IconTile, type IconName } from '../ui/IconTile';
import { StatusBadge } from '../ui/StatusBadge';

const statuses: Record<PendingQuestionStatus, { label: string; tone: StatusTone; icon: IconName }> = {
  queued: { label: 'Queued', tone: 'neutral', icon: 'time-outline' },
  processing: { label: 'Processing', tone: 'warning', icon: 'hourglass-outline' },
  completed: { label: 'Completed', tone: 'success', icon: 'checkmark-circle-outline' },
  failed: { label: 'Failed', tone: 'error', icon: 'alert-circle-outline' },
};
const dateFormatter = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' });

export function PendingQuestionCard({ item, tripName, expanded, onToggle, onRetry, onRemove }: {
  item: PendingQuestion; tripName?: string; expanded: boolean; onToggle: () => void; onRetry: () => void; onRemove: () => void;
}) {
  const { colors } = useAppTheme();
  const { icon, label, tone } = statuses[item.status];
  const timestamp = Date.parse(item.createdAt);

  return (
    <AppCard>
      <Pressable
        accessibilityRole="button" accessibilityLabel={item.question} accessibilityState={{ expanded }}
        accessibilityHint={`${label} demo question. ${expanded ? 'Hide details' : 'Show details'}.`}
        onPress={onToggle} style={styles.heading}
      >
        <IconTile name={icon} />
        <View style={styles.copy}>
          <Text style={[typography.card, { color: colors.text }]}>{item.question}</Text>
          {item.tripId && <Text style={[typography.label, { color: colors.secondaryText }]}>{tripName ?? 'Trip unavailable in this session'}</Text>}
          {Number.isFinite(timestamp) && <Text style={[typography.badge, { color: colors.secondaryText }]}>{dateFormatter.format(timestamp)}</Text>}
          <StatusBadge label={label} tone={tone} />
        </View>
        <Ionicons name={expanded ? 'chevron-up' : 'chevron-down'} size={18} color={colors.action} />
      </Pressable>
      {expanded && (
        <View style={[styles.details, { borderColor: colors.border }]}>
          {item.status === 'completed' && item.demoAnswer ? (
            <Text selectable style={[typography.body, { color: colors.text }]}>{item.demoAnswer}</Text>
          ) : (
            <Text accessibilityLiveRegion="polite" style={[typography.body, { color: colors.secondaryText }]}>
              {item.status === 'processing' ? 'Running a local demo retry…'
                : item.status === 'failed' ? item.failure ?? 'The demo attempt failed.'
                : item.status === 'completed' ? 'No demo response is available.'
                : 'Waiting in the demo queue for this session.'}
            </Text>
          )}
          <View style={styles.actions}>
            {item.status === 'failed' && <TripControl label="Retry demo" icon="refresh-outline" onPress={onRetry} />}
            <TripControl label="Remove question" icon="trash-outline" danger onPress={onRemove} />
          </View>
        </View>
      )}
    </AppCard>
  );
}

const styles = StyleSheet.create({
  heading: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.md, minHeight: 48 },
  copy: { flex: 1, gap: spacing.xs },
  details: { borderTopWidth: 1, paddingTop: spacing.md, gap: spacing.md },
  actions: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
});
