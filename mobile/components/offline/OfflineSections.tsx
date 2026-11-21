import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography, type StatusTone } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import type { summarizeDemoTrips } from '../../mocks/offlineReadiness';
import type { OfflineCheckStatus } from '../../types/offline';
import { AppCard } from '../ui/AppCard';
import { EmptyState } from '../ui/EmptyState';
import { IconTile, type IconName } from '../ui/IconTile';
import { SectionHeader } from '../ui/SectionHeader';
import { StatusBadge } from '../ui/StatusBadge';

type Summary = ReturnType<typeof summarizeDemoTrips>;

const statuses: Record<OfflineCheckStatus, { label: string; tone: StatusTone }> = {
  ready: { label: 'Ready', tone: 'success' },
  missing: { label: 'Missing', tone: 'warning' },
  'not-checked': { label: 'Not Checked', tone: 'neutral' },
  unavailable: { label: 'Unavailable', tone: 'neutral' },
};

function CheckBadge({ status }: { status: OfflineCheckStatus }) {
  return <StatusBadge {...statuses[status]} />;
}

const availability = (present: boolean | number): OfflineCheckStatus => present ? 'ready' : 'missing';

function InfoRow({ title, description, icon, children }: {
  title: string; description?: string; icon: IconName; children: React.ReactNode;
}) {
  const { colors } = useAppTheme();
  return (
    <View style={styles.info}>
      <IconTile name={icon} />
      <View style={styles.copy}>
        <Text style={[typography.card, { color: colors.text }]}>{title}</Text>
        {description && <Text style={[typography.label, { color: colors.secondaryText }]}>{description}</Text>}
        {children}
      </View>
    </View>
  );
}

export function OfflineReadinessSection({ summary }: { summary: Summary }) {
  const { colors } = useAppTheme();
  const entries: { title: string; icon: IconName; status: OfflineCheckStatus; description?: string }[] = [
    { title: 'Trip information', icon: 'map-outline', status: availability(summary.tripCount) },
    { title: 'Transportation details', icon: 'bus-outline', status: availability(summary.hasDepartureTime), description: 'Recorded departure times' },
    { title: 'Accommodation information', icon: 'bed-outline', status: availability(summary.hasAccommodationAddress), description: 'Recorded addresses' },
    { title: 'Emergency contacts', icon: 'call-outline', status: availability(summary.hasEmergencyPhone), description: 'Recorded phone numbers' },
    { title: 'Local AI availability', icon: 'hardware-chip-outline', status: 'not-checked' },
  ];

  return (
    <AppCard>
      <SectionHeader title="Offline Readiness" />
      <Text style={[typography.label, { color: colors.secondaryText }]}>Based on information available in this demo session.</Text>
      <View style={styles.rows}>
        {entries.map(({ title, icon, status, description }) => (
          <InfoRow key={title} title={title} icon={icon} description={description}><CheckBadge status={status} /></InfoRow>
        ))}
      </View>
    </AppCard>
  );
}

export function TravelInformationSection({ summary }: { summary: Summary }) {
  const entries: { title: string; count: number; icon: IconName; status: OfflineCheckStatus }[] = [
    { title: 'Saved Trips', count: summary.tripCount, icon: 'briefcase-outline', status: availability(summary.tripCount) },
    { title: 'Itinerary Information', count: summary.itineraryCount, icon: 'list-outline', status: availability(summary.itineraryCount) },
    { title: 'Accommodation Details', count: summary.accommodationCount, icon: 'bed-outline', status: availability(summary.hasAccommodationAddress) },
    { title: 'Emergency Contacts', count: summary.contactCount, icon: 'call-outline', status: availability(summary.hasEmergencyPhone) },
  ];

  return (
    <View style={styles.section}>
      <SectionHeader title="Saved Travel Information" />
      {summary.tripCount === 0 && (
        <AppCard><EmptyState icon="folder-open-outline" title="No trip information available yet." description="Demo trip details appear here when a trip is available in My Trips." /></AppCard>
      )}
      {entries.map(({ title, count, icon, status }) => (
        <AppCard key={title}>
          <InfoRow title={title} icon={icon} description={`${count} demo ${count === 1 ? 'item' : 'items'}`}>
            <CheckBadge status={status} />
          </InfoRow>
        </AppCard>
      ))}
    </View>
  );
}

const capabilities: { title: string; detail: string; icon: IconName; label: string; tone: StatusTone }[] = [
  { title: 'View trip information and itinerary', detail: 'Browse the trip details available in this session.', icon: 'map-outline', label: 'Frontend demo', tone: 'success' },
  { title: 'View recorded emergency contacts', detail: 'Contact details appear when supplied in a demo trip.', icon: 'call-outline', label: 'Frontend demo', tone: 'success' },
  { title: 'Use AI Assistant', detail: 'The current chat offers predefined demo responses.', icon: 'chatbubbles-outline', label: 'Frontend demo', tone: 'success' },
  { title: 'Use on-device AI', detail: 'Requires real AI integration and a compatible device.', icon: 'hardware-chip-outline', label: 'Compatible device required', tone: 'warning' },
  { title: 'Submit cloud requests', detail: 'Requires a backend connection.', icon: 'cloud-upload-outline', label: 'Backend required', tone: 'neutral' },
];

export function OfflineCapabilitiesSection() {
  return (
    <AppCard>
      <SectionHeader title="Offline Feature Availability" />
      <View style={styles.rows}>
        {capabilities.map(({ title, detail, icon, label, tone }) => (
          <InfoRow key={title} title={title} description={detail} icon={icon}><StatusBadge label={label} tone={tone} /></InfoRow>
        ))}
      </View>
    </AppCard>
  );
}

const styles = StyleSheet.create({
  section: { gap: spacing.md },
  rows: { gap: spacing.lg },
  info: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.md },
  copy: { flex: 1, gap: spacing.xs },
});
