import { useRouter } from 'expo-router';
import { useRef, useState } from 'react';
import { FlatList, KeyboardAvoidingView, Platform, StyleSheet, Text, View } from 'react-native';
import type { NativeScrollEvent, NativeSyntheticEvent } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { ChatEmptyState } from '../../components/chat/ChatEmptyState';
import { ChatHeader } from '../../components/chat/ChatHeader';
import { ChatInput } from '../../components/chat/ChatInput';
import { ChatMessageBubble } from '../../components/chat/ChatMessageBubble';
import { TypingIndicator } from '../../components/chat/TypingIndicator';
import { AppCard } from '../../components/ui/AppCard';
import { PrimaryButton } from '../../components/ui/PrimaryButton';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { useDemoChat } from '../../hooks/useDemoChat';
import { useTrips } from '../../hooks/useTrips';
import { getCurrentTrip } from '../../services/homeDashboard';
import type { ChatMessage } from '../../types/chat';

export default function AssistantScreen() {
  const router = useRouter();
  const { colors } = useAppTheme();
  const { trips } = useTrips();
  const [selectedId, setSelectedId] = useState(() => getCurrentTrip(trips)?.id ?? null);
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const chat = useDemoChat();
  const list = useRef<FlatList<ChatMessage>>(null);
  const nearEnd = useRef(true);
  const viewportHeight = useRef(0);
  const contentHeight = useRef(0);
  const selectedTrip = trips.find(trip => trip.id === selectedId);
  const key = selectedTrip?.id ?? 'without-trip';
  const draft = drafts[key] ?? '';
  const { messages, failed } = chat.getThread(key);
  const busy = chat.pendingThread !== null;

  function setDraft(text: string) {
    setDrafts(previous => ({ ...previous, [key]: text }));
  }

  function scrollToLatest() {
    if (messages.length && nearEnd.current && viewportHeight.current > 0) {
      list.current?.scrollToOffset({ offset: Math.max(0, contentHeight.current - viewportHeight.current), animated: false });
    }
  }

  function finishScrolling({ nativeEvent: { contentOffset, contentSize, layoutMeasurement } }: NativeSyntheticEvent<NativeScrollEvent>) {
    nearEnd.current = contentSize.height - contentOffset.y - layoutMeasurement.height < 100;
  }

  function send(question: string, clearDraft = false) {
    const context = selectedTrip ? { trip: selectedTrip, origin: selectedTrip.origin } : undefined;
    if (!chat.send(key, question, context)) return;
    nearEnd.current = true;
    if (clearDraft) setDraft('');
  }

  return (
    <SafeAreaView edges={['top', 'left', 'right']} style={[styles.screen, { backgroundColor: colors.surface }]}>
      <KeyboardAvoidingView style={styles.screen} behavior={Platform.OS === 'ios' ? 'padding' : 'height'}>
        <ChatHeader trips={trips} trip={selectedTrip} onOpenPending={() => router.push('/pending')} onSelect={tripId => {
          nearEnd.current = true;
          setSelectedId(tripId);
        }} />
        <FlatList
          key={key}
          ref={list}
          accessibilityLabel="Conversation"
          data={messages}
          keyExtractor={message => message.id}
          renderItem={({ item }) => <ChatMessageBubble message={item} />}
          ItemSeparatorComponent={MessageGap}
          ListEmptyComponent={<ChatEmptyState hasTrip={!!selectedTrip} onQuestion={send} busy={busy} />}
          ListFooterComponent={chat.pendingThread === key ? <TypingIndicator /> : failed ? (
            <View style={styles.error}>
              <AppCard>
                <Text accessibilityLiveRegion="polite" style={[typography.body, { color: colors.statuses.error.text }]}>
                  The demo assistant couldn’t respond. Try again.
                </Text>
                {busy ? <PrimaryButton label="Retry response" disabled /> : (
                  <PrimaryButton label="Retry response" onPress={() => {
                    nearEnd.current = true;
                    chat.retry(key, failed);
                  }} />
                )}
              </AppCard>
            </View>
          ) : undefined}
          onContentSizeChange={(_, height) => {
            contentHeight.current = height;
            scrollToLatest();
          }}
          onLayout={({ nativeEvent: { layout } }) => {
            viewportHeight.current = layout.height;
            scrollToLatest();
          }}
          onScrollBeginDrag={() => { nearEnd.current = false; }}
          onScrollEndDrag={finishScrolling}
          onMomentumScrollBegin={() => { nearEnd.current = false; }}
          onMomentumScrollEnd={finishScrolling}
          keyboardShouldPersistTaps="handled"
          keyboardDismissMode="on-drag"
          style={[styles.list, { backgroundColor: colors.background }]}
          contentContainerStyle={styles.messages}
        />
        <ChatInput value={draft} onChange={setDraft} onSend={() => send(draft, true)} sending={busy} />
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

function MessageGap() {
  return <View style={styles.gap} />;
}

const styles = StyleSheet.create({
  screen: { flex: 1 },
  list: { flex: 1 },
  messages: { width: '100%', maxWidth: 680, alignSelf: 'center', padding: spacing.lg },
  gap: { height: spacing.lg },
  error: { marginTop: spacing.md },
});
