import React from 'react';
import { View, Text, StyleSheet, TouchableOpacity } from 'react-native';
import { GutterTheme } from '../theme/gradients';
import { AppTab } from '../types';

interface Props {
  currentTab: AppTab;
  onSelectTab: (tab: AppTab) => void;
}

export const BottomNav: React.FC<Props> = ({ currentTab, onSelectTab }) => {
  const tabs: { key: AppTab; label: string; icon: string }[] = [
    { key: 'home', label: 'Home', icon: '🏠' },
    { key: 'route', label: 'Route', icon: '🗺️' },
    { key: 'ai', label: 'Travel AI', icon: '✨' },
    { key: 'pack', label: 'Travel Pack', icon: '🧳' },
  ];

  return (
    <View style={styles.dockWrapper}>
      <View style={styles.container}>
        {tabs.map((tab) => {
          const isActive = currentTab === tab.key;
          return (
            <TouchableOpacity
              key={tab.key}
              style={[styles.tabBtn, isActive && styles.tabBtnActive]}
              onPress={() => onSelectTab(tab.key)}
              activeOpacity={0.8}
            >
              <Text style={[styles.tabIcon, isActive && styles.tabIconActive]}>
                {tab.icon}
              </Text>
              <Text style={[styles.tabLabel, isActive && styles.tabLabelActive]}>
                {tab.label}
              </Text>
            </TouchableOpacity>
          );
        })}
      </View>
    </View>
  );
};

const styles = StyleSheet.create({
  dockWrapper: {
    backgroundColor: GutterTheme.obsidianDark,
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderTopWidth: 1,
    borderTopColor: GutterTheme.cardBorderAccent,
  },
  container: {
    flexDirection: 'row',
    backgroundColor: GutterTheme.cardBg,
    borderRadius: 24,
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
    padding: 6,
    justifyContent: 'space-between',
    alignItems: 'center',
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.4,
    shadowRadius: 8,
    elevation: 6,
  },
  tabBtn: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: 10,
    borderRadius: 18,
  },
  tabBtnActive: {
    backgroundColor: GutterTheme.emeraldTealDark,
    borderWidth: 1,
    borderColor: GutterTheme.emeraldTeal,
  },
  tabIcon: {
    fontSize: 18,
    opacity: 0.6,
    marginBottom: 2,
  },
  tabIconActive: {
    opacity: 1,
  },
  tabLabel: {
    fontSize: 11,
    fontWeight: '600',
    color: GutterTheme.textMuted,
  },
  tabLabelActive: {
    color: GutterTheme.emeraldTeal,
    fontWeight: '800',
  },
});
