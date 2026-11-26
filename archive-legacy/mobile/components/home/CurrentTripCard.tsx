import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { Trip, TripStatus } from '../../types/travel';
import { formatTripDate } from '../../utils/tripDates';
import { AppCard } from '../ui/AppCard';
import { PrimaryButton } from '../ui/PrimaryButton';
import { StatusBadge } from '../ui/StatusBadge';

const statuses: Record<TripStatus, { label: string; tone: StatusTone }> = {
  upcoming: { label: 'Upcoming', tone: 'neutral' },
  active: { label: 'Active', tone: 'success' },
  completed: { label: 'Completed', tone: 'neutral' },
};

export function CurrentTripCard({ trip, onViewTrip }: { trip: Trip; onViewTrip?: () => void }) {
  const { colors } = useAppTheme();
  const status = statuses[trip.status];

  return (
    <AppCard variant="hero">
      <View style={styles.summary}>
        <Text accessibilityRole="header" style={[typography.label, { color: colors.onHeroSecondary }]}>Current Trip</Text>
        <StatusBadge label={status.label} tone={status.tone} />
      </View>
      <Text style={[typography.section, { color: colors.onHero }]}>{trip.name}</Text>
      <View style={[styles.route, { borderColor: colors.heroBorder }]}>
        <View style={styles.column}>
          <Text style={[typography.badge, { color: colors.onHeroSecondary }]}>From</Text>
          <Text style={[typography.card, { color: colors.onHero }]}>{trip.departureCity?.trim() || 'Not set'}</Text>
        </View>
        <Ionicons name="arrow-forward" size={18} color={colors.heroAccent} />
        <View style={styles.column}>
          <Text style={[typography.badge, { color: colors.onHeroSecondary }]}>To</Text>
          <Text style={[typography.card, { color: colors.onHero }]}>{trip.destinationCity?.trim() || 'Not set'}</Text>
        </View>
      </View>
      <View style={styles.dates}>
        <View style={styles.column}>
          <Text style={[typography.badge, { color: colors.onHeroSecondary }]}>Departure</Text>
          <Text style={[typography.label, { color: colors.onHero }]}>{formatTripDate(trip.departureDate)}</Text>
        </View>
        {trip.returnDate && (
          <View style={styles.column}>
            <Text style={[typography.badge, { color: colors.onHeroSecondary }]}>Return</Text>
            <Text style={[typography.label, { color: colors.onHero }]}>{formatTripDate(trip.returnDate)}</Text>
          </View>
        )}
      </View>
      {onViewTrip ? <PrimaryButton label="View Trip" onPress={onViewTrip} /> : (
        <>
          <PrimaryButton label="View Trip" disabled />
          <Text style={[typography.badge, { color: colors.onHeroSecondary, textAlign: 'center' }]}>Dashboard preview only</Text>
        </>
      )}
    </AppCard>
  );
}

const styles = StyleSheet.create({
  summary: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: spacing.sm },
  route: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, borderTopWidth: 1, borderBottomWidth: 1, paddingVertical: spacing.md },
  dates: { flexDirection: 'row', gap: spacing.md },
  column: { flex: 1, gap: spacing.xs },
});
