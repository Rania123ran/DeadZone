import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { suggestedQuestions } from '../../mocks/chatResponses';
import { AppCard } from '../ui/AppCard';
import { EmptyState } from '../ui/EmptyState';
import { SectionHeader } from '../ui/SectionHeader';

export function SuggestedQuestionCard({ question, onPress, disabled }: { question: string; onPress: () => void; disabled: boolean }) {
  const { colors } = useAppTheme();

  return (
    <Pressable
      accessibilityRole="button" accessibilityLabel={question} accessibilityState={{ disabled }} disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [styles.question, { borderColor: colors.border, backgroundColor: pressed ? colors.selected : colors.surface, opacity: disabled ? 0.55 : 1 }]}
    >
      <Text style={[typography.label, styles.copy, { color: colors.text }]}>{question}</Text>
      <Ionicons name="arrow-up-outline" size={18} color={colors.action} />
    </Pressable>
  );
}

export function ChatEmptyState({ hasTrip, onQuestion, busy }: { hasTrip: boolean; onQuestion: (question: string) => void; busy: boolean }) {
  const { colors } = useAppTheme();
  const router = useRouter();

  return (
    <View style={styles.empty}>
      <AppCard>
        <EmptyState
          icon="sparkles-outline"
          title="How can I help with your journey?"
          description="Ask questions about your itinerary, transportation, accommodation, and travel information."
        />
        {!hasTrip && (
          <View style={[styles.notice, { backgroundColor: colors.surfaceSubtle }]}>
            <Text style={[typography.label, { color: colors.secondaryText }]}>Select a trip above or create a demo trip to use trip information.</Text>
            <Pressable accessibilityRole="button" onPress={() => router.navigate('/trips')} style={styles.link}>
              <Text style={[typography.label, { color: colors.action }]}>Open My Trips</Text>
            </Pressable>
          </View>
        )}
      </AppCard>
      <SectionHeader title="Suggested questions" />
      <View style={styles.questions}>
        {suggestedQuestions.map(question => (
          <SuggestedQuestionCard key={question} question={question} onPress={() => onQuestion(question)} disabled={busy} />
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  empty: { gap: spacing.lg },
  questions: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  question: {
    flexDirection: 'row', alignItems: 'center', flexBasis: '45%', flexGrow: 1,
    gap: spacing.sm, minHeight: 58, padding: spacing.md, borderWidth: 1, borderRadius: radius.control,
  },
  copy: { flex: 1 },
  notice: { borderRadius: radius.control, padding: spacing.md },
  link: { minHeight: 48, justifyContent: 'center', alignSelf: 'flex-start' },
});
