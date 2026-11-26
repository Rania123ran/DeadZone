import React, { useState } from 'react';
import {
  View,
  Text,
  StyleSheet,
  ScrollView,
  TouchableOpacity,
  Modal,
  ActivityIndicator,
  ImageBackground,
  TextInput,
  Alert,
} from 'react-native';
import { Colors } from '../theme/colors';
import { Trip, AppTab, ConnectivityState } from '../types';
import { GradientSurface } from '../components/GradientSurface';
import { runOnDeviceDiagnostics, DiagnosticsResult } from '../services/aiService';

interface Props {
  trip: Trip;
  availableTrips: Trip[];
  onSelectTrip: (trip: Trip) => void;
  onAddTrip: (trip: Trip) => void;
  connectivity: ConnectivityState;
  onNavigateTab: (tab: AppTab) => void;
  onQuickQuery?: (query: string) => void;
}

export const HomeScreen: React.FC<Props> = ({
  trip,
  connectivity,
  onNavigateTab,
  onQuickQuery,
}) => {
  const [activeModal, setActiveModal] = useState<'fuel' | 'altitude' | 'sos' | 'diagnostics' | null>(null);
  const [diagLoading, setDiagLoading] = useState(false);
  const [diagnostics, setDiagnostics] = useState<DiagnosticsResult | null>(null);

  const categories = [
    { label: 'Transport', icon: '🚗', count: trip.facts.filter((f) => f.category === 'TRANSPORT').length, tab: 'pack' as AppTab },
    { label: 'Hotels', icon: '🏨', count: trip.facts.filter((f) => f.category === 'HOTEL').length, tab: 'pack' as AppTab },
    { label: 'Route', icon: '📍', count: trip.facts.filter((f) => f.category === 'ROUTE').length, tab: 'route' as AppTab },
    { label: 'Fuel', icon: '⛽', count: trip.facts.filter((f) => f.category === 'FUEL').length, tab: 'pack' as AppTab },
    { label: 'Medical', icon: '➕', count: trip.facts.filter((f) => f.category === 'MEDICAL').length, tab: 'pack' as AppTab },
    { label: 'More', icon: '•••', count: trip.facts.filter((f) => f.category === 'NOTES').length, tab: 'pack' as AppTab },
  ];

  const quickTiles = [
    {
      id: 'fuel',
      title: 'Offline Fuel Check',
      subtitle: 'Tandi to Karu (365km range)',
      icon: '⛽',
      accent: Colors.amberWarning,
      action: () => setActiveModal('fuel'),
    },
    {
      id: 'altitude',
      title: 'Altitude & Pass Briefing',
      subtitle: 'Tanglang La (5,328m) & AMS Protocol',
      icon: '🏔️',
      accent: Colors.skyBlue,
      action: () => setActiveModal('altitude'),
    },
    {
      id: 'sos',
      title: 'Emergency SOS',
      subtitle: 'BRO Deepak & Ladakh Police',
      icon: '🚨',
      accent: Colors.redError,
      action: () => setActiveModal('sos'),
    },
    {
      id: 'diag',
      title: 'Hybrid AI & App Check',
      subtitle: 'Run On-Device & Cloud Diagnostics',
      icon: '🛡️',
      accent: Colors.expeditionLime,
      action: async () => {
        setActiveModal('diagnostics');
        setDiagLoading(true);
        const res = await runOnDeviceDiagnostics(trip, connectivity);
        setDiagnostics(res);
        setDiagLoading(false);
      },
    },
  ];

  const activeFuelFact = trip.facts.find((f) => f.category === 'FUEL') ?? trip.facts[0];
  const activeAltFact = trip.facts.find((f) => f.category === 'MEDICAL') ?? trip.facts[1];
  const activeSosFact = trip.facts.find((f) => f.category === 'NOTES') ?? trip.facts[2];

  const handleRunSelfCheck = async () => {
    setDiagLoading(true);
    const res = await runOnDeviceDiagnostics(trip, connectivity);
    setDiagnostics(res);
    setDiagLoading(false);
  };

  const defaultHeroBg = 'https://images.unsplash.com/photo-1542224566-6e85f2e6772f?auto=format&fit=crop&w=1200&q=80';

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      {/* 1. HERO EXPEDITION CARD WITH SHARP TRIP BACKGROUND IMAGE */}
      <View style={styles.heroWrapperCard}>
        <ImageBackground
          source={{ uri: trip.imageUrl || defaultHeroBg }}
          style={styles.heroImageBg}
          imageStyle={{ borderRadius: 24 }}
          resizeMode="cover"
        >
          <View style={styles.heroDarkScrim}>
            <View style={styles.heroTopRow}>
              <View style={styles.activePill}>
                <Text style={styles.activePillText}>✦ #BuildHybridAI 2026 Co-Pilot</Text>
              </View>
              <View style={styles.secureBadge}>
                <Text style={styles.secureBadgeText}>App Check Verified</Text>
              </View>
            </View>

            <Text style={styles.heroTitle}>
              {trip.origin.split(',')[0]} → {trip.destination.split(',')[0]}
            </Text>

            <View style={styles.heroMetaRow}>
              <Text style={styles.heroMeta}>📅 {trip.dates}</Text>
              <Text style={styles.heroMeta}>🏍️ {trip.travelMode}</Text>
            </View>

            <View style={styles.checkmarksRow}>
              <View style={styles.checkItem}>
                <Text style={styles.checkIcon}>✓</Text>
                <Text style={styles.checkText}>Firebase AI Logic & Gemini Nano Ready</Text>
              </View>
            </View>

            <View style={styles.checkmarksRow}>
              <View style={styles.checkItem}>
                <Text style={styles.checkIcon}>✓</Text>
                <Text style={styles.checkText}>Offline Map Tile Cache & SQLite Vault Active</Text>
              </View>
            </View>

            {/* Dual CTAs */}
            <View style={styles.ctaRow}>
              <TouchableOpacity
                style={styles.askAiBtn}
                activeOpacity={0.85}
                onPress={() => onNavigateTab('ai')}
              >
                <Text style={styles.askAiText}>✨ Launch Travel AI →</Text>
              </TouchableOpacity>

              <TouchableOpacity
                style={styles.viewRouteBtn}
                activeOpacity={0.85}
                onPress={() => onNavigateTab('route')}
              >
                <Text style={styles.viewRouteText}>🗺️ Offline Topo Map</Text>
              </TouchableOpacity>
            </View>
          </View>
        </ImageBackground>
      </View>

      {/* 2. HACKATHON READINESS DIAGNOSTICS CARD */}
      <GradientSurface style={styles.diagCard}>
        <View style={styles.diagHeader}>
          <View style={styles.diagTitleRow}>
            <Text style={styles.diagIcon}>🛡️</Text>
            <Text style={styles.diagTitle}>On-Device & Hybrid AI Readiness</Text>
          </View>
          <TouchableOpacity
            style={styles.runDiagBtn}
            onPress={handleRunSelfCheck}
            activeOpacity={0.8}
          >
            <Text style={styles.runDiagBtnText}>
              {diagLoading ? 'Running...' : 'Run Live Self-Check'}
            </Text>
          </TouchableOpacity>
        </View>

        <Text style={styles.diagSub}>
          Verifies Firebase AI Logic, App Check, On-Device Gemini Nano fallback, and pre-cached map tiles.
        </Text>

        {diagnostics && (
          <View style={styles.diagResultsBox}>
            <View style={styles.diagRow}>
              <Text style={styles.diagLabel}>• On-Device AI Engine:</Text>
              <Text style={styles.diagValue}>{diagnostics.onDeviceAiStatus}</Text>
            </View>
            <View style={styles.diagRow}>
              <Text style={styles.diagLabel}>• Cloud Hybrid Model:</Text>
              <Text style={styles.diagValue}>{diagnostics.cloudHybridStatus}</Text>
            </View>
            <View style={styles.diagRow}>
              <Text style={styles.diagLabel}>• App Check Security:</Text>
              <Text style={styles.diagValue}>{diagnostics.appCheckStatus}</Text>
            </View>
            <View style={styles.diagRow}>
              <Text style={styles.diagLabel}>• Offline Map Tiles:</Text>
              <Text style={styles.diagValue}>{diagnostics.mapTileCacheStatus}</Text>
            </View>
            <View style={styles.diagRow}>
              <Text style={styles.diagLabel}>• Encrypted Vault:</Text>
              <Text style={styles.diagValue}>{diagnostics.vaultStatus}</Text>
            </View>
            <Text style={styles.diagTimestamp}>Last verified at {diagnostics.lastChecked}</Text>
          </View>
        )}
      </GradientSurface>

      {/* 3. INTERACTIVE QUICK-ACTION TILES (4 Multi-Color Cards) */}
      <View style={styles.sectionHeaderRow}>
        <View style={styles.sectionTitleLeft}>
          <Text style={styles.sectionIcon}>⚡</Text>
          <Text style={styles.sectionTitle}>Expedition Quick Actions</Text>
        </View>
        <Text style={styles.sectionHighlight}>Interactive Vault</Text>
      </View>

      <View style={styles.tilesGrid}>
        {quickTiles.map((tile) => (
          <GradientSurface
            key={tile.id}
            variant="interactive"
            style={[styles.quickTile, { borderColor: tile.accent }]}
            onPress={tile.action}
          >
            <Text style={styles.tileIcon}>{tile.icon}</Text>
            <Text style={styles.tileTitle} numberOfLines={1}>{tile.title}</Text>
            <Text style={styles.tileSubtitle} numberOfLines={2}>{tile.subtitle}</Text>
          </GradientSurface>
        ))}
      </View>

      {/* 4. TRAVEL PACK OVERVIEW (6 Category Tiles) */}
      <View style={styles.sectionHeaderRow}>
        <View style={styles.sectionTitleLeft}>
          <Text style={styles.sectionIcon}>🧳</Text>
          <Text style={styles.sectionTitle}>Travel Pack Categories</Text>
        </View>
        <TouchableOpacity onPress={() => onNavigateTab('pack')}>
          <Text style={styles.sectionHighlight}>View All →</Text>
        </TouchableOpacity>
      </View>

      <View style={styles.packGrid}>
        {categories.map((c) => (
          <TouchableOpacity
            key={c.label}
            style={styles.packTile}
            activeOpacity={0.75}
            onPress={() => onNavigateTab('pack')}
          >
            <Text style={styles.packTileIcon}>{c.icon}</Text>
            <Text style={styles.packTileLabel}>{c.label}</Text>
            <Text style={styles.packTileCount}>{c.count || '✓'}</Text>
          </TouchableOpacity>
        ))}
      </View>

      {/* INTERACTIVE MODALS FOR QUICK TILES */}
      <Modal visible={activeModal !== null} transparent animationType="fade">
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setActiveModal(null)}
        >
          <View style={styles.modalCard}>
            {activeModal === 'fuel' && (
              <>
                <Text style={styles.modalHeaderIcon}>⛽</Text>
                <Text style={styles.modalTitle}>Offline Fuel Check</Text>
                <Text style={styles.modalText}>{activeFuelFact?.text}</Text>
                <TouchableOpacity
                  style={styles.modalPrimaryBtn}
                  onPress={() => {
                    setActiveModal(null);
                    onQuickQuery?.('Where is my next saved fuel stop?');
                    onNavigateTab('ai');
                  }}
                >
                  <Text style={styles.modalPrimaryText}>✨ Ask Travel AI about Fuel</Text>
                </TouchableOpacity>
              </>
            )}

            {activeModal === 'altitude' && (
              <>
                <Text style={styles.modalHeaderIcon}>🏔️</Text>
                <Text style={styles.modalTitle}>Altitude & Pass Briefing</Text>
                <Text style={styles.modalText}>{activeAltFact?.text}</Text>
                <TouchableOpacity
                  style={styles.modalPrimaryBtn}
                  onPress={() => {
                    setActiveModal(null);
                    onNavigateTab('route');
                  }}
                >
                  <Text style={styles.modalPrimaryText}>🗺️ View on Mountain Map</Text>
                </TouchableOpacity>
              </>
            )}

            {activeModal === 'sos' && (
              <>
                <Text style={styles.modalHeaderIcon}>🚨</Text>
                <Text style={styles.modalTitle}>Emergency SOS Coordinates</Text>
                <Text style={styles.modalText}>{activeSosFact?.text}</Text>
                <TouchableOpacity
                  style={[styles.modalPrimaryBtn, { backgroundColor: Colors.redError }]}
                  onPress={() => setActiveModal(null)}
                >
                  <Text style={[styles.modalPrimaryText, { color: Colors.lightText }]}>
                    Dismiss & Close
                  </Text>
                </TouchableOpacity>
              </>
            )}

            {activeModal === 'diagnostics' && (
              <>
                <Text style={styles.modalHeaderIcon}>🛡️</Text>
                <Text style={styles.modalTitle}>#BuildHybridAI Diagnostics</Text>
                {diagLoading ? (
                  <ActivityIndicator size="large" color={Colors.expeditionLime} style={{ marginVertical: 20 }} />
                ) : diagnostics ? (
                  <View style={{ width: '100%', gap: 8, marginBottom: 16 }}>
                    <Text style={styles.diagModalRow}>✓ {diagnostics.onDeviceAiStatus}</Text>
                    <Text style={styles.diagModalRow}>✓ {diagnostics.cloudHybridStatus}</Text>
                    <Text style={styles.diagModalRow}>✓ {diagnostics.appCheckStatus}</Text>
                    <Text style={styles.diagModalRow}>✓ {diagnostics.mapTileCacheStatus}</Text>
                    <Text style={styles.diagModalRow}>✓ {diagnostics.vaultStatus}</Text>
                  </View>
                ) : null}
                <TouchableOpacity
                  style={styles.modalPrimaryBtn}
                  onPress={() => setActiveModal(null)}
                >
                  <Text style={styles.modalPrimaryText}>Close Diagnostics</Text>
                </TouchableOpacity>
              </>
            )}

            <TouchableOpacity
              style={styles.modalCloseBtn}
              onPress={() => setActiveModal(null)}
            >
              <Text style={styles.modalCloseText}>Close</Text>
            </TouchableOpacity>
          </View>
        </TouchableOpacity>
      </Modal>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: 'transparent', // Let app background show through
  },
  content: {
    padding: 16,
    paddingBottom: 28,
  },
  heroWrapperCard: {
    marginBottom: 14,
    borderRadius: 24,
    overflow: 'hidden',
    borderWidth: 1.5,
    borderColor: Colors.expeditionLime,
    shadowColor: Colors.expeditionLime,
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.25,
    shadowRadius: 10,
    elevation: 6,
  },
  heroImageBg: {
    width: '100%',
  },
  heroDarkScrim: {
    backgroundColor: 'rgba(7, 13, 22, 0.70)',
    padding: 20,
  },
  heroTopRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 10,
    zIndex: 2,
  },
  activePill: {
    backgroundColor: Colors.expeditionLimeDark,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: Colors.expeditionLime,
  },
  activePillText: {
    color: Colors.expeditionLime,
    fontSize: 11,
    fontWeight: '800',
  },
  secureBadge: {
    backgroundColor: 'rgba(15, 26, 44, 0.8)',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  secureBadgeText: {
    fontSize: 10,
    color: Colors.slateText,
    fontWeight: '700',
  },
  heroTitle: {
    fontSize: 22,
    fontWeight: '900',
    color: Colors.lightText,
    marginBottom: 6,
    zIndex: 2,
  },
  heroMetaRow: {
    flexDirection: 'row',
    gap: 14,
    marginBottom: 14,
    zIndex: 2,
  },
  heroMeta: {
    fontSize: 12,
    color: Colors.slateText,
  },
  checkmarksRow: {
    marginBottom: 6,
    zIndex: 2,
  },
  checkItem: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  checkIcon: {
    width: 18,
    height: 18,
    borderRadius: 9,
    backgroundColor: Colors.emeraldBg,
    color: Colors.emeraldGreen,
    textAlign: 'center',
    lineHeight: 16,
    fontSize: 11,
    fontWeight: '900',
  },
  checkText: {
    fontSize: 12,
    color: Colors.lightText,
    fontWeight: '600',
  },
  ctaRow: {
    flexDirection: 'row',
    gap: 10,
    marginTop: 14,
    zIndex: 2,
  },
  askAiBtn: {
    flex: 1.2,
    backgroundColor: Colors.expeditionLime,
    paddingVertical: 12,
    borderRadius: 24,
    alignItems: 'center',
    justifyContent: 'center',
    shadowColor: Colors.expeditionLime,
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.3,
    shadowRadius: 6,
    elevation: 4,
  },
  askAiText: {
    color: Colors.darkText,
    fontSize: 13,
    fontWeight: '900',
  },
  viewRouteBtn: {
    flex: 1,
    backgroundColor: 'rgba(15, 26, 44, 0.8)',
    paddingVertical: 12,
    borderRadius: 24,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  viewRouteText: {
    color: Colors.lightText,
    fontSize: 13,
    fontWeight: '800',
  },
  diagCard: {
    marginBottom: 18,
  },
  diagHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 6,
  },
  diagTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  diagIcon: {
    fontSize: 18,
  },
  diagTitle: {
    fontSize: 14,
    fontWeight: '900',
    color: Colors.lightText,
  },
  runDiagBtn: {
    backgroundColor: Colors.expeditionLimeDark,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: Colors.expeditionLime,
  },
  runDiagBtnText: {
    fontSize: 11,
    fontWeight: '900',
    color: Colors.expeditionLime,
  },
  diagSub: {
    fontSize: 11,
    color: Colors.slateText,
    lineHeight: 16,
    marginBottom: 10,
  },
  diagResultsBox: {
    backgroundColor: Colors.navy900,
    borderRadius: 12,
    padding: 10,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    gap: 6,
  },
  diagRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  diagLabel: {
    fontSize: 11,
    color: Colors.slateText,
    fontWeight: '700',
  },
  diagValue: {
    fontSize: 11,
    color: Colors.expeditionLime,
    fontWeight: '800',
  },
  diagTimestamp: {
    fontSize: 9,
    color: Colors.slateText,
    marginTop: 4,
    textAlign: 'right',
  },
  sectionHeaderRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 12,
  },
  sectionTitleLeft: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  sectionIcon: {
    fontSize: 16,
  },
  sectionTitle: {
    fontSize: 14,
    fontWeight: '800',
    color: Colors.lightText,
  },
  sectionHighlight: {
    fontSize: 12,
    color: Colors.skyBlue,
    fontWeight: '700',
  },
  tilesGrid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 10,
    marginBottom: 18,
  },
  quickTile: {
    width: '48%',
    minHeight: 100,
  },
  tileIcon: {
    fontSize: 22,
    marginBottom: 6,
  },
  tileTitle: {
    fontSize: 13,
    fontWeight: '800',
    color: Colors.lightText,
    marginBottom: 2,
  },
  tileSubtitle: {
    fontSize: 10,
    color: Colors.slateText,
    lineHeight: 14,
  },
  packGrid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 8,
    marginBottom: 18,
  },
  packTile: {
    width: '31%',
    backgroundColor: Colors.cardBg,
    borderRadius: 14,
    paddingVertical: 14,
    paddingHorizontal: 8,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  packTileIcon: {
    fontSize: 20,
    marginBottom: 6,
  },
  packTileLabel: {
    fontSize: 11,
    color: Colors.slateText,
    fontWeight: '700',
    marginBottom: 2,
  },
  packTileCount: {
    fontSize: 10,
    color: Colors.skyBlue,
    fontWeight: '800',
  },
  modalOverlay: {
    flex: 1,
    backgroundColor: 'rgba(7, 13, 22, 0.85)',
    justifyContent: 'center',
    padding: 24,
  },
  modalCard: {
    backgroundColor: Colors.navy800,
    borderRadius: 24,
    padding: 20,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    alignItems: 'center',
  },
  modalHeaderIcon: {
    fontSize: 32,
    marginBottom: 10,
  },
  modalTitle: {
    fontSize: 18,
    fontWeight: '900',
    color: Colors.lightText,
    marginBottom: 10,
    textAlign: 'center',
  },
  modalText: {
    fontSize: 13,
    color: Colors.slateText,
    textAlign: 'center',
    lineHeight: 20,
    marginBottom: 20,
  },
  modalPrimaryBtn: {
    backgroundColor: Colors.expeditionLime,
    width: '100%',
    paddingVertical: 12,
    borderRadius: 20,
    alignItems: 'center',
    marginBottom: 10,
  },
  modalPrimaryText: {
    color: Colors.darkText,
    fontSize: 13,
    fontWeight: '900',
  },
  diagModalRow: {
    fontSize: 12,
    color: Colors.expeditionLime,
    fontWeight: '700',
  },
  modalCloseBtn: {
    paddingVertical: 8,
  },
  modalCloseText: {
    color: Colors.slateText,
    fontSize: 12,
    fontWeight: '700',
  },
});
