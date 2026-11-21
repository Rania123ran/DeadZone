import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { getEventTimestamp } from '../../services/homeDashboard';
import type { EventType, ItineraryEvent } from '../../types/travel';
import { AppCard } from '../ui/AppCard';
import { IconTile, type IconName } from '../ui/IconTile';
import { SectionHeader } from '../ui/SectionHeader';

const eventTypes: Record<EventType, { icon: IconName; label: string }> = {
  transportation: { icon: 'bus-outline', label: 'Transportation' },
  'hotel-check-in': { icon: 'bed-outline', label: 'Hotel check-in' },
  'hotel-check-out': { icon: 'exit-outline', label: 'Hotel check-out' },
  activity: { icon: 'compass-outline', label: 'Travel activity' },
};

function formatSchedule(event: ItineraryEvent) {
  const timestamp = getEventTimestamp(event.startsAt);
  if (timestamp === undefined) return 'Time not set';

  const options: Intl.DateTimeFormatOptions = {
    month: 'short', day: 'numeric', year: 'numeric', hour: 'numeric', minute: '2-digit', timeZoneName: 'short',
  };
  try {
    return new Intl.DateTimeFormat(undefined, { ...options, timeZone: event.timeZone }).format(timestamp);
  } catch (error) {
    if (!(error instanceof RangeError)) throw error;
    return new Intl.DateTimeFormat(undefined, { ...options, timeZone: 'UTC' }).format(timestamp);
  }
}

export function NextStepCard({ event }: { event?: ItineraryEvent }) {
  const { colors } = useAppTheme();

  return (
    <AppCard>
      <SectionHeader title="Next Step" />
      {event ? (
        <>
          <View style={styles.row}>
            <IconTile name={eventTypes[event.type].icon} />
            <View style={styles.details}>
              <Text style={[typography.badge, { color: colors.secondaryText }]}>{eventTypes[event.type].label}</Text>
              <Text style={[typography.card, { color: colors.text }]}>{event.title}</Text>
            </View>
          </View>
          <Text style={[typography.label, { color: colors.text }]}>{formatSchedule(event)}</Text>
          <Text style={[typography.body, { color: colors.secondaryText }]}>{event.location?.trim() || event.address?.trim() || 'Location not set'}</Text>
          {!!event.description?.trim() && <Text style={[typography.body, { color: colors.secondaryText }]}>{event.description}</Text>}
        </>
      ) : (
        <Text style={[typography.body, { color: colors.secondaryText }]}>No upcoming event with a scheduled time.</Text>
      )}
    </AppCard>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  details: { flex: 1, gap: spacing.xs },
});
