import { useRouter } from 'expo-router';
import { TripForm } from '../../components/trips/TripForm';
import { useTrips } from '../../hooks/useTrips';

export default function CreateTripScreen() {
  const router = useRouter();
  const { addTrip } = useTrips();

  return (
    <TripForm
      onCancel={() => router.canGoBack() ? router.back() : router.replace('/trips')}
      onSubmit={draft => {
        const trip = addTrip(draft);
        router.dismissTo({ pathname: '/trips', params: { category: trip.status } });
      }}
    />
  );
}
