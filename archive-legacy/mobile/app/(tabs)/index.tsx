import { useRouter } from 'expo-router';
import { useMemo, useState } from 'react';
import { ActivityIndicator, Text } from 'react-native';
import { CurrentTripCard } from '../../components/home/CurrentTripCard';
import { HomeEmptyState } from '../../components/home/HomeEmptyState';
import { HomeHeader } from '../../components/home/HomeHeader';
import { NextStepCard } from '../../components/home/NextStepCard';
import { OfflineReadinessCard } from '../../components/home/OfflineReadinessCard';
import { QuickActionsGrid } from '../../components/home/QuickActionsGrid';
import { TravelAlertsCard } from '../../components/home/TravelAlertsCard';
import { DemoNotice } from '../../components/trips/TripUi';
import { AppCard } from '../../components/ui/AppCard';
import { EmptyState } from '../../components/ui/EmptyState';
import { PrimaryButton } from '../../components/ui/PrimaryButton';
import { ScreenContainer } from '../../components/ui/ScreenContainer';
import { demoDashboardProvider } from '../../constants/demoDashboard';
import { typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { useHomeDashboard } from '../../hooks/useHomeDashboard';
import { useTrips } from '../../hooks/useTrips';
import { createSessionDashboardProvider, getCurrentTrip, getNextStep, getTravelAlerts } from '../../services/homeDashboard';

function Dashboard({ demo, onToggleDemo }: { demo: boolean; onToggleDemo?: () => void }) {
  const { colors } = useAppTheme();
  const router = useRouter();
  const { trips } = useTrips();
  const sessionProvider = useMemo(() => createSessionDashboardProvider(trips.filter(trip => trip.origin === 'session')), [trips]);
  const { state, retry } = useHomeDashboard(demo ? demoDashboardProvider : sessionProvider);
  const data = state.status === 'ready' ? state.data : undefined;
  const trip = data ? getCurrentTrip(data.trips) : undefined;

  return (
    <ScreenContainer>
      <HomeHeader connection={data?.connection ?? 'not-checked'} demo={demo} onToggleDemo={onToggleDemo} />
      {state.status === 'loading' && (
        <AppCard>
          <ActivityIndicator size="large" color={colors.action} accessibilityLabel="Loading dashboard" />
          <Text accessibilityLiveRegion="polite" style={[typography.label, { color: colors.secondaryText, textAlign: 'center' }]}>
            Loading trips…
          </Text>
        </AppCard>
      )}
      {state.status === 'error' && (
        <AppCard>
          <EmptyState icon="alert-circle-outline" title="Couldn’t load your trips" description="Try loading the dashboard again." />
          <PrimaryButton label="Try Again" onPress={retry} />
        </AppCard>
      )}
      {data && (
        <>
          {trip ? (
            <>
              {!demo && <DemoNotice />}
              <CurrentTripCard trip={trip} onViewTrip={demo ? undefined : () => router.push({ pathname: '/trip/[id]', params: { id: trip.id } })} />
              {trip.status !== 'completed' && <NextStepCard event={getNextStep(trip.itinerary, Date.now())} />}
            </>
          ) : <HomeEmptyState />}
          <OfflineReadinessCard readiness={data.readiness} />
        </>
      )}
      <QuickActionsGrid />
      {trip && <TravelAlertsCard alerts={getTravelAlerts(trip)} />}
    </ScreenContainer>
  );
}

export default function HomeScreen() {
  const [demo, setDemo] = useState(false);

  return (
    <Dashboard
      key={demo ? 'demo' : 'saved'}
      demo={demo}
      onToggleDemo={__DEV__ ? () => setDemo(previous => !previous) : undefined}
    />
  );
}
