import { useLocalSearchParams, useRouter } from 'expo-router';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { DemoNotice, tripStatuses, tripStatusLabel } from '../../components/trips/TripUi';
import { TripListCard } from '../../components/trips/TripListCard';
import { AppCard } from '../../components/ui/AppCard';
import { AppHeader } from '../../components/ui/AppHeader';
import { EmptyState } from '../../components/ui/EmptyState';
import { PrimaryButton } from '../../components/ui/PrimaryButton';
import { ScreenContainer } from '../../components/ui/ScreenContainer';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { useTrips } from '../../hooks/useTrips';

export default function TripsScreen() {
  const { colors } = useAppTheme();
  const { trips } = useTrips();
  const router = useRouter();
  const { category } = useLocalSearchParams<{ category?: string }>();
  const selected = tripStatuses.find(status => status === category) ?? 'active';
  const visibleTrips = trips.filter(trip => trip.status === selected);
  const createTrip = () => router.push('/trip/create');

  return (
    <ScreenContainer>
      <AppHeader title="My Trips" subtitle="Plan and manage your journeys" />
      <DemoNotice />
      <PrimaryButton label="Add Trip" onPress={createTrip} />
      <View accessibilityRole="radiogroup" accessibilityLabel="Trip categories" style={styles.categories}>
        {tripStatuses.map(status => {
          const checked = status === selected;
          const count = trips.filter(trip => trip.status === status).length;
          return (
            <Pressable
              key={status}
              accessibilityRole="radio"
              accessibilityLabel={tripStatusLabel[status]}
              accessibilityState={{ checked }}
              onPress={() => router.setParams({ category: status })}
              style={[styles.category, {
                borderColor: checked ? colors.action : colors.border,
                backgroundColor: checked ? colors.selected : colors.surface,
              }]}
            >
              <Text style={[typography.label, styles.center, { color: checked ? colors.action : colors.text }]}>
                {tripStatusLabel[status]}
              </Text>
              <Text style={[typography.badge, { color: colors.secondaryText }]}>{count}</Text>
            </Pressable>
          );
        })}
      </View>
      {visibleTrips.length > 0 ? (
        <View style={styles.list}>
          {visibleTrips.map(trip => <TripListCard key={trip.id} trip={trip} onPress={() => router.push({ pathname: '/trip/[id]', params: { id: trip.id } })} />)}
        </View>
      ) : (
        <AppCard>
          <EmptyState
            icon="map-outline"
            title={trips.length === 0 ? 'No trips yet.' : `No ${selected} trips`}
            description="Add a demo trip to plan a journey for this session."
          />
        </AppCard>
      )}
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({
  categories: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  category: {
    flexGrow: 1, minWidth: 76, minHeight: 48, alignItems: 'center', justifyContent: 'center',
    borderWidth: 1, borderRadius: radius.control, paddingHorizontal: spacing.sm, paddingVertical: spacing.sm,
  },
  center: { textAlign: 'center' },
  list: { gap: spacing.md },
});
