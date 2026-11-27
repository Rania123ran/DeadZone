import React, { useState } from 'react';
import { View, Text, StyleSheet, TouchableOpacity, Modal, ScrollView, Switch, TextInput } from 'react-native';
import { Bell, ChevronDown, Mountain, Settings } from 'lucide-react-native';
import { Colors } from '../theme/colors';
import { GutterTheme } from '../theme/gradients';
import { Trip, ConnectivityState } from '../types';
import { playAlertChime, getSoundEnabled, setSoundEnabled } from '../services/soundService';
import { createDynamicTrip } from '../services/tripGeneratorService';

interface Props {
  currentTrip: Trip;
  availableTrips: Trip[];
  onSelectTrip: (trip: Trip) => void;
  onAddTrip: (trip: Trip) => void;
  connectivity: ConnectivityState;
  onToggleConnectivity: () => void;
  simulation: boolean;
}

export const Header: React.FC<Props> = ({
  currentTrip,
  availableTrips,
  onSelectTrip,
  onAddTrip,
  connectivity,
  onToggleConnectivity,
  simulation,
}) => {
  const [modalVisible, setModalVisible] = useState(false);
  const [alertsModalVisible, setAlertsModalVisible] = useState(false);
  const [settingsModalVisible, setSettingsModalVisible] = useState(false);
  const [voiceModalVisible, setVoiceModalVisible] = useState(false);
  const [origin, setOrigin] = useState('');
  const [destination, setDestination] = useState('');
  const [dates, setDates] = useState('');
  const [soundOn, setSoundOn] = useState(getSoundEnabled());

  const connConfig = {
    ONLINE: {
      label: 'Online',
      color: Colors.emeraldGreen,
      bg: Colors.emeraldBg,
    },
    WEAK: {
      label: 'Connection unconfirmed',
      color: Colors.amberWarning,
      bg: Colors.amberBg,
    },
    OFFLINE: {
      label: 'Offline',
      color: Colors.expeditionLime,
      bg: Colors.expeditionLimeDark,
    },
  }[connectivity];

  const handleBellPress = () => {
    playAlertChime('Expedition Dead-Zone Radar & Alerts');
    setAlertsModalVisible(true);
  };

  const [creating, setCreating] = useState(false);

  const handleSettingsPress = () => {
    setSettingsModalVisible(true);
  };

  const createTrip = async () => {
    const from = origin.trim();
    const to = destination.trim();
    if (!from || !to || creating) return;
    setCreating(true);
    try {
      const newTrip = await createDynamicTrip(from, to, dates);
      onAddTrip(newTrip);
      setOrigin('');
      setDestination('');
      setDates('');
      setVoiceModalVisible(false);
      setModalVisible(false);
    } catch (e) {
      console.warn('Error creating trip:', e);
    } finally {
      setCreating(false);
    }
  };

  return (
    <View style={styles.container}>
      {/* Brand Bar */}
      <View style={styles.topRow}>
        <TouchableOpacity
          style={styles.brandContainer}
          onPress={() => setModalVisible(true)}
          activeOpacity={0.8}
        >
          <View style={styles.mountainIcon}>
            <Mountain size={23} color={Colors.expeditionLime} strokeWidth={1.8} />
          </View>
          <View style={{ flex: 1 }}>
            <View style={styles.brandTitleRow}>
              <Text style={styles.brandDeadZone}>DeadZone </Text>
              <Text style={styles.brandCoPilot}>Co-Pilot</Text>
              <ChevronDown size={14} color={Colors.slateText} />
            </View>
            <Text style={styles.brandSubtitle} numberOfLines={1}>
              {currentTrip.title} • {currentTrip.dates}
            </Text>
          </View>
        </TouchableOpacity>

        <View style={styles.actionsRow}>
          <TouchableOpacity style={styles.iconBtn} activeOpacity={0.7} onPress={handleBellPress} accessibilityLabel="Alerts" accessibilityRole="button">
            <Bell size={20} color={Colors.lightText} strokeWidth={1.8} />

          </TouchableOpacity>
          <TouchableOpacity style={styles.iconBtn} activeOpacity={0.7} onPress={handleSettingsPress} accessibilityLabel="Settings" accessibilityRole="button">
            <Settings size={20} color={Colors.lightText} strokeWidth={1.8} />
          </TouchableOpacity>
        </View>
      </View>

      {/* Interactive Connectivity Pill */}
      <TouchableOpacity
        style={[styles.connPill, { backgroundColor: connConfig.bg }]}
        onPress={onToggleConnectivity}
        activeOpacity={0.85}
      >
        <View style={styles.connLeft}>
          <View style={[styles.statusDot, { backgroundColor: connConfig.color }]} />
          <Text style={[styles.connLabel, { color: connConfig.color }]}>
            {simulation ? 'Preview · ' : ''}{connConfig.label}
          </Text>
        </View>
        <Text style={[styles.connActionText, { color: connConfig.color }]}>
          {simulation ? 'Change preview' : 'Preview offline'}
        </Text>
      </TouchableOpacity>

      {/* Trip Selection Modal with Add trip */}
      <Modal visible={modalVisible && !voiceModalVisible} transparent animationType="fade" onRequestClose={() => setModalVisible(false)}>
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setModalVisible(false)}
        >
          <View style={styles.modalContent}>
            <Text style={styles.modalTitle}>Select Expedition Trip</Text>
            {availableTrips.map((t) => (
              <TouchableOpacity
                key={t.id}
                style={[
                  styles.tripOption,
                  t.id === currentTrip.id && styles.tripOptionSelected,
                ]}
                onPress={() => {
                  onSelectTrip(t);
                  setModalVisible(false);
                }}
                activeOpacity={0.8}
              >
                <Text
                  style={[
                    styles.tripOptionText,
                    t.id === currentTrip.id && {
                      color: GutterTheme.emeraldTeal,
                      fontWeight: '800',
                    },
                  ]}
                >
                  {t.title}
                </Text>
                <Text style={styles.tripOptionSub}>
                  {t.origin.split(',')[0]} → {t.destination.split(',')[0]} • {t.dates}
                </Text>
              </TouchableOpacity>
            ))}

            <TouchableOpacity
              style={styles.addVoiceTripBtn}
              onPress={() => setVoiceModalVisible(true)}
              activeOpacity={0.85}
            >
              <Text style={styles.addVoiceTripText}> + Add trip</Text>
            </TouchableOpacity>
          </View>
        </TouchableOpacity>
      </Modal>

      {/* Add trip Modal */}
      <Modal visible={voiceModalVisible} transparent animationType="fade" onRequestClose={() => setVoiceModalVisible(false)}>
        <View style={styles.modalOverlay}>
          <ScrollView style={styles.modalContent} keyboardShouldPersistTaps="handled">
            <Text style={styles.modalTitle}>Create a trip</Text>
            <TextInput accessibilityLabel="Departure" style={styles.manualInput} placeholder="Departure" placeholderTextColor={Colors.slateText} value={origin} onChangeText={setOrigin} />
            <TextInput accessibilityLabel="Destination" style={styles.manualInput} placeholder="Destination" placeholderTextColor={Colors.slateText} value={destination} onChangeText={setDestination} />
            <TextInput accessibilityLabel="Dates (optional)" style={styles.manualInput} placeholder="Dates (optional)" placeholderTextColor={Colors.slateText} value={dates} onChangeText={setDates} />
            <TouchableOpacity accessibilityRole="button" style={[styles.modalCloseAction, (!origin.trim() || !destination.trim() || creating) && { opacity: 0.45 }]} disabled={!origin.trim() || !destination.trim() || creating} onPress={createTrip}>
              <Text style={styles.modalCloseActionText}>{creating ? 'Generating Pack & Map…' : 'Create trip'}</Text>
            </TouchableOpacity>
            <TouchableOpacity accessibilityRole="button" style={styles.modalCloseAction} onPress={() => setVoiceModalVisible(false)}>
              <Text style={styles.modalCloseActionText}>Cancel</Text>
            </TouchableOpacity>
          </ScrollView>
        </View>
      </Modal>

      {/* Saved expedition advisories Modal () */}
      <Modal visible={alertsModalVisible} transparent animationType="fade" onRequestClose={() => setAlertsModalVisible(false)}>
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setAlertsModalVisible(false)}
        >
          <View style={styles.modalContent}>
            <Text style={styles.modalTitle}> Saved expedition advisories</Text>
            <ScrollView style={{ maxHeight: 330 }}>
              {currentTrip.facts.filter(fact => ['FUEL', 'ROUTE', 'MEDICAL'].includes(fact.category)).map(fact => (
                <View style={styles.alertCard} key={fact.id}><Text style={styles.alertTitle}>{fact.title}</Text><Text style={styles.alertSub}>{fact.text}</Text></View>
              ))}
              {!currentTrip.facts.some(fact => ['FUEL', 'ROUTE', 'MEDICAL'].includes(fact.category)) && <Text style={styles.alertSub}>No advisories saved for this trip.</Text>}
            </ScrollView>
            <TouchableOpacity
              style={styles.modalCloseAction}
              onPress={() => setAlertsModalVisible(false)}
            >
              <Text style={styles.modalCloseActionText}>Close</Text>
            </TouchableOpacity>
          </View>
        </TouchableOpacity>
      </Modal>

      {/* Co-Pilot Settings Modal () */}
      <Modal visible={settingsModalVisible} transparent animationType="fade" onRequestClose={() => setSettingsModalVisible(false)}>
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setSettingsModalVisible(false)}
        >
          <View style={styles.modalContent}>
            <Text style={styles.modalTitle}> Co-Pilot Settings & Diagnostics</Text>
            <View style={{ gap: 14, marginBottom: 18 }}>
              <View style={styles.settingRow}>
                <View>
                  <Text style={styles.settingLabel}>Sound Alerts & Chimes</Text>
                  <Text style={styles.settingSub}>Show expedition alert prompts</Text>
                </View>
                <Switch
                  value={soundOn}
                  onValueChange={(val) => {
                    setSoundOn(val);
                    setSoundEnabled(val);
                  }}
                  thumbColor={Colors.expeditionLime}
                />
              </View>

              <TouchableOpacity
                style={styles.testSoundBtn}
                onPress={() => playAlertChime('Test alert prompt')}
              >
                <Text style={styles.testSoundText}> Test alert prompt</Text>
              </TouchableOpacity>

              <View style={styles.settingInfoBox}>
                <Text style={styles.settingInfoText}>Offline map tile coverage is unavailable.</Text>
                <Text style={styles.settingInfoText}>Assistant: built-in trip references</Text>
                <Text style={styles.settingInfoText}>App Check: unverified in this build</Text>
              </View>
            </View>

            <TouchableOpacity
              style={styles.modalCloseAction}
              onPress={() => setSettingsModalVisible(false)}
            >
              <Text style={styles.modalCloseActionText}>Save & Close</Text>
            </TouchableOpacity>
          </View>
        </TouchableOpacity>
      </Modal>
    </View>
  );
};

const styles = StyleSheet.create({
  manualInput: { minHeight: 48, paddingHorizontal: 12, color: Colors.lightText, backgroundColor: Colors.navy900, borderRadius: 8, marginBottom: 8 },
  container: {
    paddingHorizontal: 16,
    paddingTop: 10,
    paddingBottom: 8,
    backgroundColor: GutterTheme.obsidianDark,
    borderBottomWidth: 1,
    borderBottomColor: GutterTheme.cardBorder,
  },
  topRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 10,
  },
  brandContainer: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    flex: 1,
    marginRight: 8,
  },
  mountainIcon: {
    width: 36,
    height: 36,
    borderRadius: 10,
    backgroundColor: GutterTheme.cardBg,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
  },
  mountainEmoji: {
    fontSize: 18,
  },
  brandTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
  },
  brandDeadZone: {
    fontSize: 17,
    fontWeight: '800',
    color: GutterTheme.textLight,
  },
  brandCoPilot: {
    fontSize: 17,
    fontWeight: '800',
    color: GutterTheme.emeraldTeal,
  },
  tripPickerChevron: {
    fontSize: 10,
    color: GutterTheme.emeraldTeal,
    marginLeft: 4,
  },
  brandSubtitle: {
    fontSize: 11,
    color: GutterTheme.textMuted,
    marginTop: 1,
  },
  actionsRow: {
    flexDirection: 'row',
    gap: 8,
  },
  iconBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: GutterTheme.cardBg,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
  },
  iconText: {
    fontSize: 14,
  },
  unreadDot: {
    position: 'absolute',
    top: 7,
    right: 7,
    width: 7,
    height: 7,
    borderRadius: 3.5,
    backgroundColor: Colors.redError,
  },
  connPill: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  connLeft: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  statusDot: {
    width: 8,
    height: 8,
    borderRadius: 4,
  },
  connLabel: {
    fontSize: 12,
    fontWeight: '700',
  },
  connActionText: {
    fontSize: 11,
    fontWeight: '700',
  },
  modalOverlay: {
    flex: 1,
    backgroundColor: 'rgba(7, 13, 22, 0.88)',
    justifyContent: 'center',
    padding: 24,
  },
  modalContent: {
    backgroundColor: GutterTheme.obsidianMid,
    borderRadius: 20,
    padding: 20,
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 8 },
    shadowOpacity: 0.5,
    shadowRadius: 16,
    elevation: 10,
  },
  modalTitle: {
    fontSize: 16,
    fontWeight: '900',
    color: GutterTheme.textLight,
    marginBottom: 16,
  },
  tripOption: {
    paddingVertical: 12,
    paddingHorizontal: 14,
    borderRadius: 12,
    marginBottom: 8,
    backgroundColor: GutterTheme.cardBg,
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
  },
  tripOptionSelected: {
    borderColor: GutterTheme.emeraldTeal,
    backgroundColor: Colors.navy700,
  },
  tripOptionText: {
    fontSize: 14,
    color: GutterTheme.textLight,
    fontWeight: '700',
    marginBottom: 2,
  },
  tripOptionSub: {
    fontSize: 11,
    color: GutterTheme.textMuted,
  },
  addVoiceTripBtn: {
    marginTop: 10,
    backgroundColor: Colors.expeditionLimeDark,
    paddingVertical: 12,
    borderRadius: 14,
    alignItems: 'center',
    borderWidth: 1.5,
    borderColor: Colors.expeditionLime,
  },
  addVoiceTripText: {
    color: Colors.expeditionLime,
    fontWeight: '900',
    fontSize: 13,
  },
  voiceSub: {
    fontSize: 12,
    color: Colors.slateText,
    lineHeight: 18,
    marginBottom: 14,
  },
  presetPhrases: {
    gap: 8,
    marginBottom: 14,
  },
  presetPhraseChip: {
    backgroundColor: Colors.cardBg,
    borderRadius: 12,
    padding: 10,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  presetPhraseText: {
    fontSize: 12,
    color: Colors.skyBlue,
    fontWeight: '700',
  },
  voiceInput: {
    backgroundColor: Colors.navy900,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    paddingHorizontal: 14,
    paddingVertical: 10,
    fontSize: 13,
    color: Colors.lightText,
    marginBottom: 14,
  },
  alertCard: {
    backgroundColor: Colors.cardBg,
    borderRadius: 12,
    padding: 10,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  alertTitle: {
    fontSize: 12,
    fontWeight: '900',
    color: Colors.lightText,
    marginBottom: 2,
  },
  alertSub: {
    fontSize: 10,
    color: Colors.slateText,
  },
  modalCloseAction: {
    backgroundColor: GutterTheme.emeraldTeal,
    paddingVertical: 12,
    borderRadius: 16,
    alignItems: 'center',
  },
  modalCloseActionText: {
    color: GutterTheme.obsidianDark,
    fontWeight: '900',
    fontSize: 13,
  },
  settingRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  settingLabel: {
    fontSize: 13,
    fontWeight: '900',
    color: GutterTheme.textLight,
  },
  settingSub: {
    fontSize: 10,
    color: Colors.slateText,
  },
  testSoundBtn: {
    backgroundColor: Colors.cardBg,
    paddingVertical: 10,
    borderRadius: 12,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  testSoundText: {
    color: Colors.lightText,
    fontWeight: '800',
    fontSize: 12,
  },
  settingInfoBox: {
    backgroundColor: GutterTheme.obsidianDark,
    borderRadius: 12,
    padding: 10,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    gap: 4,
  },
  settingInfoText: {
    fontSize: 11,
    color: Colors.slateText,
  },
});
