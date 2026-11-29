import React, { useState, useMemo } from 'react';
import {
  View,
  Text,
  StyleSheet,
  ScrollView,
  TouchableOpacity,
  TextInput,
  Modal,
} from 'react-native';
import { X, Camera, Fuel, Mountain, Plus, Search } from 'lucide-react-native';
import { Colors } from '../theme/colors';
import { RouteCoordinate, Trip } from '../types';
import { GradientSurface } from '../components/GradientSurface';
import { OfflineTopoMap } from '../components/OfflineTopoMap';
import { TravelMode } from '../services/routingService';

interface Props {
  trip: Trip;
  focusCoordinate?: RouteCoordinate | null;
  connectivity: 'ONLINE' | 'WEAK' | 'OFFLINE';
  onAskAi: (question: string) => void;
}

type DrawerTab = 'stages' | 'stops' | 'photos' | 'hidden';

interface TrackWaypoint {
  id: string;
  title: string;
  shortName: string;
  category: 'START' | 'STOP' | 'FUEL' | 'MEDICAL' | 'HOTEL' | 'END';
  distanceKm: number;
  percentage: number;
  elevationMeters?: number;
  latitude: number;
  longitude: number;
  isFuel: boolean;
}

export const RouteScreen: React.FC<Props> = ({ trip, connectivity, onAskAi, focusCoordinate }) => {
  const [drawerTab, setDrawerTab] = useState<DrawerTab>('hidden');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedWaypointId, setSelectedWaypointId] = useState<string | null>(null);
  const [isFullScreenMap, setIsFullScreenMap] = useState<boolean>(false);
  const [cameraMode, setCameraMode] = useState<'NAVIGATE' | 'OVERVIEW'>('NAVIGATE');
  const [targetStopIndex, setTargetStopIndex] = useState<number>(0);
  const [travelMode, setTravelMode] = useState<TravelMode>('car');

  const cumulativeStageDistances = useMemo(() => {
    let acc = 0;
    const stageCum: number[] = [0];
    trip.stages.forEach((s) => {
      acc += s.distanceKm;
      stageCum.push(acc);
    });
    return stageCum;
  }, [trip]);

  const alongTrackWaypoints = useMemo<TrackWaypoint[]>(() => {
    const list: TrackWaypoint[] = [];

    trip.stops.forEach((stop, index) => {
      const dist = cumulativeStageDistances[index] ?? 0;
      const isStart = index === 0;
      const isEnd = index === trip.stops.length - 1;

      list.push({
        id: stop.id,
        title: stop.name,
        shortName: isStart ? 'S' : isEnd ? 'E' : `${index}`,
        category: isStart ? 'START' : isEnd ? 'END' : 'STOP',
        distanceKm: dist,
        percentage: 0,
        elevationMeters: stop.elevationMeters,
        latitude: stop.coordinate.latitude,
        longitude: stop.coordinate.longitude,
        isFuel: false,
      });
    });

    trip.resources.forEach((res) => {
      const dist = res.distanceKm ?? 0;
      const isFuel = res.category === 'FUEL';

      list.push({
        id: res.id,
        title: res.name,
        shortName: res.name,
        category: isFuel ? 'FUEL' : res.category === 'MEDICAL' ? 'MEDICAL' : 'HOTEL',
        distanceKm: dist,
        percentage: 0,
        latitude: res.coordinate.latitude,
        longitude: res.coordinate.longitude,
        isFuel,
      });
    });

    const sorted = list.sort((a, b) => a.distanceKm - b.distanceKm);
    const total = sorted.length;

    return sorted.map((wp, idx) => ({
      ...wp,
      percentage: total > 1 ? 8 + (idx / (total - 1)) * 84 : 50,
    }));
  }, [trip, cumulativeStageDistances]);

  const selectedWaypoint = useMemo(() => {
    if (!selectedWaypointId) return null;
    return alongTrackWaypoints.find((w) => w.id === selectedWaypointId) ?? null;
  }, [selectedWaypointId, alongTrackWaypoints]);

  const filteredResources = useMemo(() => {
    const q = searchQuery.toLowerCase().trim();
    if (!q) return trip.resources;
    return trip.resources.filter(
      (r) => r.name.toLowerCase().includes(q) || r.category.toLowerCase().includes(q)
    );
  }, [searchQuery, trip.resources]);

  const photoSpots = useMemo(() => {
    return trip.resources.filter((r) => r.category === 'PHOTO' || r.category === 'GHAT');
  }, [trip.resources]);

  const handleSelectStage = (index: number) => {
    setTargetStopIndex(index);
    setCameraMode('NAVIGATE');
  };

  const renderDrawerContent = () => (
    <View style={styles.drawerContentContainer}>
      {/* Drawer Header Tabs */}
      <View style={styles.drawerTabsRow}>
        <TouchableOpacity
          style={[styles.drawerTabBtn, drawerTab === 'stages' && styles.drawerTabBtnActive]}
          onPress={() => setDrawerTab('stages')}
        >
          <Text style={[styles.drawerTabText, drawerTab === 'stages' && styles.drawerTabTextActive]}>
            Stages ({trip.stages.length})
          </Text>
        </TouchableOpacity>

        <TouchableOpacity
          style={[styles.drawerTabBtn, drawerTab === 'stops' && styles.drawerTabBtnActive]}
          onPress={() => setDrawerTab('stops')}
        >
          <Text style={[styles.drawerTabText, drawerTab === 'stops' && styles.drawerTabTextActive]}>
            Stops ({trip.resources.length})
          </Text>
        </TouchableOpacity>

        <TouchableOpacity
          style={[styles.drawerTabBtn, drawerTab === 'photos' && styles.drawerTabBtnActive]}
          onPress={() => setDrawerTab('photos')}
        >
          <Text style={[styles.drawerTabText, drawerTab === 'photos' && styles.drawerTabTextActive]}>
             Photo Spots & Ghats ({photoSpots.length})
          </Text>
        </TouchableOpacity>

        <TouchableOpacity
          style={styles.drawerHideBtn}
          onPress={() => setDrawerTab('hidden')}
        >
          <Text style={styles.drawerHideText}>Hide </Text>
        </TouchableOpacity>
      </View>

      {/* Offline Search Bar */}
      <View style={styles.searchBar}>
        <Search size={17} color={Colors.slateText} />
        <TextInput
          style={styles.searchInput}
          placeholder="Search route stops, ghats & photo spots..."
          placeholderTextColor={Colors.slateText}
          value={searchQuery}
          onChangeText={setSearchQuery}
        />
        {searchQuery.length > 0 && (
          <TouchableOpacity onPress={() => setSearchQuery('')} style={styles.searchClearBtn}>
            <X size={17} color="#A3AFBD" />
          </TouchableOpacity>
        )}
      </View>

      {/* Tab Content List */}
      <ScrollView style={styles.drawerScrollList} contentContainerStyle={styles.listContainer}>
        {drawerTab === 'stages' &&
          trip.stages.map((stage, index) => {
            const [signalBg, signalColor] =
              stage.signalState === 'Good'
                ? [Colors.emeraldBg, Colors.emeraldGreen]
                : stage.signalState === 'Weak'
                ? [Colors.amberBg, Colors.amberWarning]
                : [Colors.redBg, Colors.redError];

            return (
              <GradientSurface
                key={stage.id}
                style={[styles.stageCard, targetStopIndex === index && { borderLeftColor: Colors.expeditionLime, borderLeftWidth: 2 }]}
                onPress={() => handleSelectStage(index)}
              >
                <View style={styles.stageIndexCircle}>
                  <Text style={styles.stageIndexText}>{index + 1}</Text>
                </View>
                <View style={styles.stageInfo}>
                  <Text style={styles.stageTitle}>
                    {stage.fromName} → {stage.toName}
                  </Text>
                  <Text style={styles.stageMeta}>
                    ~ {stage.distanceKm} km · {Math.floor(stage.durationMinutes / 60)}h{' '}
                    {stage.durationMinutes % 60}m saved estimate
                  </Text>
                </View>
                <View style={[styles.signalBadge, { backgroundColor: signalBg }]}>
                  <Text style={[styles.signalText, { color: signalColor }]}>
                    Saved · {stage.signalState}
                  </Text>
                </View>
              </GradientSurface>
            );
          })}

        {drawerTab === 'stops' &&
          filteredResources.map((res) => {
            const isFuel = res.category === 'FUEL';
            const isSelected = selectedWaypointId === res.id;
            return (
              <GradientSurface
                key={res.id}
                style={[styles.resCard, isSelected && styles.resCardSelected]}
              >
                <View
                  style={[
                    styles.resIconBox,
                    { backgroundColor: isFuel ? Colors.amberBg : Colors.skyBlueBg },
                  ]}
                >
                  {isFuel ? <Fuel size={18} color={Colors.amberWarning} /> : <Plus size={18} color={Colors.slateText} />}
                </View>
                <View style={styles.resInfo}>
                  <Text style={styles.resName}>{res.name}</Text>
                  <Text style={styles.resMeta}>
                    {res.category} • km {res.distanceKm ?? 'Along Track'} • Lat:{' '}
                    {res.coordinate.latitude.toFixed(3)}
                  </Text>
                </View>
                <TouchableOpacity
                  style={styles.resMapBtn}
                  onPress={() => setSelectedWaypointId(res.id)}
                >
                  <Text style={styles.resMapText}>Focus</Text>
                </TouchableOpacity>
              </GradientSurface>
            );
          })}

        {drawerTab === 'photos' &&
          photoSpots.map((spot) => {
            const isGhat = spot.category === 'GHAT';
            const isSelected = selectedWaypointId === spot.id;
            return (
              <GradientSurface
                key={spot.id}
                style={[styles.resCard, isSelected && styles.resCardSelected]}
              >
                <View
                  style={[
                    styles.resIconBox,
                    { backgroundColor: isGhat ? Colors.redBg : Colors.skyBlueBg },
                  ]}
                >
                  {isGhat ? <Mountain size={18} color={Colors.slateText} /> : <Camera size={18} color={Colors.slateText} />}
                </View>
                <TouchableOpacity style={styles.resInfo} activeOpacity={0.8} onPress={() => setSelectedWaypointId(spot.id)}>
                  <Text style={styles.resName}>{spot.name}</Text>
                  <Text style={styles.resMeta}>
                    {spot.category} • Elev: {spot.elevationMeters ?? 'High'}m • {spot.description || 'Scenic viewpoint.'}
                  </Text>
                </TouchableOpacity>
                <View style={{ flexDirection: 'row', gap: 6 }}>
                  <TouchableOpacity
                    style={styles.resMapBtn}
                    onPress={() => setSelectedWaypointId(spot.id)}
                  >
                    <Text style={styles.resMapText}>Focus</Text>
                  </TouchableOpacity>
                  <TouchableOpacity
                    style={styles.resMapBtn}
                    onPress={() => onAskAi(`Tell me about ${spot.name} along ${trip.title}`)}
                  >
                    <Text style={styles.resMapText}>Ask AI</Text>
                  </TouchableOpacity>
                </View>
              </GradientSurface>
            );
          })}
      </ScrollView>
    </View>
  );

  return (
    <View style={styles.container}>
      {/* MAP-FIRST FULL-FOCUS LAYOUT (~72% height when drawer open, 100% when hidden) */}
      <View style={[styles.mapFocusArea, drawerTab === 'hidden' && styles.mapFocusAreaFull]}>
        <OfflineTopoMap
          trip={trip}
          connectivity={connectivity}
          onSelectWaypoint={(id) => setSelectedWaypointId(id)}
          isFullScreen={false}
          onToggleFullScreen={() => setIsFullScreenMap(true)}
          cameraMode={cameraMode}
          onToggleCameraMode={(mode) => setCameraMode(mode)}
          focusCoordinate={focusCoordinate}
          targetStopIndex={targetStopIndex}
          travelMode={travelMode}
          onSelectTravelMode={(mode) => setTravelMode(mode)}
        />
      </View>

      {/* Selected Checkpoint Inspection Sheet */}
      {selectedWaypoint && (
        <GradientSurface style={styles.checkpointCallout}>
          <View style={styles.calloutHeader}>
            <View style={styles.calloutTitleRow}>
              <Text style={styles.calloutCategoryBadge}>
                {selectedWaypoint.isFuel ? ' FUEL CHECKPOINT' : selectedWaypoint.category}
              </Text>
              <Text style={styles.calloutDistance}>km {selectedWaypoint.distanceKm}</Text>
            </View>
            <TouchableOpacity onPress={() => setSelectedWaypointId(null)}>
              <X size={18} color={Colors.slateText} />
            </TouchableOpacity>
          </View>

          <Text style={styles.calloutTitle}>{selectedWaypoint.title}</Text>
          <View style={styles.calloutFooter}>
            <Text style={styles.calloutMeta}>
              Lat: {selectedWaypoint.latitude.toFixed(3)}, Lon: {selectedWaypoint.longitude.toFixed(3)}
              {selectedWaypoint.elevationMeters ? ` • Elev: ${selectedWaypoint.elevationMeters}m` : ''}
            </Text>
            <TouchableOpacity
              style={styles.askCalloutBtn}
              onPress={() => onAskAi(`Tell me about checkpoint ${selectedWaypoint.title} along ${trip.title}.`)}
            >
              <Text style={styles.askCalloutText}> Ask AI about this stop →</Text>
            </TouchableOpacity>
          </View>
        </GradientSurface>
      )}

      {/* COLLAPSIBLE BOTTOM DRAWER BAR OR EXPANDED SHEET */}
      {drawerTab === 'hidden' ? (
        <TouchableOpacity
          style={styles.showDrawerBar}
          onPress={() => setDrawerTab('stages')}
          activeOpacity={0.85}
        >
          <Text style={styles.showDrawerText}>Route stages and saved stops</Text>
        </TouchableOpacity>
      ) : (
        renderDrawerContent()
      )}

      {/* FULL-SCREEN MAP MODAL */}
      <Modal visible={isFullScreenMap} animationType="slide" presentationStyle="fullScreen" onRequestClose={() => setIsFullScreenMap(false)}>
        <View style={styles.fullScreenModalContainer}>
          <OfflineTopoMap
            trip={trip}
            connectivity={connectivity}
            onSelectWaypoint={(id) => {
              setSelectedWaypointId(id);
              setIsFullScreenMap(false);
            }}
            isFullScreen={true}
            onToggleFullScreen={() => setIsFullScreenMap(false)}
            cameraMode={cameraMode}
            onToggleCameraMode={(mode) => setCameraMode(mode)}
            focusCoordinate={focusCoordinate}
          targetStopIndex={targetStopIndex}
            travelMode={travelMode}
            onSelectTravelMode={(mode) => setTravelMode(mode)}
          />
        </View>
      </Modal>
    </View>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: Colors.navy900,
  },
  mapFocusArea: {
    flex: 0.72,
    padding: 10,
    paddingBottom: 2,
  },
  mapFocusAreaFull: {
    flex: 1,
    padding: 8,
    paddingBottom: 8,
  },
  fullScreenModalContainer: {
    flex: 1,
    backgroundColor: Colors.navy900,
  },
  checkpointCallout: {
    marginHorizontal: 10,
    marginBottom: 6,
    borderWidth: 1.5,
    borderColor: Colors.expeditionLime,
  },
  calloutHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 4,
  },
  calloutTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  calloutCategoryBadge: {
    fontSize: 9,
    fontWeight: '900',
    color: Colors.expeditionLime,
    backgroundColor: Colors.expeditionLimeDark,
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 6,
  },
  calloutDistance: {
    fontSize: 10,
    fontWeight: '800',
    color: Colors.lightText,
  },
  calloutClose: {
    fontSize: 14,
    color: Colors.slateText,
    paddingHorizontal: 4,
  },
  calloutTitle: {
    fontSize: 12,
    fontWeight: '900',
    color: Colors.lightText,
    marginBottom: 4,
  },
  calloutFooter: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  calloutMeta: {
    fontSize: 10,
    color: Colors.slateText,
    flex: 1,
  },
  askCalloutBtn: {
    backgroundColor: Colors.expeditionLimeMuted,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: Colors.expeditionLime,
  },
  askCalloutText: {
    fontSize: 10,
    fontWeight: '900',
    color: Colors.expeditionLime,
  },
  showDrawerBar: {
    backgroundColor: Colors.cardBg,
    paddingVertical: 10,
    alignItems: 'center',
    borderTopWidth: 1,
    borderColor: Colors.cardBorder,
  },
  showDrawerText: {
    color: Colors.expeditionLime,
    fontWeight: '900',
    fontSize: 12,
  },
  drawerContentContainer: {
    flex: 0.28,
    backgroundColor: Colors.navy800,
    borderTopLeftRadius: 20,
    borderTopRightRadius: 20,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    paddingHorizontal: 12,
    paddingTop: 8,
  },
  drawerTabsRow: {
    flexDirection: 'row',
    alignItems: 'center',
    marginBottom: 6,
    gap: 4,
  },
  drawerTabBtn: {
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 8,
    backgroundColor: Colors.navy900,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  drawerTabBtnActive: {
    backgroundColor: Colors.expeditionLime,
    borderColor: Colors.expeditionLime,
  },
  drawerTabText: {
    fontSize: 9,
    fontWeight: '700',
    color: Colors.slateText,
  },
  drawerTabTextActive: {
    color: Colors.darkText,
    fontWeight: '900',
  },
  drawerHideBtn: {
    marginLeft: 'auto',
    paddingHorizontal: 8,
    paddingVertical: 4,
  },
  drawerHideText: {
    color: Colors.slateText,
    fontSize: 11,
    fontWeight: '800',
  },
  searchBar: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: Colors.cardBg,
    borderRadius: 12,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    marginBottom: 6,
  },
  searchIcon: {
    fontSize: 12,
    marginRight: 6,
  },
  searchInput: {
    flex: 1,
    fontSize: 11,
    color: Colors.lightText,
    padding: 0,
  },
  searchClearBtn: {
    paddingHorizontal: 4,
  },
  searchClearText: {
    color: Colors.slateText,
    fontSize: 11,
  },
  drawerScrollList: {
    flex: 1,
  },
  listContainer: {
    gap: 8,
    paddingBottom: 20,
  },
  stageCard: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: 8,
    paddingHorizontal: 10,
  },
  stageIndexCircle: {
    width: 22,
    height: 22,
    borderRadius: 11,
    backgroundColor: '#16253C',
    alignItems: 'center',
    justifyContent: 'center',
    marginRight: 10,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  stageIndexText: {
    fontSize: 10,
    fontWeight: '900',
    color: Colors.lightText,
  },
  stageInfo: {
    flex: 1,
  },
  stageTitle: {
    fontSize: 11,
    fontWeight: '900',
    color: Colors.lightText,
    marginBottom: 2,
  },
  stageMeta: {
    fontSize: 9,
    color: Colors.slateText,
  },
  signalBadge: {
    paddingHorizontal: 6,
    paddingVertical: 3,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: Colors.cardBorderSubtle,
  },
  signalText: {
    fontSize: 9,
    fontWeight: '900',
  },
  resCard: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: 8,
    paddingHorizontal: 10,
  },
  resCardSelected: {
    borderColor: Colors.expeditionLime,
  },
  resIconBox: {
    width: 28,
    height: 28,
    borderRadius: 9,
    alignItems: 'center',
    justifyContent: 'center',
    marginRight: 10,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  resIcon: {
    fontSize: 12,
  },
  resInfo: {
    flex: 1,
  },
  resName: {
    fontSize: 11,
    fontWeight: '900',
    color: Colors.lightText,
    marginBottom: 2,
  },
  resMeta: {
    fontSize: 9,
    color: Colors.slateText,
  },
  resMapBtn: {
    backgroundColor: Colors.expeditionLimeMuted,
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: Colors.expeditionLime,
  },
  resMapText: {
    fontSize: 9,
    fontWeight: '900',
    color: Colors.expeditionLime,
  },
});
