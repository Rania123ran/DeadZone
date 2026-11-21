import { useRouter } from 'expo-router';
import { AppCard } from '../ui/AppCard';
import { EmptyState } from '../ui/EmptyState';
import { PrimaryButton } from '../ui/PrimaryButton';
import { ScreenContainer } from '../ui/ScreenContainer';

export function TripNotFound() {
  const router = useRouter();

  return (
    <ScreenContainer>
      <AppCard>
        <EmptyState icon="map-outline" title="Trip not found" description="This demo trip is unavailable in the current session." />
        <PrimaryButton label="Back to My Trips" onPress={() => router.dismissTo('/trips')} />
      </AppCard>
    </ScreenContainer>
  );
}
