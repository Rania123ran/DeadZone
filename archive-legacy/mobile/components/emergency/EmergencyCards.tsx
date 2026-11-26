import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { EmergencyCenterContact, ImportantAddress } from '../../types/emergency';
import { TripControl } from '../trips/TripUi';
import { AppCard } from '../ui/AppCard';
import { IconTile, type IconName } from '../ui/IconTile';
import { SectionHeader } from '../ui/SectionHeader';
import { StatusBadge } from '../ui/StatusBadge';

export function EmergencyHeader() {
  const { colors } = useAppTheme();
  return (
    <AppCard variant="hero">
      <View style={styles.actions}>
        <View style={[styles.shield, { backgroundColor: colors.statuses.error.background }]}>
          <Ionicons name="shield-checkmark-outline" size={23} color={colors.statuses.error.text} />
        </View>
        <StatusBadge label="Demo Mode" />
      </View>
      <Text accessibilityRole="header" style={[typography.page, { color: colors.onHero }]}>Emergency Center</Text>
      <Text style={[typography.body, { color: colors.onHeroSecondary }]}>Important information when you need it most.</Text>
    </AppCard>
  );
}

interface ContactActions {
  onCall: () => void;
  onCopy: () => void;
}

function ContactInfo({ contact, heading }: { contact: EmergencyCenterContact; heading?: boolean }) {
  const { colors } = useAppTheme();
  return (
    <View style={styles.row}>
      <IconTile name="person-outline" />
      <View style={styles.copy}>
        <Text accessibilityRole={heading ? 'header' : undefined} style={[heading ? typography.section : typography.card, { color: colors.text }]}>{contact.name}</Text>
        <Text style={[typography.label, { color: colors.secondaryText }]}>{contact.relationship}</Text>
        <Text selectable style={[typography.card, { color: colors.text }]}>{contact.countryCode} {contact.phoneNumber}</Text>
      </View>
    </View>
  );
}

function ContactQuickActions({ onCall, onCopy }: ContactActions) {
  return (
    <>
      <TripControl label="Call" icon="call-outline" onPress={onCall} />
      <TripControl label="Copy Phone Number" icon="copy-outline" onPress={onCopy} />
    </>
  );
}

export function EmergencyContactCard({ contact, onView, ...actions }: ContactActions & { contact: EmergencyCenterContact; onView: () => void }) {
  return (
    <AppCard>
      <ContactInfo contact={contact} />
      <View style={styles.actions}>
        <ContactQuickActions {...actions} />
        <TripControl label="View Details" icon="chevron-forward-outline" onPress={onView} />
      </View>
    </AppCard>
  );
}

export function ContactDetailsCard({ contact, onEdit, onDelete, ...actions }: ContactActions & {
  contact: EmergencyCenterContact; onEdit: () => void; onDelete: () => void;
}) {
  const { colors } = useAppTheme();
  return (
    <AppCard>
      <ContactInfo contact={contact} heading />
      {contact.note && (
        <View style={styles.copy}>
          <Text style={[typography.label, { color: colors.secondaryText }]}>Notes</Text>
          <Text selectable style={[typography.body, { color: colors.text }]}>{contact.note}</Text>
        </View>
      )}
      <View style={styles.actions}><ContactQuickActions {...actions} /></View>
      <View style={[styles.actions, styles.editActions, { borderColor: colors.border }]}>
        <TripControl label="Edit Contact" icon="pencil-outline" onPress={onEdit} />
        <TripControl label="Delete Contact" icon="trash-outline" danger onPress={onDelete} />
      </View>
    </AppCard>
  );
}

export function ImportantAddressCard({ item, onCopy, onView }: { item: ImportantAddress; onCopy: () => void; onView?: () => void }) {
  const { colors } = useAppTheme();
  return (
    <AppCard>
      <View style={styles.row}>
        <IconTile name="location-outline" />
        <View style={styles.copy}>
          <Text accessibilityRole={onView ? undefined : 'header'} style={[onView ? typography.card : typography.section, { color: colors.text }]}>{item.title}</Text>
          <Text style={[typography.label, { color: colors.secondaryText }]}>{item.kind} · {item.tripName}</Text>
          <Text selectable style={[typography.body, { color: colors.text }]}>{item.address}</Text>
        </View>
      </View>
      <View style={styles.actions}>
        <TripControl label="Copy Address" icon="copy-outline" onPress={onCopy} />
        {onView && <TripControl label="View Details" icon="chevron-forward-outline" onPress={onView} />}
      </View>
    </AppCard>
  );
}

const emergencyServices: { label: string; icon: IconName }[] = [
  { label: 'Police', icon: 'shield-outline' },
  { label: 'Medical assistance', icon: 'medical-outline' },
  { label: 'Fire and rescue', icon: 'flame-outline' },
];

export function EmergencyNumberCard() {
  const { colors } = useAppTheme();
  return (
    <AppCard>
      <SectionHeader title="Emergency Service Numbers" />
      <Text style={[typography.body, { color: colors.secondaryText }]}>Demo placeholder for verified emergency service numbers.</Text>
      {emergencyServices.map(({ label, icon }) => (
        <View key={label} style={[styles.service, { borderColor: colors.border }]}>
          <IconTile name={icon} />
          <View style={styles.copy}>
            <Text style={[typography.label, { color: colors.text }]}>{label}</Text>
            <StatusBadge label="Not configured" />
          </View>
        </View>
      ))}
    </AppCard>
  );
}

const styles = StyleSheet.create({
  shield: { width: 46, height: 46, borderRadius: radius.control, alignItems: 'center', justifyContent: 'center' },
  row: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.md },
  copy: { flex: 1, gap: spacing.xs },
  actions: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: spacing.sm },
  editActions: { borderTopWidth: 1, paddingTop: spacing.md },
  service: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, borderTopWidth: 1, paddingTop: spacing.md },
});
