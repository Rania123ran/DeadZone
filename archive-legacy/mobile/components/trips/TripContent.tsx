import { StyleSheet, Text, View } from 'react-native';
import { spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { getEventTimestamp } from '../../services/homeDashboard';
import type { Accommodation, Transportation, Trip, TripSchedule } from '../../types/travel';
import { formatTripDate } from '../../utils/tripDates';
import { IconTile, type IconName } from '../ui/IconTile';

export function TripFact({ label, value }: { label: string; value?: string }) {
  const { colors } = useAppTheme();
  return (
    <View style={styles.fact}>
      <Text style={[typography.badge, { color: colors.secondaryText }]}>{label}</Text>
      <Text style={[typography.body, { color: colors.text }]}>{value || 'Not set'}</Text>
    </View>
  );
}

export function TripOverview({ trip }: { trip: Trip }) {
  return (
    <>
      <TripFact label="Departure city" value={trip.departureCity} />
      <TripFact label="Destination city" value={trip.destinationCity} />
      <TripFact label="Departure date" value={formatTripDate(trip.departureDate)} />
      {!!trip.returnDate && <TripFact label="Return date" value={formatTripDate(trip.returnDate)} />}
      {!!trip.notes && <TripFact label="Additional notes" value={trip.notes} />}
    </>
  );
}

function formatSchedule({ date, time }: TripSchedule) {
  return [date && formatTripDate(date), time].filter(Boolean).join(' · ') || undefined;
}

export function TransportationContent({ transportation }: { transportation?: Transportation }) {
  return transportation ? (
    <>
      <TripFact label="Type" value={transportation.type} />
      <TripFact label="Departure location" value={transportation.departureLocation} />
      <TripFact label="Departure schedule" value={formatSchedule(transportation.departure)} />
      <TripFact label="Arrival location" value={transportation.arrivalLocation} />
      <TripFact label="Arrival schedule" value={formatSchedule(transportation.arrival)} />
    </>
  ) : <TripFact label="Transportation plan" value="No transportation added" />;
}

export function AccommodationContent({ accommodation }: { accommodation?: Accommodation }) {
  return accommodation ? (
    <>
      <TripFact label="Name" value={accommodation.name} />
      <TripFact label="Address" value={accommodation.address} />
      <TripFact label="Check-in" value={formatSchedule(accommodation.checkIn)} />
      <TripFact label="Check-out" value={formatSchedule(accommodation.checkOut)} />
    </>
  ) : <TripFact label="Accommodation plan" value="No accommodation added" />;
}

export function EmergencyContactContent({ contacts }: { contacts: Trip['emergencyContacts'] }) {
  return contacts.length ? contacts.map((contact, index) => (
    <View key={index} style={styles.contact}>
      <TripFact label="Contact name" value={contact.name} />
      <TripFact label="Phone number" value={contact.phone} />
    </View>
  )) : <TripFact label="Emergency contact" value="No contact added" />;
}

const eventIcons: Record<Trip['itinerary'][number]['type'], IconName> = {
  transportation: 'navigate-outline', 'hotel-check-in': 'bed-outline', 'hotel-check-out': 'exit-outline', activity: 'compass-outline',
};
const timelineFormatter = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' });

export function ItineraryTimeline({ itinerary }: { itinerary: Trip['itinerary'] }) {
  const { colors } = useAppTheme();
  const sorted = itinerary.map(event => ({ event, time: getEventTimestamp(event.startsAt) }));
  sorted.sort((a, b) => (a.time ?? Number.MAX_VALUE) - (b.time ?? Number.MAX_VALUE));
  if (!sorted.length) return <TripFact label="Itinerary" value="No itinerary stages added" />;

  return (
    <View style={styles.timeline}>
      {sorted.map(({ event, time }) => (
        <View key={event.id} style={[styles.event, { borderLeftColor: colors.border }]}>
          <IconTile name={eventIcons[event.type]} />
          <View style={styles.eventCopy}>
            <Text style={[typography.card, { color: colors.text }]}>{event.title}</Text>
            <Text style={[typography.label, { color: colors.secondaryText }]}>
              {time !== undefined ? timelineFormatter.format(time) : 'Time not set'}
            </Text>
            {!!(event.location || event.address) && <Text style={[typography.body, { color: colors.secondaryText }]}>{event.location || event.address}</Text>}
            {!!event.description && <Text style={[typography.body, { color: colors.secondaryText }]}>{event.description}</Text>}
          </View>
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  fact: { gap: spacing.xs },
  contact: { gap: spacing.md },
  timeline: { gap: spacing.md },
  event: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.md, borderLeftWidth: 2, paddingLeft: spacing.md },
  eventCopy: { flex: 1, gap: spacing.xs },
});
