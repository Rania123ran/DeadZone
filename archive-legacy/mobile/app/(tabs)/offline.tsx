import { useRouter } from 'expo-router';
import { StyleSheet, Text, View } from 'react-native';
import { ConnectionCard } from '../../components/offline/ConnectionCard';
import { OfflineCapabilitiesSection, OfflineReadinessSection, TravelInformationSection } from '../../components/offline/OfflineSections';
import { AppCard } from '../../components/ui/AppCard';
import { AppHeader } from '../../components/ui/AppHeader';
import { PrimaryButton } from '../../components/ui/PrimaryButton';
import { ScreenContainer } from '../../components/ui/ScreenContainer';
import { SectionHeader } from '../../components/ui/SectionHeader';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { usePendingQuestions } from '../../hooks/usePendingQuestions';
import { useTrips } from '../../hooks/useTrips';
import { summarizeDemoTrips } from '../../mocks/offlineReadiness';

export default function OfflineScreen() {
  const { colors } = useAppTheme();
  const router = useRouter();
  const { trips } = useTrips();
  const { questions } = usePendingQuestions();
  const summary = summarizeDemoTrips(trips);
  const queued = questions.filter(item => item.status === 'queued').length;
  const completed = questions.filter(item => item.status === 'completed').length;

  return (
    <ScreenContainer>
      <AppHeader title="Offline Center" subtitle="Stay prepared when connectivity disappears" />
      <ConnectionCard />
      <OfflineReadinessSection summary={summary} />
      <TravelInformationSection summary={summary} />
      <OfflineCapabilitiesSection />
      <AppCard>
        <SectionHeader title="Pending Requests" />
        <View style={styles.counts}>
          <Text style={[typography.label, { color: colors.text }]}>Queued demo questions: {queued}</Text>
          <Text style={[typography.label, { color: colors.text }]}>Completed demo questions: {completed}</Text>
        </View>
        <PrimaryButton label="View Pending Questions" onPress={() => router.push('/pending')} />
      </AppCard>
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({
  counts: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.md },
});
