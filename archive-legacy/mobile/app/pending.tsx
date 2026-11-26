import { useRouter } from 'expo-router';
import { useState } from 'react';
import { Alert, Pressable, StyleSheet, Text, View } from 'react-native';
import { PendingQuestionCard } from '../components/pending/PendingQuestionCard';
import { DemoNotice, TripControl } from '../components/trips/TripUi';
import { AppCard } from '../components/ui/AppCard';
import { AppHeader } from '../components/ui/AppHeader';
import { EmptyState } from '../components/ui/EmptyState';
import { ScreenContainer } from '../components/ui/ScreenContainer';
import { radius, spacing, typography } from '../constants/theme';
import { useAppTheme } from '../hooks/useAppTheme';
import { usePendingQuestions } from '../hooks/usePendingQuestions';
import { useTrips } from '../hooks/useTrips';
import type { PendingQuestion } from '../types/offline';

const filters = [
  { value: 'all', label: 'All', empty: 'No pending questions.' },
  { value: 'queued', label: 'Queued', empty: 'No queued questions.' },
  { value: 'completed', label: 'Completed', empty: 'No completed questions yet.' },
  { value: 'failed', label: 'Failed', empty: 'No failed questions.' },
] as const;

export default function PendingQuestionsScreen() {
  const { colors } = useAppTheme();
  const router = useRouter();
  const { trips } = useTrips();
  const { questions, remove, retryDemo } = usePendingQuestions();
  const [filter, setFilter] = useState<(typeof filters)[number]>(filters[0]);
  const [expanded, setExpanded] = useState<string | null>(null);
  const visible = questions.filter(item => filter.value === 'all' || item.status === filter.value);

  function confirmRemove(item: PendingQuestion) {
    Alert.alert('Remove this demo question?', 'It will be removed from the queue for this session.', [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Remove', style: 'destructive', onPress: () => {
        setExpanded(previous => previous === item.id ? null : previous);
        remove(item.id);
      } },
    ], { cancelable: true });
  }

  return (
    <ScreenContainer>
      <TripControl label="Back" icon="arrow-back" onPress={() => router.canGoBack() ? router.back() : router.dismissTo('/offline')} />
      <AppHeader title="Pending Questions" subtitle="Questions saved for later processing" />
      <DemoNotice />
      <View style={styles.filters} accessibilityRole="radiogroup" accessibilityLabel="Question status filters">
        {filters.map(option => {
          const checked = filter.value === option.value;
          return (
            <Pressable
              key={option.value} accessibilityRole="radio" accessibilityLabel={option.label} accessibilityState={{ checked }}
              onPress={() => setFilter(option)}
              style={[styles.filter, { borderColor: checked ? colors.action : colors.border, backgroundColor: checked ? colors.selected : colors.surface }]}
            >
              <Text style={[typography.label, { color: checked ? colors.action : colors.text }]}>{option.label}</Text>
            </Pressable>
          );
        })}
      </View>
      {visible.length ? (
        <View style={styles.cards}>
          {visible.map(item => (
            <PendingQuestionCard
              key={item.id} item={item} tripName={trips.find(trip => trip.id === item.tripId)?.name} expanded={expanded === item.id}
              onToggle={() => setExpanded(previous => previous === item.id ? null : item.id)}
              onRemove={() => confirmRemove(item)}
              onRetry={() => {
                setFilter(filters[0]);
                retryDemo(item.id);
              }}
            />
          ))}
        </View>
      ) : (
        <AppCard><EmptyState icon="file-tray-outline" title={filter.empty} description="Questions in this category will appear here." /></AppCard>
      )}
      <TripControl label="Return to AI Assistant" icon="chatbubbles-outline" onPress={() => router.dismissTo('/assistant')} />
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({
  filters: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  filter: {
    flexGrow: 1, minHeight: 48, justifyContent: 'center', alignItems: 'center',
    paddingHorizontal: spacing.md, paddingVertical: spacing.sm, borderWidth: 1, borderRadius: radius.control,
  },
  cards: { gap: spacing.md },
});
