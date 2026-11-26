import { useLocalSearchParams, useRouter } from 'expo-router';
import { Alert, StyleSheet, Text, View } from 'react-native';
import { AccommodationContent, EmergencyContactContent, ItineraryTimeline, TransportationContent, TripFact } from '../../components/trips/TripContent';
import { TripDetailSection } from '../../components/trips/TripDetailSection';
import { TripNotFound } from '../../components/trips/TripNotFound';
import { DemoNotice, TripControl, TripStatusBadge, transportIcon } from '../../components/trips/TripUi';
import { AppCard } from '../../components/ui/AppCard';
import { IconTile } from '../../components/ui/IconTile';
import { ScreenContainer } from '../../components/ui/ScreenContainer';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { useTrips } from '../../hooks/useTrips';
import { formatTripDate } from '../../utils/tripDates';

export default function TripDetailsScreen() {
  const router = useRouter();
  const { id } = useLocalSearchParams<{ id: string }>();
  const { trips, deleteTrip } = useTrips();
  const { colors } = useAppTheme();
  const trip = trips.find(item => item.id === id);
  if (!trip) return <TripNotFound />;

  const backToTrips = () => router.dismissTo({ pathname: '/trips', params: { category: trip.status } });
  const confirmDelete = () => {
    Alert.alert('Delete this demo trip?', `“${trip.name}” will be removed from this session.`, [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Delete', style: 'destructive', onPress: () => {
        backToTrips();
        deleteTrip(trip.id);
      } },
    ], { cancelable: true });
  };

  return (
    <ScreenContainer>
      <TripControl label="Back to My Trips" icon="arrow-back" onPress={backToTrips} />
      <AppCard variant="hero">
        <View style={styles.row}>
          <IconTile name={trip.transportation ? transportIcon[trip.transportation.type] : 'map-outline'} variant="hero" />
          <TripStatusBadge status={trip.status} />
        </View>
        <Text accessibilityRole="header" style={[typography.page, { color: colors.onHero }]}>{trip.name}</Text>
        <Text style={[typography.card, { color: colors.onHeroSecondary }]}>
          {trip.departureCity || 'Departure not set'} → {trip.destinationCity || 'Destination not set'}
        </Text>
        <Text style={[typography.label, { color: colors.onHeroSecondary }]}>
          {formatTripDate(trip.departureDate)}{trip.returnDate ? ` – ${formatTripDate(trip.returnDate)}` : ''}
        </Text>
      </AppCard>
      <DemoNotice />
      <View style={styles.row}>
        <TripControl label="Edit" icon="pencil-outline" onPress={() => router.push({ pathname: '/trip/[id]/edit', params: { id: trip.id } })} />
        <TripControl label="Delete" icon="trash-outline" danger onPress={confirmDelete} />
      </View>
      <TripDetailSection title="Overview">
        <TripFact label="Planned itinerary stages" value={String(trip.itinerary.length)} />
        <TripFact label="Trip notes" value={trip.notes || 'No notes added'} />
      </TripDetailSection>
      <TripDetailSection title="Itinerary Timeline"><ItineraryTimeline itinerary={trip.itinerary} /></TripDetailSection>
      <TripDetailSection title="Transportation"><TransportationContent transportation={trip.transportation} /></TripDetailSection>
      <TripDetailSection title="Accommodation"><AccommodationContent accommodation={trip.accommodation} /></TripDetailSection>
      <TripDetailSection title="Emergency Contact">
        <EmergencyContactContent contacts={trip.emergencyContacts} />
        <TripControl label="Open Emergency Center" icon="shield-outline" onPress={() => router.push({ pathname: '/emergency', params: { tripId: trip.id } })} />
      </TripDetailSection>
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({ row: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: spacing.md } });
