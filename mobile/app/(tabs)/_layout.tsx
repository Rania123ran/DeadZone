import Ionicons from '@expo/vector-icons/Ionicons';
import { Tabs } from 'expo-router';
import { StyleSheet, Text, View, useWindowDimensions } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import type { IconName } from '../../components/ui/IconTile';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

const tabs = [
  { name: 'index', title: 'Home', icon: 'home-outline', selectedIcon: 'home' },
  { name: 'trips', title: 'My Trips', icon: 'map-outline', selectedIcon: 'map' },
  { name: 'assistant', title: 'AI Assistant', icon: 'chatbubbles-outline', selectedIcon: 'chatbubbles' },
  { name: 'offline', title: 'Offline Center', icon: 'cloud-offline-outline', selectedIcon: 'cloud-offline' },
  { name: 'settings', title: 'Settings', icon: 'settings-outline', selectedIcon: 'settings' },
] as const satisfies readonly { name: string; title: string; icon: IconName; selectedIcon: IconName }[];

export default function TabLayout() {
  const { colors } = useAppTheme();
  const { bottom } = useSafeAreaInsets();
  const { fontScale } = useWindowDimensions();

  return (
    <Tabs
      backBehavior="history"
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colors.action,
        tabBarInactiveTintColor: colors.secondaryText,
        tabBarLabelPosition: 'below-icon',
        tabBarStyle: {
          height: 48 + Math.ceil(2 * typography.tab.lineHeight * Math.max(1, fontScale)) + bottom,
          backgroundColor: colors.surface,
          borderTopColor: colors.border,
          elevation: 0,
        },
        tabBarItemStyle: { paddingTop: spacing.xs },
      }}
    >
      {tabs.map(({ name, title, icon, selectedIcon }) => (
        <Tabs.Screen
          key={name}
          name={name}
          options={{
            title,
            tabBarAccessibilityLabel: title,
            tabBarHideOnKeyboard: name === 'assistant',
            tabBarLabel: ({ color }) => (
              <Text numberOfLines={2} style={[typography.tab, styles.label, { color }]}>{title}</Text>
            ),
            tabBarIcon: ({ focused }) => (
              <View style={[styles.icon, focused && { backgroundColor: colors.selected }]}>
                <Ionicons name={focused ? selectedIcon : icon} size={21} color={focused ? colors.action : colors.icon} />
              </View>
            ),
          }}
        />
      ))}
    </Tabs>
  );
}

const styles = StyleSheet.create({
  label: { textAlign: 'center', paddingHorizontal: 2 },
  icon: { width: 44, height: 30, alignItems: 'center', justifyContent: 'center', borderRadius: radius.pill },
});
