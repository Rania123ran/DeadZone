import { useRouter } from 'expo-router';
import { AppCard } from '../ui/AppCard';
import { EmptyState } from '../ui/EmptyState';
import { PrimaryButton } from '../ui/PrimaryButton';

export function HomeEmptyState() {
  const router = useRouter();

  return (
    <AppCard>
      <EmptyState
        icon="compass-outline"
        title="No trips yet"
        description="Prepare your trip details before you leave so you can access them when you go offline."
      />
      <PrimaryButton label="Create Your First Trip" onPress={() => router.push('/trip/create')} />
    </AppCard>
  );
}
