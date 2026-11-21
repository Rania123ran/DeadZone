import { uncheckedReadiness } from '../services/homeDashboard';
import type { HomeDashboardProvider } from '../types/travel';

export const demoDashboardProvider: HomeDashboardProvider = {
  async load() {
    const now = Date.now();
    const day = (offset: number) => new Date(now + offset * 86_400_000).toISOString().slice(0, 10);
    const time = (offset: number) => new Date(now + offset * 3_600_000).toISOString();
    const timeZone = 'Asia/Kolkata';

    return {
      connection: 'not-checked',
      readiness: uncheckedReadiness,
      trips: [{
        id: 'demo-manali-leh',
        name: 'Manali to Leh Road Trip',
        departureCity: 'Manali',
        destinationCity: 'Leh',
        departureDate: day(-1),
        returnDate: day(4),
        status: 'active',
        emergencyContacts: [],
        itinerary: [
          {
            id: 'demo-bus',
            type: 'transportation',
            title: 'Depart for Leh',
            startsAt: time(3),
            endsAt: time(9),
            timeZone,
            location: 'Manali bus station',
            description: 'Meet the group at the departure area.',
          },
          {
            id: 'demo-hotel',
            type: 'hotel-check-in',
            title: 'Guesthouse check-in',
            startsAt: time(11),
            timeZone,
            location: 'Leh',
          },
        ],
      }],
    };
  },
};
