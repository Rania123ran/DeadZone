import { blankTripDraft, tripFromDraft, type TripDraft } from '../components/trips/tripDraft';
import type { Trip } from '../types/travel';
import { calendarDate } from '../utils/tripDates';

export interface DemoTrip extends Trip {
  origin: 'sample' | 'session';
}

export function createSampleTrips(): DemoTrip[] {
  const samples: Array<{ id: string; details: Partial<TripDraft> }> = [
    {
      id: 'demo-atlas',
      details: {
        name: 'Atlas Mountains Weekend', departureCity: 'Marrakech', destinationCity: 'Imlil',
        departureDate: calendarDate(-1), returnDate: calendarDate(2), transportType: 'Car',
        departureLocation: 'Marrakech train station', arrivalLocation: 'Imlil village',
        transportDepartureTime: '09:00', transportArrivalTime: '11:00',
        accommodationName: 'Atlas Guesthouse (demo)', accommodationAddress: 'Imlil village center',
        checkInTime: '14:00', checkOutTime: '10:00', contactName: 'Sample trip contact',
        notes: 'Sample plan for a mountain weekend. Bring layers for the evening.',
      },
    },
    {
      id: 'demo-porto',
      details: {
        name: 'Porto by Rail', departureCity: 'Lisbon', destinationCity: 'Porto',
        departureDate: calendarDate(10), returnDate: calendarDate(13), transportType: 'Train',
        departureLocation: 'Lisboa Santa Apolónia', arrivalLocation: 'Porto Campanhã',
        transportDepartureTime: '09:30', transportArrivalTime: '12:25',
        accommodationName: 'Ribeira Guesthouse (demo)', accommodationAddress: 'Ribeira district, Porto',
        checkInTime: '15:00', checkOutTime: '11:00',
      },
    },
    {
      id: 'demo-essaouira',
      details: {
        name: 'Atlantic Coast Escape', departureCity: 'Marrakech', destinationCity: 'Essaouira',
        departureDate: calendarDate(-14), returnDate: calendarDate(-12), transportType: 'Bus',
        departureLocation: 'Marrakech coach station', arrivalLocation: 'Essaouira coach station',
        transportDepartureTime: '08:30', transportArrivalTime: '11:30',
      },
    },
  ];

  return samples.map(({ id, details }) => {
    const trip = tripFromDraft({ ...blankTripDraft, ...details }, id);
    if (id === 'demo-atlas') {
      const startsAt = new Date(`${calendarDate(1)}T09:00:00`).toISOString();
      return {
        ...trip, origin: 'sample', itinerary: [...trip.itinerary, {
          id: `${id}-activity`, type: 'activity', title: 'Village walking tour', location: 'Imlil village center', startsAt,
        }],
      };
    }
    return { ...trip, origin: 'sample' };
  });
}
