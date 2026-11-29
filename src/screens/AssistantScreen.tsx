import React, { useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, KeyboardAvoidingView, Platform, Pressable, ScrollView, Share, StyleSheet, Text, TextInput, View } from 'react-native';
import { AlertTriangle, ArrowUp, ChevronDown, ChevronLeft, ChevronUp, MapPin, Mountain, RotateCcw, Share2, ThumbsDown, ThumbsUp } from 'lucide-react-native';
import { Colors } from '../theme/colors';
import { Radius, Space, Type } from '../theme/tokens';
import { Trip, ChatMessage, ConnectivityState, RouteCoordinate } from '../types';
import { askTravelAI } from '../services/aiService';

interface Props {
  trip: Trip;
  connectivity: ConnectivityState;
  simulation: boolean;
  draftQuestion: string;
  onDraftConsumed: () => void;
  messages: ChatMessage[];
  onUpdateMessages: (messages: ChatMessage[]) => void;
  onNavigateHome: () => void;
  onOpenLocationOnMap?: (title: string, coord: RouteCoordinate) => void;
}
const suggestions = [
  ['Fuel stops', 'Where is my next saved fuel stop?'],
  ['Route overview', 'What is my planned route?'],
  ['Medical support', 'Where is the nearest saved medical facility?'],
] as const;

export function AssistantScreen({ trip, connectivity, simulation, draftQuestion, onDraftConsumed, messages, onUpdateMessages, onNavigateHome, onOpenLocationOnMap }: Props) {
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sources, setSources] = useState<Record<string, boolean>>({});
  const [votes, setVotes] = useState<Record<string, 'up' | 'down' | undefined>>({});
  const list = useRef<ScrollView>(null);
  const lastQuestion = useRef('');
  const emergency = trip.facts.find(fact => /emergency|rescue|helpline/i.test(fact.title));

  useEffect(() => {
    if (!draftQuestion) return;
    const textToSend = draftQuestion;
    setInput(draftQuestion);
    onDraftConsumed();
    void send(textToSend);
  }, [draftQuestion, onDraftConsumed]);

  async function send(question = input) {
    const text = question.trim();
    if (!text || busy) return;
    lastQuestion.current = text;
    const updated = [...messages, { id: `user-${Date.now()}`, text, isUser: true }];
    onUpdateMessages(updated);
    setBusy(true);
    setInput('');
    setError(null);
    try {
      onUpdateMessages([...updated, await askTravelAI(text, trip, { online: connectivity === 'ONLINE' })]);
    } catch {
      setError('Could not open the trip references for this question. Try again.');
    } finally {
      setBusy(false);
    }
  }

  const filteredSuggestions = suggestions.filter(([label, query]) => {
    const lowerInput = input.trim().toLowerCase();
    if (!lowerInput) return true;
    return label.toLowerCase().includes(lowerInput) || query.toLowerCase().includes(lowerInput);
  });

  return (
    <KeyboardAvoidingView style={styles.root} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <View style={styles.header}>
        <Pressable accessibilityRole="button" accessibilityLabel="Home" style={styles.iconButton} onPress={onNavigateHome}><ChevronLeft color={Colors.lightText} size={23} /></Pressable>
        <View style={styles.avatar}><Mountain size={19} color={Colors.expeditionLime} /></View>
        <View style={styles.fill}>
          <Text style={Type.title}>Travel AI</Text>
          <Text style={Type.caption}>{simulation ? 'Preview · ' : ''}{connectivity === 'OFFLINE' ? 'Offline · trip references' : 'Trip references'}</Text>
        </View>
        <Pressable accessibilityRole="button" accessibilityLabel="Emergency information" style={styles.iconButton}
          onPress={() => Alert.alert('Emergency information', emergency?.text ?? 'No emergency contacts are listed for this trip.')}>
          <AlertTriangle color={Colors.redError} size={21} />
        </Pressable>
      </View>
      <ScrollView ref={list} style={styles.fill} contentContainerStyle={styles.messages} keyboardShouldPersistTaps="handled" onContentSizeChange={() => list.current?.scrollToEnd({ animated: false })}>
        {messages.length === 0 && <View style={styles.welcome}><Text style={Type.title}>Ask about your expedition</Text><Text style={Type.body}>Use the available trip references to check routes, stops and resources.</Text></View>}
        {messages.map(message => {
          const expanded = Boolean(sources[message.id]);
          return <View key={message.id} style={[styles.bubble, message.isUser ? styles.user : styles.assistant]}>
            {!message.isUser && message.modelName && (
              <View style={styles.badgeRow}>
                <Text style={styles.sourceBadgeText}>
                  {message.path === 'CLOUD' ? '☁️ Cloud' : '⚡ On-Device'} · {message.modelName}
                </Text>
              </View>
            )}
            <Text selectable style={styles.message}>{message.text}</Text>
            {!message.isUser && <>
              {message.citation?.quote && <>
                <Pressable accessibilityRole="button" accessibilityState={{ expanded }} style={styles.inline}
                  onPress={() => setSources(previous => ({ ...previous, [message.id]: !expanded }))}>
                  {expanded ? <ChevronUp color={Colors.slateText} size={17} /> : <ChevronDown color={Colors.slateText} size={17} />}
                  <Text style={Type.caption}>Trip reference quote</Text>
                </Pressable>
                {expanded && <Text selectable style={Type.body}>{message.citation.quote}</Text>}
              </>}
              {message.locationRef && <Pressable accessibilityRole="button" style={styles.inline} onPress={() => {
                const location = message.locationRef;
                if (location) onOpenLocationOnMap?.(location.title, location.coordinate);
              }}><MapPin size={17} color={Colors.expeditionLime} /><Text style={[Type.caption, styles.fill]}>{message.locationRef.title}</Text></Pressable>}
              <View style={styles.messageActions}>
                <Pressable accessibilityLabel="Helpful" accessibilityRole="button" accessibilityState={{ selected: votes[message.id] === 'up' }} style={styles.iconButton} onPress={() => setVotes(previous => ({ ...previous, [message.id]: previous[message.id] === 'up' ? undefined : 'up' }))}><ThumbsUp size={17} color={votes[message.id] === 'up' ? Colors.expeditionLime : Colors.slateText} /></Pressable>
                <Pressable accessibilityLabel="Not helpful" accessibilityRole="button" accessibilityState={{ selected: votes[message.id] === 'down' }} style={styles.iconButton} onPress={() => setVotes(previous => ({ ...previous, [message.id]: previous[message.id] === 'down' ? undefined : 'down' }))}><ThumbsDown size={17} color={votes[message.id] === 'down' ? Colors.expeditionLime : Colors.slateText} /></Pressable>
                <Pressable accessibilityLabel="Share reply" accessibilityRole="button" style={styles.iconButton} onPress={() => void Share.share({ message: message.text }).catch(() => Alert.alert('Share unavailable'))}><Share2 size={17} color={Colors.slateText} /></Pressable>
              </View>
            </>}
          </View>;
        })}
        {busy && <View accessibilityLiveRegion="polite" style={styles.inline}><ActivityIndicator size="small" color={Colors.expeditionLime} /><Text style={Type.body}>Reading trip references…</Text></View>}
        {error && <Pressable accessibilityRole="button" style={styles.inline} onPress={() => void send(lastQuestion.current)}><RotateCcw size={17} color={Colors.amberWarning} /><Text style={[Type.body, styles.fill]}>{error}</Text></Pressable>}
      </ScrollView>
      {filteredSuggestions.length > 0 && (
        <View>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.suggestions}>
            {filteredSuggestions.map(([label, query]) => (
              <Pressable key={label} accessibilityRole="button" style={styles.suggestion} onPress={() => void send(query)}>
                <Text style={Type.caption}>{label}</Text>
              </Pressable>
            ))}
          </ScrollView>
        </View>
      )}
      <View style={styles.composer}>
        <TextInput accessibilityLabel="Question" multiline value={input} onChangeText={setInput} placeholder="Ask a trip question" placeholderTextColor={Colors.slateText} style={styles.input} />
        <Pressable accessibilityRole="button" accessibilityLabel="Send question" disabled={busy || !input.trim()} onPress={() => void send()} style={[styles.send, (busy || !input.trim()) && styles.disabled]}><ArrowUp size={22} color={Colors.darkText} /></Pressable>
      </View>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: Colors.navy900 },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: Space.sm, paddingVertical: Space.sm, gap: Space.sm, borderBottomWidth: StyleSheet.hairlineWidth, borderColor: Colors.cardBorder },
  fill: { flex: 1 },
  iconButton: { minWidth: 44, minHeight: 44, alignItems: 'center', justifyContent: 'center' },
  avatar: { width: 36, height: 36, borderRadius: Radius.md, backgroundColor: Colors.expeditionLimeDark, alignItems: 'center', justifyContent: 'center' },
  messages: { padding: Space.lg, gap: Space.md },
  welcome: { gap: Space.sm, paddingVertical: Space.xl },
  bubble: { padding: Space.md, borderRadius: Radius.md, maxWidth: '94%' },
  user: { alignSelf: 'flex-end', backgroundColor: Colors.expeditionLimeDark },
  assistant: { alignSelf: 'flex-start', backgroundColor: Colors.cardBg },
  badgeRow: { marginBottom: 4, paddingHorizontal: 6, paddingVertical: 2, borderRadius: 6, backgroundColor: 'rgba(56, 189, 248, 0.12)', alignSelf: 'flex-start' },
  sourceBadgeText: { fontSize: 10, fontWeight: '800', color: Colors.skyBlue },
  message: { color: Colors.lightText, fontSize: 15, lineHeight: 23 },
  inline: { minHeight: 44, flexDirection: 'row', alignItems: 'center', gap: Space.sm },
  messageActions: { flexDirection: 'row', flexWrap: 'wrap' },
  suggestions: { flexDirection: 'row', gap: Space.sm, paddingHorizontal: Space.lg, paddingBottom: Space.sm, alignItems: 'center' },
  suggestion: { height: 36, justifyContent: 'center', paddingHorizontal: Space.md, borderRadius: 18, backgroundColor: Colors.cardBg, borderWidth: 1, borderColor: Colors.cardBorder },
  composer: { padding: Space.md, flexDirection: 'row', alignItems: 'flex-end', gap: Space.sm, borderTopWidth: StyleSheet.hairlineWidth, borderColor: Colors.cardBorder },
  input: { flex: 1, minHeight: 48, maxHeight: 120, color: Colors.lightText, backgroundColor: Colors.cardBg, borderRadius: Radius.md, paddingHorizontal: Space.md, paddingVertical: Space.sm, fontSize: 15 },
  send: { width: 48, height: 48, borderRadius: Radius.md, backgroundColor: Colors.expeditionLime, alignItems: 'center', justifyContent: 'center' },
  disabled: { opacity: 0.42 },
});
