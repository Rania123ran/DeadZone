import React from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { House, Map, MessageCircle, LibraryBig } from 'lucide-react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Colors } from '../theme/colors';
import { IconSize, Space, Type } from '../theme/tokens';
import { AppTab } from '../types';

const tabs = [
  { key: 'home', title: 'Home', Icon: House },
  { key: 'route', title: 'Route', Icon: Map },
  { key: 'ai', title: 'Travel AI', Icon: MessageCircle },
  { key: 'pack', title: 'Travel Pack', Icon: LibraryBig },
] as const;

export function BottomNav({ currentTab, onSelectTab }: { currentTab: AppTab; onSelectTab: (tab: AppTab) => void }) {
  const { bottom } = useSafeAreaInsets();
  return (
    <View style={[styles.bar, { paddingBottom: Math.max(bottom, Space.xs) }]}>
      {tabs.map(({ key, title, Icon }) => {
        const selected = currentTab === key;
        const color = selected ? Colors.expeditionLime : Colors.slateText;
        return (
          <Pressable key={key} accessibilityRole="tab" accessibilityState={{ selected }}
            accessibilityLabel={title} onPress={() => onSelectTab(key)}
            style={({ pressed }) => [styles.tab, pressed && styles.pressed]}>
            <View style={[styles.indicator, selected && styles.selected]} />
            <Icon size={IconSize.md} color={color} strokeWidth={1.8} />
            <Text style={[Type.caption, { color }]}>{title}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}
const styles = StyleSheet.create({
  bar: { flexDirection: 'row', backgroundColor: Colors.navy900, borderTopWidth: StyleSheet.hairlineWidth, borderColor: Colors.cardBorder },
  tab: { flex: 1, minHeight: 55, paddingBottom: Space.xs, alignItems: 'center', justifyContent: 'center', gap: Space.xs },
  indicator: { height: 2, width: 20, borderRadius: 1, backgroundColor: 'transparent' },
  selected: { backgroundColor: Colors.expeditionLime },
  pressed: { backgroundColor: Colors.navy800 },
});
