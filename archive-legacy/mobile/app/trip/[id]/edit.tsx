import { useLocalSearchParams, useRouter } from 'expo-router';
import { TripForm } from '../../../components/trips/TripForm';
import { TripNotFound } from '../../../components/trips/TripNotFound';
import { draftFromTrip } from '../../../components/trips/tripDraft';
import { useTrips } from '../../../hooks/useTrips';

export default function EditTripScreen() {
  const router = useRouter();
  const { id } = useLocalSearchParams<{ id: string }>();
  const { trips, updateTrip } = useTrips();
  const trip = trips.find(item => item.id === id);
  if (!trip) return <TripNotFound />;

  const destination = { pathname: '/trip/[id]' as const, params: { id: trip.id } };

  return (
    <TripForm
      key={trip.id}
      initial={draftFromTrip(trip)}
      onCancel={() => router.dismissTo(destination)}
      onSubmit={draft => {
        updateTrip(trip.id, draft);
        router.dismissTo(destination);
      }}
    />
  );
}
