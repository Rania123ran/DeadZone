import React, { useState } from 'react';
import { View, Text, StyleSheet, TouchableOpacity, Modal, Switch, TextInput, Alert } from 'react-native';
import { Colors } from '../theme/colors';
import { GutterTheme } from '../theme/gradients';
import { Trip, ConnectivityState } from '../types';
import { playAlertChime, getSoundEnabled, setSoundEnabled } from '../services/soundService';

interface Props {
  currentTrip: Trip;
  availableTrips: Trip[];
  onSelectTrip: (trip: Trip) => void;
  onAddTrip: (trip: Trip) => void;
  connectivity: ConnectivityState;
  onToggleConnectivity: () => void;
}

export const Header: React.FC<Props> = ({
  currentTrip,
  availableTrips,
  onSelectTrip,
  onAddTrip,
  connectivity,
  onToggleConnectivity,
}) => {
  const [modalVisible, setModalVisible] = useState(false);
  const [alertsModalVisible, setAlertsModalVisible] = useState(false);
  const [settingsModalVisible, setSettingsModalVisible] = useState(false);
  const [voiceModalVisible, setVoiceModalVisible] = useState(false);
  const [voiceInputText, setVoiceInputText] = useState('');
  const [soundOn, setSoundOn] = useState(getSoundEnabled());

  const connConfig = {
    ONLINE: {
      label: 'Online · Cloud Grounded',
      color: Colors.emeraldGreen,
      bg: Colors.emeraldBg,
    },
    WEAK: {
      label: 'Weak Signal · Cached Map',
      color: Colors.amberWarning,
      bg: Colors.amberBg,
    },
    OFFLINE: {
      label: 'Offline · Dead Zone Vault Active',
      color: Colors.expeditionLime,
      bg: Colors.expeditionLimeDark,
    },
  }[connectivity];

  const handleBellPress = () => {
    playAlertChime('Expedition Dead-Zone Radar & Alerts');
    setAlertsModalVisible(true);
  };

  const handleSettingsPress = () => {
    setSettingsModalVisible(true);
  };

  const handleParseVoiceTrip = (phrase: string) => {
    const text = phrase || voiceInputText;
    if (!text.trim()) {
      Alert.alert('Voice Input', 'Please speak or select a trip phrase.');
      return;
    }

    const clean = text.replace(/add trip from|new trip|to/gi, '|').trim();
    const parts = clean.split('|').map(p => p.trim()).filter(Boolean);
    const origin = parts[0] || 'Srinagar';
    const destination = parts[1] || 'Leh';

    const newTripId = `trip-${Date.now()}`;
    const newTrip: Trip = {
      id: newTripId,
      title: `${origin} to ${destination} Expedition`,
      origin: `${origin}, India`,
      destination: `${destination}, India`,
      dates: 'Aug 10 – 16, 2026',
      travelMode: '4x4 Expedition',
      factsCount: 8,
      readinessScore: 100,
      imageUrl: 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=1200&q=80',
      stops: [
        {
          id: `${newTripId}-start`,
          name: `${origin} (Basecamp)`,
          shortName: origin,
          coordinate: { latitude: 34.0837, longitude: 74.7973 },
          elevationMeters: 1580,
          isOrigin: true,
        },
        {
          id: `${newTripId}-mid`,
          name: 'High Mountain Pass Checkpoint',
          shortName: 'Pass',
          coordinate: { latitude: 34.2500, longitude: 76.5000 },
          elevationMeters: 3500,
        },
        {
          id: `${newTripId}-end`,
          name: `${destination} (Main Bazaar)`,
          shortName: destination,
          coordinate: { latitude: 34.1526, longitude: 77.5771 },
          elevationMeters: 3500,
          isDestination: true,
        },
      ],
      stages: [
        {
          id: `${newTripId}-stage-1`,
          fromName: origin,
          toName: 'Mountain Pass',
          distanceKm: 140,
          durationMinutes: 260,
          signalState: 'Weak',
        },
        {
          id: `${newTripId}-stage-2`,
          fromName: 'Mountain Pass',
          toName: destination,
          distanceKm: 160,
          durationMinutes: 290,
          signalState: 'Dead Zone',
        },
      ],
      resources: [
        {
          id: `${newTripId}-fuel`,
          name: `Emergency Fuel Stop ${destination}`,
          category: 'FUEL',
          coordinate: { latitude: 34.1500, longitude: 77.5700 },
          distanceKm: 280,
          elevationMeters: 3400,
          description: 'Last verified fuel point before remote terrain.',
        },
      ],
      facts: [
        {
          id: `${newTripId}-fact-1`,
          title: 'Remote Satellite Communication',
          category: 'NOTES',
          text: `Route from ${origin} to ${destination} crosses high-altitude sectors with intermittent satellite coverage. Keep offline vault synced.`,
        },
      ],
    };

    onAddTrip(newTrip);
    setVoiceInputText('');
    setVoiceModalVisible(false);
    setModalVisible(false);
    Alert.alert('Voice Expedition Created', `Successfully parsed and added "${newTrip.title}" via voice command.`);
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
            <Text style={styles.mountainEmoji}>⛰️</Text>
          </View>
          <View>
            <View style={styles.brandTitleRow}>
              <Text style={styles.brandDeadZone}>DeadZone </Text>
              <Text style={styles.brandCoPilot}>Co-Pilot</Text>
              <Text style={styles.tripPickerChevron}> ▼</Text>
            </View>
            <Text style={styles.brandSubtitle} numberOfLines={1}>
              {currentTrip.title} • {currentTrip.dates}
            </Text>
          </View>
        </TouchableOpacity>

        <View style={styles.actionsRow}>
          <TouchableOpacity style={styles.iconBtn} activeOpacity={0.7} onPress={handleBellPress}>
            <Text style={styles.iconText}>🔔</Text>
            <View style={styles.unreadDot} />
          </TouchableOpacity>
          <TouchableOpacity style={styles.iconBtn} activeOpacity={0.7} onPress={handleSettingsPress}>
            <Text style={styles.iconText}>⚙️</Text>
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
            {connConfig.label}
          </Text>
        </View>
        <Text style={[styles.connActionText, { color: connConfig.color }]}>
          Toggle 📶 ›
        </Text>
      </TouchableOpacity>

      {/* Trip Selection Modal with Add Trip (Voice Mode) */}
      <Modal visible={modalVisible} transparent animationType="fade">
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
              <Text style={styles.addVoiceTripText}>🎙️ + Add Trip (Voice Mode)</Text>
            </TouchableOpacity>
          </View>
        </TouchableOpacity>
      </Modal>

      {/* Add Trip (Voice Mode) Modal */}
      <Modal visible={voiceModalVisible} transparent animationType="fade">
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setVoiceModalVisible(false)}
        >
          <View style={styles.modalContent}>
            <Text style={styles.modalTitle}>🎙️ Voice Expedition Creator</Text>
            <Text style={styles.voiceSub}>
              Dictate or tap a preset to instantly create and sync a new expedition route:
            </Text>

            <View style={styles.presetPhrases}>
              {[
                'Add trip from Srinagar to Leh',
                'New trip Manali to Spiti Circuit',
                'Leh to Nubra Valley Expedition',
              ].map((phrase, idx) => (
                <TouchableOpacity
                  key={idx}
                  style={styles.presetPhraseChip}
                  onPress={() => handleParseVoiceTrip(phrase)}
                >
                  <Text style={styles.presetPhraseText}>🗣️ "{phrase}"</Text>
                </TouchableOpacity>
              ))}
            </View>

            <TextInput
              style={styles.voiceInput}
              placeholder="Or type voice command..."
              placeholderTextColor={Colors.slateText}
              value={voiceInputText}
              onChangeText={setVoiceInputText}
            />

            <TouchableOpacity
              style={styles.modalCloseAction}
              onPress={() => handleParseVoiceTrip(voiceInputText)}
            >
              <Text style={styles.modalCloseActionText}>Parse & Create Trip 🚀</Text>
            </TouchableOpacity>
          </View>
        </TouchableOpacity>
      </Modal>

      {/* Expedition Alerts & Dead-Zone Radar Modal (🔔) */}
      <Modal visible={alertsModalVisible} transparent animationType="fade">
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setAlertsModalVisible(false)}
        >
          <View style={styles.modalContent}>
            <Text style={styles.modalTitle}>🔔 Expedition Alerts & Dead-Zone Radar</Text>
            <View style={{ gap: 10, marginBottom: 16 }}>
              <View style={styles.alertCard}>
                <Text style={styles.alertTitle}>⛽ Approaching Tandi Last Fuel</Text>
                <Text style={styles.alertSub}>km 110 from Manali • Absolute last fuel station for 365 km.</Text>
              </View>
              <View style={styles.alertCard}>
                <Text style={styles.alertTitle}>⛰️ Gata Loops 21 Hairpin Bends Ahead</Text>
                <Text style={styles.alertSub}>Steep switchbacks at 4,190m. Check engine temp & brakes.</Text>
              </View>
              <View style={styles.alertCard}>
                <Text style={styles.alertTitle}>⚠️ Sarchu Dead-Zone Entry</Text>
                <Text style={styles.alertSub}>Cellular signal terminates. Offline Gemini Nano Vault active.</Text>
              </View>
              <View style={styles.alertCard}>
                <Text style={styles.alertTitle}>📸 Suraj Tal Emerald Lake Viewpoint</Text>
                <Text style={styles.alertSub}>Golden hour photo stop approaching near Baralacha La summit.</Text>
              </View>
            </View>
            <TouchableOpacity
              style={styles.modalCloseAction}
              onPress={() => setAlertsModalVisible(false)}
            >
              <Text style={styles.modalCloseActionText}>Close Radar</Text>
            </TouchableOpacity>
          </View>
        </TouchableOpacity>
      </Modal>

      {/* Co-Pilot Settings Modal (⚙️) */}
      <Modal visible={settingsModalVisible} transparent animationType="fade">
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setSettingsModalVisible(false)}
        >
          <View style={styles.modalContent}>
            <Text style={styles.modalTitle}>⚙️ Co-Pilot Settings & Diagnostics</Text>
            <View style={{ gap: 14, marginBottom: 18 }}>
              <View style={styles.settingRow}>
                <View>
                  <Text style={styles.settingLabel}>Sound Alerts & Chimes</Text>
                  <Text style={styles.settingSub}>Play audio cues for dead-zone & fuel warnings</Text>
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
                onPress={() => playAlertChime('Test Alert Sound Chime')}
              >
                <Text style={styles.testSoundText}>🔊 Test Alert Sound Chime</Text>
              </TouchableOpacity>

              <View style={styles.settingInfoBox}>
                <Text style={styles.settingInfoText}>• Offline Map Tiles: Pre-cached (OpenTopoMap & OSM)</Text>
                <Text style={styles.settingInfoText}>• AI Engine: Firebase AI Logic + Gemini Nano</Text>
                <Text style={styles.settingInfoText}>• App Check: Verified & Secured</Text>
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
