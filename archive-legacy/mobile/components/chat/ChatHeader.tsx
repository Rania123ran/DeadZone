import Ionicons from '@expo/vector-icons/Ionicons';
import { useState } from 'react';
import { FlatList, Keyboard, Modal, Pressable, StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { DemoTrip } from '../../mocks/trips';
import { IconTile } from '../ui/IconTile';
import { SectionHeader } from '../ui/SectionHeader';
import { StatusBadge } from '../ui/StatusBadge';

interface ChatHeaderProps {
  trips: readonly DemoTrip[];
  trip?: DemoTrip;
  onSelect: (tripId: string | null) => void;
  onOpenPending: () => void;
}

export function ChatHeader({ trips, trip, onSelect, onOpenPending }: ChatHeaderProps) {
  const { colors } = useAppTheme();
  const [showTrips, setShowTrips] = useState(false);

  function select(id: string | null) {
    onSelect(id);
    setShowTrips(false);
  }

  function option(label: string, id: string | null, detail?: string) {
    const selected = (trip?.id ?? null) === id;
    return (
      <Pressable
        accessibilityRole="radio" accessibilityLabel={label} accessibilityState={{ checked: selected }}
        onPress={() => select(id)}
        style={[styles.option, { backgroundColor: selected ? colors.selected : colors.surface, borderColor: colors.border }]}
      >
        <View style={styles.copy}>
          <Text style={[typography.label, { color: colors.text }]}>{label}</Text>
          {detail && <Text style={[typography.badge, { color: colors.secondaryText }]}>{detail}</Text>}
        </View>
        {selected && <Ionicons name="checkmark-circle" size={20} color={colors.action} />}
      </Pressable>
    );
  }

  return (
    <View style={[styles.header, { backgroundColor: colors.surface, borderColor: colors.border }]}>
      <View style={styles.inner}>
        <View style={[styles.banner, { backgroundColor: colors.hero, borderColor: colors.heroBorder }]}>
          <IconTile name="compass-outline" variant="hero" />
          <View style={styles.copy}>
            <Text accessibilityRole="header" style={[typography.section, { color: colors.onHero }]}>DeadZone AI</Text>
            <Text style={[typography.label, { color: colors.onHeroSecondary }]}>Your Offline Travel Co-Pilot</Text>
          </View>
          <StatusBadge label="Demo Mode" />
        </View>
        <View style={styles.actions}>
          <Pressable
            accessibilityRole="button" accessibilityLabel="Select trip" accessibilityState={{ expanded: showTrips }}
            accessibilityHint={trip?.name ?? 'No trip selected'}
            onPress={() => {
              Keyboard.dismiss();
              setShowTrips(true);
            }} style={styles.selector}
          >
            <Ionicons name="map-outline" size={18} color={colors.icon} />
            <Text numberOfLines={2} style={[typography.label, styles.copy, { color: colors.text }]}>{trip ? trip.name : 'No trip selected'}</Text>
            <Ionicons name="chevron-down" size={17} color={colors.action} />
          </Pressable>
          <Pressable accessibilityRole="button" accessibilityLabel="Pending Questions" onPress={() => {
            Keyboard.dismiss();
            onOpenPending();
          }} style={[styles.pending, { borderColor: colors.border }]}>
            <Ionicons name="time-outline" size={18} color={colors.action} />
            <Text style={[typography.label, { color: colors.action }]}>Pending</Text>
          </Pressable>
        </View>
      </View>
      {showTrips && (
        <Modal visible transparent animationType="none" onRequestClose={() => setShowTrips(false)}>
          <View style={styles.overlay}>
            <View accessibilityViewIsModal style={[styles.dialog, { backgroundColor: colors.surface, borderColor: colors.border }]}>
              <View style={styles.dialogHeader}>
                <SectionHeader title="Choose a trip" />
                <Pressable accessibilityRole="button" accessibilityLabel="Close trip selector" onPress={() => setShowTrips(false)} style={styles.close}>
                  <Ionicons name="close" size={24} color={colors.text} />
                </Pressable>
              </View>
              <FlatList
                data={trips}
                keyExtractor={item => item.id}
                ListHeaderComponent={option('No trip selected', null)}
                renderItem={({ item }) => option(item.name, item.id, item.origin === 'sample' ? 'Sample trip' : 'Session demo')}
              />
            </View>
          </View>
        </Modal>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  header: { borderBottomWidth: 1, paddingTop: spacing.sm, paddingHorizontal: spacing.lg },
  inner: { width: '100%', maxWidth: 680, alignSelf: 'center' },
  banner: {
    flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: spacing.sm,
    padding: spacing.md, borderWidth: 1, borderRadius: radius.card,
  },
  copy: { flexGrow: 1, flexShrink: 1, minWidth: 0 },
  actions: { flexDirection: 'row', alignItems: 'stretch', gap: spacing.sm },
  selector: { flex: 1, minHeight: 48, paddingHorizontal: spacing.xs, flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
  pending: { minHeight: 48, paddingHorizontal: spacing.sm, flexDirection: 'row', alignItems: 'center', gap: spacing.xs, borderLeftWidth: 1 },
  overlay: { flex: 1, justifyContent: 'center', alignItems: 'center', padding: spacing.lg, backgroundColor: '#00000080' },
  dialog: { width: '100%', maxWidth: 480, maxHeight: '78%', padding: spacing.lg, borderRadius: radius.card, borderWidth: 1 },
  dialogHeader: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: spacing.sm },
  close: { width: 48, height: 48, alignItems: 'center', justifyContent: 'center' },
  option: { minHeight: 48, marginBottom: spacing.sm, padding: spacing.md, gap: spacing.sm, flexDirection: 'row', alignItems: 'center', borderWidth: 1, borderRadius: radius.control },
});
