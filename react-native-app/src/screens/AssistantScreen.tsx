import React, { useState, useRef, useEffect } from 'react';
import {
  View,
  Text,
  StyleSheet,
  ScrollView,
  TextInput,
  TouchableOpacity,
  KeyboardAvoidingView,
  Platform,
  Alert,
} from 'react-native';
import { Colors } from '../theme/colors';
import { Trip, ChatMessage, ConnectivityState } from '../types';
import { askTravelAI } from '../services/aiService';
import { GradientSurface } from '../components/GradientSurface';

interface Props {
  trip: Trip;
  connectivity: ConnectivityState;
  messages: ChatMessage[];
  onUpdateMessages: (messages: ChatMessage[]) => void;
  onNavigateHome: () => void;
  onOpenLocationOnMap?: (title: string, coord: { latitude: number; longitude: number }) => void;
}

export const AssistantScreen: React.FC<Props> = ({
  trip,
  connectivity,
  messages,
  onUpdateMessages,
  onNavigateHome,
  onOpenLocationOnMap,
}) => {
  // Initialize with welcome message if empty for this trip
  useEffect(() => {
    if (messages.length === 0) {
      const initialWelcome: ChatMessage = {
        id: `welcome-${trip.id}`,
        isUser: false,
        text: `Hello! I am your DeadZone Co-Pilot for ${trip.title}. All fuel points, emergency checkpoints, AMS medical advisories, and mountain pass notes are loaded in your local encrypted offline vault. How can I assist your expedition?`,
        path: connectivity === 'ONLINE' ? 'CLOUD' : 'OFFLINE_VAULT',
        modelName: connectivity === 'ONLINE' ? 'Cloud Grounded · gemini-2.5-flash' : 'On-Device Gemini Nano · Offline Vault',
      };
      onUpdateMessages([initialWelcome]);
    }
  }, [trip.id]);

  const [inputQuery, setInputQuery] = useState('');
  const [isThinking, setIsThinking] = useState(false);
  const [expandedSources, setExpandedSources] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState<Record<string, 'up' | 'down'>>({});
  const scrollViewRef = useRef<ScrollView>(null);

  const sampleQueries = [
    'Where is my next saved fuel stop?',
    `What is my planned route from ${trip.origin.split(',')[0]} to ${trip.destination.split(',')[0]}?`,
    'What are the key mountain passes on this trip?',
    'Where is the nearest medical facility?',
    'What emergency contacts do I have saved?',
  ];

  const handleSend = async (textToSend?: string) => {
    const q = (textToSend ?? inputQuery).trim();
    if (!q || isThinking) return;

    const userMsg: ChatMessage = {
      id: `user-${Date.now()}`,
      isUser: true,
      text: q,
    };

    const updated = [...messages, userMsg];
    onUpdateMessages(updated);
    setInputQuery('');
    setIsThinking(true);

    setTimeout(() => {
      scrollViewRef.current?.scrollToEnd({ animated: true });
    }, 100);

    try {
      const response = await askTravelAI(q, trip, {
        online: connectivity === 'ONLINE',
      });
      onUpdateMessages([...updated, response]);
    } catch {
      onUpdateMessages([
        ...updated,
        {
          id: `err-${Date.now()}`,
          isUser: false,
          text: 'Unable to process query. Local trip data is safe in offline vault.',
          path: 'OFFLINE_VAULT',
        },
      ]);
    } finally {
      setIsThinking(false);
      setTimeout(() => {
        scrollViewRef.current?.scrollToEnd({ animated: true });
      }, 150);
    }
  };

  const toggleSource = (msgId: string) => {
    setExpandedSources((prev) => ({ ...prev, [msgId]: !prev[msgId] }));
  };

  const handleAction = (type: string, msg: ChatMessage) => {
    switch (type) {
      case 'copy':
        Alert.alert('Copied', 'Co-Pilot answer copied to clipboard.');
        break;
      case 'up':
        setFeedback((prev) => ({ ...prev, [msg.id]: prev[msg.id] === 'up' ? undefined! : 'up' }));
        break;
      case 'down':
        setFeedback((prev) => ({ ...prev, [msg.id]: prev[msg.id] === 'down' ? undefined! : 'down' }));
        break;
      case 'listen':
        Alert.alert('Audio Guidance', 'Reading answer aloud via tactile voice synthesis.');
        break;
      case 'refresh':
        handleSend('Re-synthesize latest checkpoint facts');
        break;
      case 'share':
        Alert.alert('Share', `${msg.text}\n\n— DeadZone Co-Pilot`);
        break;
    }
  };

  return (
    <KeyboardAvoidingView
      style={styles.container}
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      keyboardVerticalOffset={Platform.OS === 'ios' ? 90 : 0}
    >
      {/* 1. TOP BAR */}
      <View style={styles.topBar}>
        <View style={styles.topBarLeft}>
          <TouchableOpacity onPress={onNavigateHome} style={styles.backBtn}>
            <Text style={styles.backBtnText}>‹</Text>
          </TouchableOpacity>

          <View style={styles.orb}>
            <View style={styles.orbInner} />
          </View>

          <View>
            <Text style={styles.screenTitle}>Travel AI Co-Pilot</Text>
            <Text style={styles.routeHeaderLabel}>
              {trip.origin.split(',')[0]} → {trip.destination.split(',')[0]}
            </Text>
          </View>
        </View>

        <View style={styles.topBarRight}>
          <View
            style={[
              styles.connBadge,
              connectivity === 'ONLINE' ? styles.connBadgeOnline : styles.connBadgeOffline,
            ]}
          >
            <Text
              style={[
                styles.connBadgeText,
                { color: connectivity === 'ONLINE' ? Colors.emeraldGreen : Colors.amberWarning },
              ]}
            >
              {connectivity === 'ONLINE' ? 'Cloud Grounded' : 'On-Device Nano'}
            </Text>
          </View>

          <TouchableOpacity
            style={styles.sosBtn}
            onPress={() => Alert.alert('Emergency SOS', 'BRO Deepak: 01902-252251\nLadakh Police: 112')}
          >
            <Text style={styles.sosText}>🚨</Text>
          </TouchableOpacity>
        </View>
      </View>

      {/* 2. CHAT STREAM (Persistent across tab switches) */}
      <ScrollView
        ref={scrollViewRef}
        style={styles.chatScroll}
        contentContainerStyle={styles.chatContent}
      >
        {messages.map((msg) => {
          if (msg.isUser) {
            return (
              <View key={msg.id} style={styles.userRow}>
                <View style={styles.userBubble}>
                  <Text style={styles.userText}>{msg.text}</Text>
                </View>
              </View>
            );
          }

          const hasSource = Boolean(msg.citation?.quote);
          const isSourceOpen = Boolean(expandedSources[msg.id]);
          const currentVote = feedback[msg.id];

          return (
            <View key={msg.id} style={styles.aiRow}>
              <View style={styles.aiOrbAvatar}>
                <View style={styles.aiOrbCore} />
              </View>

              <View style={styles.aiMessageWrapper}>
                <GradientSurface style={styles.aiBubble}>
                  <Text style={styles.aiText}>{msg.text}</Text>

                  {/* Engine Badge */}
                  {msg.modelName && (
                    <View style={styles.statusChip}>
                      <Text style={styles.statusChipText}>{msg.modelName}</Text>
                    </View>
                  )}

                  {/* Collapsible Source Citation */}
                  {hasSource && (
                    <View style={styles.sourceContainer}>
                      <TouchableOpacity
                        style={styles.sourceToggle}
                        onPress={() => toggleSource(msg.id)}
                      >
                        <Text style={styles.sourceToggleText}>
                          {isSourceOpen ? 'Hide Verified Vault Source ▲' : 'View Verified Vault Source ▼'}
                        </Text>
                      </TouchableOpacity>

                      {isSourceOpen && (
                        <View style={styles.sourceBox}>
                          <Text style={styles.sourceQuote}>"{msg.citation?.quote}"</Text>
                        </View>
                      )}
                    </View>
                  )}

                  {/* Location card */}
                  {msg.locationRef && (
                    <View style={styles.locCard}>
                      <Text style={styles.locTitle}>📍 {msg.locationRef.title}</Text>
                      <TouchableOpacity
                        style={styles.locMapBtn}
                        onPress={() => onOpenLocationOnMap?.(msg.locationRef!.title, msg.locationRef!.coordinate)}
                      >
                        <Text style={styles.locMapText}>Topo Map</Text>
                      </TouchableOpacity>
                    </View>
                  )}
                </GradientSurface>

                {/* Interactive Action Row */}
                <View style={styles.actionRow}>
                  <TouchableOpacity onPress={() => handleAction('copy', msg)} style={styles.actionIconBtn}>
                    <Text style={styles.actionIcon}>📋</Text>
                  </TouchableOpacity>
                  <TouchableOpacity onPress={() => handleAction('up', msg)} style={styles.actionIconBtn}>
                    <Text style={[styles.actionIcon, currentVote === 'up' && { opacity: 1 }]}>
                      {currentVote === 'up' ? '👍' : '👍🏻'}
                    </Text>
                  </TouchableOpacity>
                  <TouchableOpacity onPress={() => handleAction('down', msg)} style={styles.actionIconBtn}>
                    <Text style={[styles.actionIcon, currentVote === 'down' && { opacity: 1 }]}>
                      {currentVote === 'down' ? '👎' : '👎🏻'}
                    </Text>
                  </TouchableOpacity>
                  <TouchableOpacity onPress={() => handleAction('listen', msg)} style={styles.actionIconBtn}>
                    <Text style={styles.actionIcon}>🔊</Text>
                  </TouchableOpacity>
                  <TouchableOpacity onPress={() => handleAction('refresh', msg)} style={styles.actionIconBtn}>
                    <Text style={styles.actionIcon}>🔄</Text>
                  </TouchableOpacity>
                  <TouchableOpacity onPress={() => handleAction('share', msg)} style={styles.actionIconBtn}>
                    <Text style={styles.actionIcon}>↗️</Text>
                  </TouchableOpacity>
                </View>
              </View>
            </View>
          );
        })}

        {/* Thinking Indicator */}
        {isThinking && (
          <View style={styles.aiRow}>
            <View style={styles.aiOrbAvatar}>
              <View style={styles.aiOrbCore} />
            </View>
            <GradientSurface style={[styles.aiBubble, styles.thinkingBubble]}>
              <Text style={styles.thinkingDots}>● ● ● ●</Text>
              <Text style={styles.thinkingLabel}>Synthesizing offline Vault facts...</Text>
            </GradientSurface>
          </View>
        )}
      </ScrollView>

      {/* 3. QUICK PRESET CHIPS */}
      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        style={styles.presetScroll}
        contentContainerStyle={styles.presetContent}
      >
        {sampleQueries.map((sq, i) => (
          <TouchableOpacity
            key={i}
            style={styles.presetChip}
            onPress={() => handleSend(sq)}
            activeOpacity={0.8}
          >
            <Text style={styles.presetChipText}>{sq}</Text>
          </TouchableOpacity>
        ))}
      </ScrollView>

      {/* 4. CAPSULE PILL BOTTOM COMPOSER */}
      <View style={styles.composerWrapper}>
        <View style={styles.composerPill}>
          <Text style={styles.composerSparkle}>✨</Text>
          <TextInput
            style={styles.composerInput}
            placeholder="Ask Co-Pilot offline..."
            placeholderTextColor={Colors.slateText}
            value={inputQuery}
            onChangeText={setInputQuery}
            onSubmitEditing={() => handleSend()}
            returnKeyType="send"
          />
          <TouchableOpacity
            style={styles.composerMic}
            onPress={() => Alert.alert('Voice Input', 'Dictate expedition question in dead zone')}
          >
            <Text style={styles.composerMicText}>🎙️</Text>
          </TouchableOpacity>
        </View>

        <TouchableOpacity
          style={[styles.composerSendBtn, !inputQuery.trim() && styles.composerSendDisabled]}
          onPress={() => handleSend()}
          disabled={!inputQuery.trim() || isThinking}
        >
          <Text style={styles.composerSendIcon}>➤</Text>
        </TouchableOpacity>
      </View>
    </KeyboardAvoidingView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: Colors.navy900,
  },
  topBar: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderBottomColor: Colors.cardBorderSubtle,
    backgroundColor: Colors.navy900,
  },
  topBarLeft: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  backBtn: {
    width: 32,
    height: 32,
    alignItems: 'center',
    justifyContent: 'center',
  },
  backBtnText: {
    fontSize: 28,
    color: Colors.lightText,
    lineHeight: 30,
  },
  orb: {
    width: 26,
    height: 26,
    borderRadius: 13,
    borderWidth: 2,
    borderColor: Colors.expeditionLime,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: Colors.navy800,
  },
  orbInner: {
    width: 9,
    height: 9,
    borderRadius: 4.5,
    backgroundColor: Colors.expeditionLime,
  },
  screenTitle: {
    fontSize: 15,
    fontWeight: '900',
    color: Colors.lightText,
  },
  routeHeaderLabel: {
    fontSize: 11,
    color: Colors.slateText,
  },
  topBarRight: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  connBadge: {
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  connBadgeOnline: {
    backgroundColor: Colors.emeraldBg,
  },
  connBadgeOffline: {
    backgroundColor: Colors.amberBg,
  },
  connBadgeText: {
    fontSize: 10,
    fontWeight: '900',
  },
  sosBtn: {
    width: 34,
    height: 34,
    borderRadius: 17,
    backgroundColor: Colors.redBg,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: Colors.redError,
  },
  sosText: {
    fontSize: 14,
  },
  chatScroll: {
    flex: 1,
  },
  chatContent: {
    padding: 16,
    gap: 14,
  },
  userRow: {
    flexDirection: 'row',
    justifyContent: 'flex-end',
  },
  userBubble: {
    maxWidth: '82%',
    backgroundColor: Colors.expeditionLime,
    borderRadius: 22,
    borderBottomRightRadius: 6,
    paddingHorizontal: 16,
    paddingVertical: 12,
    shadowColor: Colors.expeditionLime,
    shadowOffset: { width: 0, height: 3 },
    shadowOpacity: 0.3,
    shadowRadius: 5,
    elevation: 4,
  },
  userText: {
    color: Colors.darkText,
    fontSize: 14,
    fontWeight: '700',
    lineHeight: 20,
  },
  aiRow: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 8,
  },
  aiOrbAvatar: {
    width: 26,
    height: 26,
    borderRadius: 13,
    borderWidth: 2,
    borderColor: Colors.expeditionLime,
    backgroundColor: Colors.navy800,
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 4,
  },
  aiOrbCore: {
    width: 8,
    height: 8,
    borderRadius: 4,
    backgroundColor: Colors.expeditionLime,
  },
  aiMessageWrapper: {
    maxWidth: '85%',
  },
  aiBubble: {
    borderRadius: 22,
    borderTopLeftRadius: 6,
    padding: 14,
  },
  aiText: {
    color: Colors.lightText,
    fontSize: 14,
    lineHeight: 21,
  },
  statusChip: {
    marginTop: 8,
    alignSelf: 'flex-start',
    backgroundColor: Colors.navy900,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  statusChipText: {
    fontSize: 10,
    color: Colors.skyBlue,
    fontWeight: '800',
  },
  sourceContainer: {
    marginTop: 8,
  },
  sourceToggle: {
    paddingVertical: 2,
  },
  sourceToggleText: {
    fontSize: 11,
    color: Colors.slateText,
    fontWeight: '700',
  },
  sourceBox: {
    backgroundColor: Colors.navy900,
    borderRadius: 10,
    padding: 10,
    marginTop: 4,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  sourceQuote: {
    fontSize: 11,
    color: Colors.slateText,
    fontStyle: 'italic',
  },
  locCard: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: Colors.navy900,
    borderRadius: 12,
    padding: 10,
    marginTop: 10,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  locTitle: {
    fontSize: 12,
    color: Colors.lightText,
    fontWeight: '800',
    flex: 1,
  },
  locMapBtn: {
    backgroundColor: Colors.skyBlueBg,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: Colors.skyBlue,
  },
  locMapText: {
    fontSize: 11,
    fontWeight: '900',
    color: Colors.skyBlue,
  },
  actionRow: {
    flexDirection: 'row',
    gap: 12,
    paddingTop: 8,
    paddingLeft: 4,
  },
  actionIconBtn: {
    padding: 2,
  },
  actionIcon: {
    fontSize: 13,
    opacity: 0.7,
  },
  thinkingBubble: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  thinkingDots: {
    fontSize: 13,
    color: Colors.expeditionLime,
    letterSpacing: 2,
  },
  thinkingLabel: {
    fontSize: 12,
    color: Colors.slateText,
  },
  presetScroll: {
    maxHeight: 44,
    borderTopWidth: 1,
    borderTopColor: Colors.cardBorderSubtle,
    backgroundColor: Colors.navy900,
  },
  presetContent: {
    paddingHorizontal: 16,
    paddingVertical: 8,
    gap: 8,
  },
  presetChip: {
    backgroundColor: Colors.cardBg,
    borderRadius: 16,
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  presetChipText: {
    fontSize: 11,
    color: Colors.slateText,
    fontWeight: '600',
  },
  composerWrapper: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 12,
    paddingVertical: 10,
    backgroundColor: Colors.navy900,
    gap: 8,
  },
  composerPill: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: Colors.inputBg,
    borderRadius: 24,
    paddingHorizontal: 14,
    borderWidth: 1,
    borderColor: Colors.inputBorder,
    height: 46,
  },
  composerSparkle: {
    fontSize: 14,
    marginRight: 8,
  },
  composerInput: {
    flex: 1,
    color: Colors.lightText,
    fontSize: 13,
    padding: 0,
  },
  composerMic: {
    padding: 4,
  },
  composerMicText: {
    fontSize: 16,
  },
  composerSendBtn: {
    width: 46,
    height: 46,
    borderRadius: 23,
    backgroundColor: Colors.expeditionLime,
    alignItems: 'center',
    justifyContent: 'center',
  },
  composerSendDisabled: {
    backgroundColor: Colors.cardBg,
    opacity: 0.5,
  },
  composerSendIcon: {
    color: Colors.darkText,
    fontSize: 16,
    fontWeight: '900',
  },
});
