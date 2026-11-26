import React, { useState } from 'react';
import { SafeAreaView, StatusBar, StyleSheet, View, ImageBackground } from 'react-native';
import { Colors } from './src/theme/colors';
import { TRIPS } from './src/data/tripsData';
import { AppTab, ConnectivityState, Trip, ChatMessage } from './src/types';
import { Header } from './src/components/Header';
import { BottomNav } from './src/components/BottomNav';
import { HomeScreen } from './src/screens/HomeScreen';
import { RouteScreen } from './src/screens/RouteScreen';
import { AssistantScreen } from './src/screens/AssistantScreen';
import { PackScreen } from './src/screens/PackScreen';

export default function App() {
  const [availableTrips, setAvailableTrips] = useState<Trip[]>(TRIPS);
  const [currentTrip, setCurrentTrip] = useState<Trip>(TRIPS[0]);
  const [currentTab, setCurrentTab] = useState<AppTab>('home');
  const [connectivity, setConnectivity] = useState<ConnectivityState>('ONLINE');
  const [chatMessagesByTrip, setChatMessagesByTrip] = useState<Record<string, ChatMessage[]>>({});

  const toggleConnectivity = () => {
    setConnectivity((prev) => {
      if (prev === 'ONLINE') return 'WEAK';
      if (prev === 'WEAK') return 'OFFLINE';
      return 'ONLINE';
    });
  };

  const handleAskAiWithQuery = (_question: string) => {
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

  const defaultHeroBg = 'https://images.unsplash.com/photo-1542224566-6e85f2e6772f?auto=format&fit=crop&w=1200&q=80';

  return (
    <ImageBackground
      source={{ uri: currentTrip.imageUrl || defaultHeroBg }}
      style={styles.appBg}
      blurRadius={50}
    >
      <View style={styles.appOverlay}>
        <SafeAreaView style={styles.safeArea}>
          <StatusBar barStyle="light-content" backgroundColor="transparent" translucent={true} />

          <View style={styles.container}>
            {/* Top Header with Brand & Trip Switcher */}
            {currentTab !== 'ai' && (
              <Header
                currentTrip={currentTrip}
                availableTrips={availableTrips}
                onSelectTrip={(t) => setCurrentTrip(t)}
                onAddTrip={handleAddTrip}
                connectivity={connectivity}
                onToggleConnectivity={toggleConnectivity}
              />
            )}

            {/* Screen Content */}
            <View style={styles.content}>
              {currentTab === 'home' && (
                <HomeScreen
                  trip={currentTrip}
                  availableTrips={availableTrips}
                  onSelectTrip={(t) => setCurrentTrip(t)}
                  onAddTrip={handleAddTrip}
                  connectivity={connectivity}
                  onNavigateTab={setCurrentTab}
                  onQuickQuery={handleAskAiWithQuery}
                />
              )}

              {currentTab === 'route' && (
                <RouteScreen
                  trip={currentTrip}
                  connectivity={connectivity}
                  onAskAi={handleAskAiWithQuery}
                />
              )}

              {currentTab === 'ai' && (
                <AssistantScreen
                  trip={currentTrip}
                  connectivity={connectivity}
                  messages={currentChatMessages}
                  onUpdateMessages={handleUpdateMessages}
                  onNavigateHome={() => setCurrentTab('home')}
                  onOpenLocationOnMap={() => setCurrentTab('route')}
                />
              )}

              {currentTab === 'pack' && (
                <PackScreen
                  trip={currentTrip}
                  onAskAi={handleAskAiWithQuery}
                />
              )}
            </View>

            {/* Bottom Navigation Bar */}
            <BottomNav currentTab={currentTab} onSelectTab={setCurrentTab} />
          </View>
        </SafeAreaView>
      </View>
    </ImageBackground>
  );
}

const styles = StyleSheet.create({
  appBg: {
    flex: 1,
    width: '100%',
    height: '100%',
  },
  appOverlay: {
    flex: 1,
    backgroundColor: 'rgba(7, 13, 22, 0.72)', // Scrim to ensure text contrast over blurred image
  },
  safeArea: {
    flex: 1,
    paddingTop: StatusBar.currentHeight || 0,
  },
  container: {
    flex: 1,
    backgroundColor: 'transparent',
  },
  content: {
    flex: 1,
  },
});
