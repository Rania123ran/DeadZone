import React, { useState } from 'react';
import { ImageBackground, Modal, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { AlertTriangle, ArrowRight, ChevronRight, Fuel, LibraryBig, Map, MessageCircle, Mountain, Settings2 } from 'lucide-react-native';
import { Colors } from '../theme/colors';
import { IconSize, Radius, Space, Type } from '../theme/tokens';
import { AppTab, ConnectivityState, Trip } from '../types';

interface Props {
  trip: Trip;
  availableTrips: Trip[];
  onSelectTrip: (trip: Trip) => void;
  onAddTrip: (trip: Trip) => void;
  connectivity: ConnectivityState;
  simulation: boolean;
  onNavigateTab: (tab: AppTab) => void;
  onQuickQuery?: (query: string) => void;
}

type Panel = 'fuel' | 'terrain' | 'emergency' | 'diagnostics';

export function HomeScreen({ trip, connectivity, simulation, onNavigateTab, onQuickQuery }: Props) {
  const [panel, setPanel] = useState<Panel | null>(null);
  const [origin, destination] = [trip.origin, trip.destination].map(name => name.split(',')[0]);
  const distance = trip.stages.reduce((total, stage) => total + stage.distanceKm, 0);
  const duration = trip.stages.reduce((total, stage) => total + stage.durationMinutes, 0);
  const status = connectivity === 'ONLINE' ? 'Online' : connectivity === 'OFFLINE' ? 'Offline' : 'Connection unconfirmed';
  const fuel = trip.facts.find(fact => fact.category === 'FUEL');
  const terrain = trip.facts.find(fact => fact.category === 'ROUTE');
  const emergency = trip.facts.filter(fact => /emergency|rescue|helpline/i.test(fact.title));

  const fallbackHero = 'https://images.unsplash.com/photo-1530122037265-a5f1f91d3b99?auto=format&fit=crop&w=1200&q=80';
  const heroUri = trip.imageUrl || fallbackHero;
  const [imgError, setImgError] = useState(false);

  React.useEffect(() => {
    setImgError(false);
  }, [trip.id, trip.imageUrl]);

  const rows = [
    { key: 'fuel', title: 'Fuel along the route', Icon: Fuel },
    { key: 'terrain', title: 'Terrain briefing', Icon: Mountain },
    { key: 'emergency', title: 'Emergency information', Icon: AlertTriangle },
    { key: 'diagnostics', title: 'Connectivity & diagnostics', Icon: Settings2 },
  ] as const;
  const depart = (tab: AppTab) => { setPanel(null); onNavigateTab(tab); };

  return (
    <ScrollView contentContainerStyle={styles.content}>
      <ImageBackground
        source={{ uri: imgError ? fallbackHero : heroUri }}
        onError={() => setImgError(true)}
        style={styles.hero}
        imageStyle={styles.heroImage}
      >
        <View style={styles.heroShade}>
          <View style={styles.heroTop}>
            <Text style={[Type.caption, styles.eyebrow]}>CURRENT EXPEDITION</Text>
            <Text style={[Type.caption, styles.status]}>{simulation ? 'Preview · ' : ''}{status}</Text>
          </View>
          <Text style={Type.display}>{origin} → {destination}</Text>
          {trip.dates ? <Text style={Type.body}>{trip.dates}</Text> : null}
        </View>
      </ImageBackground>

      <View style={styles.route}>
        <View style={styles.track}><View style={styles.dot} /><View style={styles.line} /><View style={[styles.dot, styles.end]} /></View>
        <View style={styles.routeLabels}>
          <Text style={[Type.caption, styles.routeOrigin]}>{origin}</Text>
          <Text style={[Type.caption, styles.routeDestination]}>{destination}</Text>
        </View>
        {trip.stops.length > 1 ? <Text style={Type.label}>First planned stop · {trip.stops[1].shortName}</Text> : null}
        {distance > 0 || duration > 0 ? (
          <Text style={Type.caption}>Saved itinerary · {[distance > 0 && `${distance} km`, duration > 0 && `${Math.floor(duration / 60)} h ${duration % 60} min estimated`].filter(Boolean).join(' · ')}</Text>
        ) : null}
      </View>

      <View style={styles.actions}>
        <Pressable accessibilityRole="button" onPress={() => depart('ai')} style={({ pressed }) => [styles.action, styles.primary, pressed && styles.pressed]}>
          <MessageCircle size={IconSize.md} color={Colors.darkText} />
          <Text style={[Type.label, styles.primaryText]}>Travel AI</Text>
        </Pressable>
        <Pressable accessibilityRole="button" onPress={() => depart('route')} style={({ pressed }) => [styles.action, pressed && styles.pressed]}>
          <Map size={IconSize.md} color={Colors.lightText} />
          <Text style={Type.label}>Route map</Text>
        </Pressable>
      </View>

      <Pressable accessibilityRole="button" onPress={() => depart('pack')} style={({ pressed }) => [styles.pack, pressed && styles.pressed]}>
        <LibraryBig color={Colors.expeditionLime} size={IconSize.lg} />
        <View style={styles.rowBody}><Text style={Type.title}>Travel Pack</Text><Text style={Type.caption}>{trip.facts.length} trip references available in this app</Text></View>
        <ArrowRight size={IconSize.md} color={Colors.slateText} />
      </Pressable>

      <Text style={Type.title}>Quick actions</Text>
      <View style={styles.list}>
        {rows.map(({ key, title, Icon }) => (
          <Pressable key={key} accessibilityRole="button" onPress={() => setPanel(key)} style={({ pressed }) => [styles.row, pressed && styles.pressed]}>
            <Icon size={IconSize.md} strokeWidth={1.8} color={key === 'emergency' ? Colors.redError : Colors.slateText} />
            <Text style={[Type.label, styles.rowBody]}>{title}</Text>
            <ChevronRight size={IconSize.sm} color={Colors.slateText} />
          </Pressable>
        ))}
      </View>

      <Modal visible={panel !== null} transparent animationType="fade" onRequestClose={() => setPanel(null)}>
        <View style={styles.scrim}>
          <View style={styles.dialog}>
            <Text style={Type.title}>{rows.find(row => row.key === panel)?.title}</Text>
            <ScrollView style={styles.dialogBody}>
              {panel === 'fuel' && <Text style={Type.body}>{fuel?.text ?? 'No fuel information is saved for this trip.'}</Text>}
              {panel === 'terrain' && <Text style={Type.body}>{terrain?.text ?? 'No terrain briefing is saved for this trip.'}</Text>}
              {panel === 'emergency' && (emergency.length ? emergency.map(fact => <View key={fact.id} style={styles.fact}><Text style={Type.label}>{fact.title}</Text><Text style={Type.body}>{fact.text}</Text></View>) : <Text style={Type.body}>No emergency contacts are listed for this trip.</Text>)}
              {panel === 'diagnostics' && <>
                <Text style={Type.body}>{simulation ? 'Connectivity preview · ' : 'Device connection · '}{status}</Text>
                <Text style={Type.body}>
                  {connectivity === 'ONLINE'
                    ? 'Online: Powered by live Firebase AI Logic (gemini-1.5-flash) with App Check verification.'
                    : 'Offline: Operating on local Offline Trip Vault references and cached OpenTopoMap tiles.'}
                </Text>
              </>}
            </ScrollView>
            {panel === 'fuel' && <Pressable style={styles.row} onPress={() => { setPanel(null); onQuickQuery?.('Where is my next saved fuel stop?'); }}><Text style={Type.label}>Ask about fuel</Text></Pressable>}
            {panel === 'terrain' && <Pressable style={styles.row} onPress={() => depart('route')}><Text style={Type.label}>Open route map</Text></Pressable>}
            <Pressable accessibilityRole="button" style={styles.row} onPress={() => setPanel(null)}><Text style={Type.label}>Close</Text></Pressable>
          </View>
        </View>
      </Modal>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  content: { paddingHorizontal: Space.lg, paddingBottom: Space.xl, gap: Space.lg },
  hero: { borderRadius: Radius.lg, overflow: 'hidden', backgroundColor: '#0F1A2A', borderWidth: 1, borderColor: Colors.cardBorder },
  heroImage: { borderRadius: Radius.lg, resizeMode: 'cover' },
  heroShade: { minHeight: 180, backgroundColor: 'rgba(7, 13, 22, 0.52)', padding: Space.lg, gap: Space.xs, justifyContent: 'flex-end' },
  heroTop: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', gap: Space.sm, marginBottom: Space.xl },
  eyebrow: { fontWeight: '700', letterSpacing: 1.25, color: Colors.lightText },
  status: { color: Colors.expeditionLime, fontWeight: '600' },
  route: { gap: Space.xs, paddingHorizontal: Space.xs },
  track: { flexDirection: 'row', alignItems: 'center', gap: Space.xs },
  dot: { width: 8, height: 8, borderRadius: 4, backgroundColor: Colors.expeditionLime },
  end: { backgroundColor: Colors.slateText },
  line: { flex: 1, height: 2, backgroundColor: Colors.cardBorder },
  routeLabels: { flexDirection: 'row', gap: Space.sm },
  routeOrigin: { flex: 1 },
  routeDestination: { flex: 1, textAlign: 'right' },
  actions: { flexDirection: 'row', gap: Space.sm },
  action: { flex: 1, minHeight: 48, padding: Space.sm, flexDirection: 'row', gap: Space.sm, justifyContent: 'center', alignItems: 'center', backgroundColor: Colors.cardBg, borderRadius: Radius.md },
  primary: { backgroundColor: Colors.expeditionLime },
  primaryText: { color: Colors.darkText },
  pack: { minHeight: 66, padding: Space.md, flexDirection: 'row', alignItems: 'center', gap: Space.md, backgroundColor: Colors.cardBg, borderRadius: Radius.md },
  rowBody: { flex: 1 },
  list: { backgroundColor: Colors.navy800, borderRadius: Radius.md, overflow: 'hidden' },
  row: { minHeight: 48, flexDirection: 'row', alignItems: 'center', gap: Space.md, paddingHorizontal: Space.md, borderBottomWidth: StyleSheet.hairlineWidth, borderColor: Colors.cardBorder },
  pressed: { opacity: 0.76 },
  scrim: { flex: 1, justifyContent: 'center', padding: Space.xl, backgroundColor: '#000A' },
  dialog: { maxHeight: '85%', backgroundColor: Colors.cardBg, padding: Space.lg, borderRadius: Radius.lg, gap: Space.md },
  dialogBody: { flexGrow: 0 },
  fact: { marginBottom: Space.md },
});
