import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { DemoTrip } from '../../mocks/trips';
import { formatTripDate } from '../../utils/tripDates';
import { AppCard } from '../ui/AppCard';
import { IconTile } from '../ui/IconTile';
import { transportIcon, tripStatusLabel, TripStatusBadge } from './TripUi';

export function TripListCard({ trip, onPress }: { trip: DemoTrip; onPress: () => void }) {
  const { colors } = useAppTheme();
  const route = `${trip.departureCity || 'Departure not set'} → ${trip.destinationCity || 'Destination not set'}`;
  const dates = `${formatTripDate(trip.departureDate)}${trip.returnDate ? ` – ${formatTripDate(trip.returnDate)}` : ''}`;

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`View details for ${trip.name}`}
      accessibilityHint={`${tripStatusLabel[trip.status]}. ${route}. ${dates}.`}
      style={({ pressed }) => ({ opacity: pressed ? 0.77 : 1 })}
      onPress={onPress}
    >
      <AppCard>
        <View style={styles.top}>
          <IconTile name={trip.transportation ? transportIcon[trip.transportation.type] : 'map-outline'} />
          <View style={styles.title}>
            <Text style={[typography.card, { color: colors.text }]}>{trip.name}</Text>
            <Text style={[typography.label, { color: colors.secondaryText }]}>{route}</Text>
          </View>
        </View>
        <Text style={[typography.body, { color: colors.secondaryText }]}>{dates}</Text>
        <View style={styles.badges}>
          <TripStatusBadge status={trip.status} />
          <Text style={[typography.badge, { color: colors.secondaryText }]}>{trip.origin === 'sample' ? 'Sample trip' : 'Session demo'}</Text>
        </View>
        <View style={[styles.footer, { borderTopColor: colors.border }]}>
          <Text style={[typography.label, { color: colors.action }]}>View Details</Text>
          <Ionicons name="arrow-forward" size={18} color={colors.action} />
        </View>
      </AppCard>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  top: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  title: { flex: 1, gap: spacing.xs },
  badges: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: spacing.md },
  footer: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', borderTopWidth: 1, paddingTop: spacing.md },
});
