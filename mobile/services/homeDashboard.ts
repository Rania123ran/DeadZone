import type { HomeDashboardProvider, ItineraryEvent, OfflineReadiness, TravelAlert, Trip } from '../types/travel';

export const uncheckedReadiness: Readonly<OfflineReadiness> = {
  offlineAvailability: 'not-checked',
  savedTripData: 'not-checked',
  emergencyContacts: 'not-checked',
  localAI: 'not-checked',
};

export function createSessionDashboardProvider(trips: readonly Trip[]): HomeDashboardProvider {
  return {
    async load() {
      return { trips, connection: 'not-checked', readiness: uncheckedReadiness };
    },
  };
}

const statusPriority = { active: 0, upcoming: 1, completed: 2 };

export function getCurrentTrip(trips: readonly Trip[]): Trip | undefined {
  return [...trips].sort((a, b) => {
    const priority = statusPriority[a.status] - statusPriority[b.status];
    if (priority !== 0) return priority;
    if (!a.departureDate || !b.departureDate) return Number(!a.departureDate) - Number(!b.departureDate);

    const order = a.departureDate.localeCompare(b.departureDate);
    return a.status === 'upcoming' ? order : -order;
  })[0];
}

export function getEventTimestamp(value?: string): number | undefined {
  if (!value || !/T\d{2}:\d{2}.*(?:Z|[+-]\d{2}:\d{2})$/i.test(value)) return undefined;
  const timestamp = Date.parse(value);
  return Number.isFinite(timestamp) ? timestamp : undefined;
}

export function getNextStep(itinerary: readonly ItineraryEvent[], now: number): ItineraryEvent | undefined {
  let next: ItineraryEvent | undefined;
  let earliest = Infinity;

  for (const event of itinerary) {
    const start = getEventTimestamp(event.startsAt);
    if (start !== undefined && start >= now && start < earliest) {
      next = event;
      earliest = start;
    }
  }

  return next;
}

export function getTravelAlerts(trip: Trip): TravelAlert[] {
  const alerts: TravelAlert[] = [];
  const intervals: { event: ItineraryEvent; start: number; end: number }[] = [];

  if (!trip.emergencyContacts.some(({ phone }) => phone?.trim())) {
    alerts.push({ id: 'missing-contact', message: 'No emergency contact number is saved for this trip.' });
  }

  for (const event of trip.itinerary) {
    const start = getEventTimestamp(event.startsAt);
    const end = getEventTimestamp(event.endsAt);

    if (event.type === 'transportation' && start === undefined) {
      alerts.push({ id: `time-${event.id}`, message: `${event.title} is missing a transportation time.` });
    }
    if (event.type === 'hotel-check-in' && !event.address?.trim()) {
      alerts.push({ id: `address-${event.id}`, message: `${event.title} is missing an accommodation address.` });
    }
    if (start !== undefined && end !== undefined && end > start) {
      intervals.push({ event, start, end });
    }
  }

  let latestEnding: (typeof intervals)[number] | undefined;
  for (const interval of intervals.sort((a, b) => a.start - b.start)) {
    if (latestEnding && interval.start < latestEnding.end) {
      alerts.push({
        id: `overlap-${interval.event.id}`,
        message: `${interval.event.title} may overlap with ${latestEnding.event.title}.`,
      });
    }
    if (!latestEnding || interval.end > latestEnding.end) latestEnding = interval;
  }

  return alerts;
}
