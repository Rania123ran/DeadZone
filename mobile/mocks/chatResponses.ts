import { getEventTimestamp, getNextStep, getTravelAlerts } from '../services/homeDashboard';
import type { AIChatRequest, AIChatResponse, ChatResponder, ResponseSource } from '../types/chat';
import type { TripSchedule } from '../types/travel';
import { formatTripDate } from '../utils/tripDates';

export const suggestedQuestions = [
  'What is my next travel step?',
  'What time does my transport depart?',
  'Where is my accommodation?',
  'Do I have any missing travel information?',
] as const;

const unsupported = 'Demo mode: AI is not connected yet. This question will be handled by the AI service in a future integration phase.';

function getTopic(question: string) {
  const text = question.toLowerCase().replace(/[^a-z0-9 ]/g, ' ').replace(/\s+/g, ' ').trim();
  if (/\b(live|right now|currently|current|today|tomorrow|open|closed|delay|delayed|weather|traffic|cancelled|canceled|forecast)\b/.test(text)) return;
  if (/\bnext (travel step|step|itinerary event)\b/.test(text)) return 'next';
  if (/\bmissing (travel information|information|details)\b/.test(text)) return 'missing';
  if (/\b(check in|checkin)\b/.test(text) && /\b(when|time)\b/.test(text)) return 'check-in';
  if (/\b(where|address)\b/.test(text) && /\b(accommodation|hotel|guesthouse|lodging)\b/.test(text)) return 'accommodation';
  if (/\b(transport|transportation|train|bus|flight|ferry|car)\b/.test(text) && /\b(depart|departure|leave)\b/.test(text) && /\b(when|time)\b/.test(text)) return 'departure';
}

function describeSchedule(schedule: TripSchedule) {
  return schedule.date ? `${schedule.time} on ${formatTripDate(schedule.date)}` : schedule.time;
}

function describeEvent(time: number, timeZone?: string) {
  const options: Intl.DateTimeFormatOptions = {
    year: 'numeric', month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit', timeZoneName: 'short',
  };
  try {
    return new Intl.DateTimeFormat(undefined, { ...options, timeZone }).format(time);
  } catch (error) {
    if (!(error instanceof RangeError)) throw error;
    return new Intl.DateTimeFormat(undefined, { ...options, timeZone: 'UTC' }).format(time);
  }
}

export function getDemoChatResponse(request: AIChatRequest, now = new Date()): AIChatResponse {
  const base = { id: `reply-${request.id}`, mode: 'demo', timestamp: now.toISOString() } as const;
  const topic = getTopic(request.question);
  if (!topic) return { ...base, status: 'unsupported', content: unsupported };
  if (!request.tripContext) {
    return { ...base, status: 'unavailable', content: 'Demo mode: Select a trip to see what information is available, or create a demo trip in My Trips.' };
  }

  const { trip, origin } = request.tripContext;
  function answer(content: string, source?: Pick<ResponseSource, 'title' | 'type'>): AIChatResponse {
    return {
      ...base, status: 'answered', content: `Demo response: ${content}`,
      source: source ? { ...source, tripName: trip.name, label: origin === 'sample' ? 'Sample trip' : 'Session demo' } : undefined,
    };
  }

  switch (topic) {
    case 'next': {
      const event = trip.status === 'completed' ? undefined : getNextStep(trip.itinerary, now.getTime());
      const time = getEventTimestamp(event?.startsAt);
      if (!event || time === undefined) return answer('This trip has no upcoming event with a scheduled time.');
      const location = event.location?.trim() || event.address?.trim();
      return answer(`Your next scheduled step is ${event.title} on ${describeEvent(time, event.timeZone)}${location ? ` at ${location}` : ''}.`, {
        type: 'Itinerary event', title: event.title,
      });
    }
    case 'departure': {
      const transport = trip.transportation;
      if (!transport?.departure.time) return answer('There is no recorded transportation departure time for this trip.');
      return answer(`Your ${transport.type.toLowerCase()} is scheduled to depart at ${describeSchedule(transport.departure)}${transport.departureLocation ? ` from ${transport.departureLocation}` : ''}.`, {
        type: 'Transportation', title: 'Departure schedule',
      });
    }
    case 'accommodation': {
      const lodging = trip.accommodation;
      if (!lodging?.address) return answer('There is no recorded accommodation address for this trip.');
      return answer(`${lodging.name} is listed at ${lodging.address}.`, { type: 'Accommodation', title: 'Accommodation address' });
    }
    case 'check-in': {
      const lodging = trip.accommodation;
      if (!lodging?.checkIn.time) return answer('There is no recorded accommodation check-in time for this trip.');
      return answer(`${lodging.name} lists check-in at ${describeSchedule(lodging.checkIn)}.`, { type: 'Accommodation', title: 'Check-in schedule' });
    }
    case 'missing': {
      const alerts = getTravelAlerts(trip);
      return answer(alerts.length ? `These local checks found:\n${alerts.map(alert => `• ${alert.message}`).join('\n')}` : 'The local checks found no issues in the available trip details.', {
        type: 'Trip information', title: 'Itinerary and emergency contact checks',
      });
    }
  }
}

export const demoChatResponder: ChatResponder = {
  respond(request, signal) {
    return new Promise((resolve, reject) => {
      const cancel = () => {
        clearTimeout(timer);
        signal.removeEventListener('abort', cancel);
        reject(new Error('Demo response canceled.'));
      };
      const timer = setTimeout(() => {
        signal.removeEventListener('abort', cancel);
        try {
          resolve(getDemoChatResponse(request));
        } catch (error) {
          reject(error);
        }
      }, 500);
      if (signal.aborted) cancel();
      else signal.addEventListener('abort', cancel, { once: true });
    });
  },
};
