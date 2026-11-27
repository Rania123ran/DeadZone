import React, { useEffect, useState } from 'react';
import { ActivityIndicator, Alert, StatusBar, StyleSheet, View } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import NetInfo from '@react-native-community/netinfo';
import { Colors } from './src/theme/colors';
import { TRIPS } from './src/data/tripsData';
import { AppTab, ConnectivityState, Trip, ChatMessage, RouteCoordinate } from './src/types';
import { readExpeditions, writeExpeditions } from './src/services/expeditionStorage';
import { Header } from './src/components/Header';
import { BottomNav } from './src/components/BottomNav';
import { HomeScreen } from './src/screens/HomeScreen';
import { RouteScreen } from './src/screens/RouteScreen';
import { AssistantScreen } from './src/screens/AssistantScreen';
import { PackScreen } from './src/screens/PackScreen';

export default function App() { return <SafeAreaProvider><ExpeditionApp /></SafeAreaProvider>; }

function ExpeditionApp() {
  const [availableTrips, setAvailableTrips] = useState<Trip[]>(TRIPS);
  const [currentTrip, setCurrentTrip] = useState<Trip>(TRIPS[0]);
  const [loaded, setLoaded] = useState(false);
  const [storageAvailable, setStorageAvailable] = useState(true);
  const [currentTab, setCurrentTab] = useState<AppTab>('home');
  const [connectivity, setConnectivity] = useState<ConnectivityState>('WEAK');
  const [chatMessagesByTrip, setChatMessagesByTrip] = useState<Record<string, ChatMessage[]>>({});

  const [simulation, setSimulation] = useState<ConnectivityState | null>(null);
  const [draftQuestion, setDraftQuestion] = useState('');
  const [mapFocus, setMapFocus] = useState<RouteCoordinate | null>(null);
  const effectiveConnectivity = simulation ?? connectivity;

  useEffect(() => NetInfo.addEventListener(state => {
    if (state.isConnected === false || state.isInternetReachable === false) setConnectivity('OFFLINE');
    else if (state.isConnected === true) setConnectivity(state.isInternetReachable === true ? 'ONLINE' : 'WEAK');
  }), []);

  useEffect(() => {
    let active = true;
    readExpeditions().then(saved => {
      if (!active || !saved) return;
      const all = [...saved.trips, ...TRIPS];
      setAvailableTrips(all);
      setCurrentTrip(all.find(trip => trip.id === saved.selectedId) ?? TRIPS[0]);
    }).catch(() => {
      if (active) setStorageAvailable(false);
    }).finally(() => {
      if (active) setLoaded(true);
    });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!loaded || !storageAvailable) return;
    const trips = availableTrips.filter(trip => !TRIPS.some(sample => sample.id === trip.id));
    writeExpeditions({ trips, selectedId: currentTrip.id }).catch(() => {
      setStorageAvailable(false);
      Alert.alert('Local storage unavailable', 'The latest trip selection could not be saved.');
    });
  }, [availableTrips, currentTrip.id, loaded, storageAvailable]);
  const toggleConnectivity = () => {
    setSimulation(previous => previous === null ? 'WEAK' : previous === 'WEAK' ? 'OFFLINE' : null);
  };

  const handleAskAiWithQuery = (question: string) => {
    setDraftQuestion(question);
    setCurrentTab('ai');
  };

  const handleAddTrip = (newTrip: Trip) => {
    setAvailableTrips((prev) => [newTrip, ...prev]);
    setCurrentTrip(newTrip);
  };

  const currentChatMessages = chatMessagesByTrip[currentTrip.id] || [];

  const handleUpdateMessages = (msgs: ChatMessage[]) => {
    setChatMessagesByTrip((prev) => ({
      ...prev,
      [currentTrip.id]: msgs,
    }));
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right']}>
      <StatusBar barStyle="light-content" backgroundColor={Colors.navy900} />
      {!loaded ? <ActivityIndicator size="large" color={Colors.expeditionLime} style={styles.container} /> : <View style={styles.container}>
            {/* Top Header with Brand & Trip Switcher */}
            {currentTab !== 'ai' && (
              <Header
                currentTrip={currentTrip}
                availableTrips={availableTrips}
                onSelectTrip={(t) => { setMapFocus(null); setCurrentTrip(t); }}
                onAddTrip={handleAddTrip}
                connectivity={effectiveConnectivity}
                onToggleConnectivity={toggleConnectivity} simulation={simulation !== null}
              />
            )}

            {/* Screen Content */}
            <View style={styles.content}>
              {currentTab === 'home' && (
                <HomeScreen
                  trip={currentTrip}
                  availableTrips={availableTrips}
                  onSelectTrip={(t) => { setMapFocus(null); setCurrentTrip(t); }}
                  onAddTrip={handleAddTrip}
                  connectivity={effectiveConnectivity}
                  onNavigateTab={setCurrentTab}
                  onQuickQuery={handleAskAiWithQuery} simulation={simulation !== null}
                />
              )}

              {currentTab === 'route' && (
                <RouteScreen
                  trip={currentTrip}
                  connectivity={effectiveConnectivity}
                  focusCoordinate={mapFocus}
                  onAskAi={handleAskAiWithQuery}
                />
              )}

              {currentTab === 'ai' && (
                <AssistantScreen
                  trip={currentTrip}
                  connectivity={effectiveConnectivity}
                  messages={currentChatMessages} draftQuestion={draftQuestion} onDraftConsumed={() => setDraftQuestion('')} simulation={simulation !== null}
                  onUpdateMessages={handleUpdateMessages}
                  onNavigateHome={() => setCurrentTab('home')}
                  onOpenLocationOnMap={(_, coordinate) => { setMapFocus(coordinate); setCurrentTab('route'); }}
                />
              )}

              {currentTab === 'pack' && (
                <PackScreen key={currentTrip.id}
                  trip={currentTrip}
                  onAskAi={handleAskAiWithQuery}
                />
              )}
            </View>

            {/* Bottom Navigation Bar */}
            <BottomNav currentTab={currentTab} onSelectTab={setCurrentTab} />
      </View>}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: Colors.navy900 },
  container: { flex: 1 },
  content: { flex: 1 },
});