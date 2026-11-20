import type { Fact } from '@core';

export const SAMPLE_TRIP_ID = 'manali-leh-2026';

export const SAMPLE_FACTS: Fact[] = [
  {
    id: 'ticket-bus-01',
    tripId: SAMPLE_TRIP_ID,
    kind: 'ticket',
    title: 'HRTC Morning Bus to Keylong',
    text: 'Ticket #HRTC-88392. Departs Manali ISBT at 06:00 AM on June 12. Seat 14B. Arrival in Keylong expected around 11:30 AM via Atal Tunnel.',
    source: 'user',
    updatedAt: Date.now()
  },
  {
    id: 'hotel-keylong-02',
    tripId: SAMPLE_TRIP_ID,
    kind: 'hotel',
    title: 'Hotel Dekyid Keylong Confirmation',
    text: 'Reservation #DK-9021 for 1 night. Check-in time is 14:00 (early luggage drop permitted from 10:00 AM). Check-out time is 10:00 AM. Breakfast included from 07:00 AM.',
    source: 'user',
    updatedAt: Date.now()
  },
  {
    id: 'rental-bike-03',
    tripId: SAMPLE_TRIP_ID,
    kind: 'transit',
    title: 'Himalayan 450 Bike Rental Agreement',
    text: 'Rental voucher #MR-411. Pick up Royal Enfield Himalayan at Mountain Riders Old Manali. Drop-off at Leh Old Road branch. Security deposit ₹10,000 paid via card. Helmet and basic puncture kit included.',
    source: 'user',
    updatedAt: Date.now()
  },
  {
    id: 'permit-rohtang-04',
    tripId: SAMPLE_TRIP_ID,
    kind: 'pack',
    title: 'Rohtang & Beyond Inner Line Permit',
    text: 'Permit ID #HP-LA-2026-4412. Valid for traveler Balaji and 1 companion from June 12 to June 16, 2026. Required check-in at Koksar and Sarchu police checkpoints.',
    source: 'user',
    updatedAt: Date.now()
  },
  {
    id: 'pack-fuel-05',
    tripId: SAMPLE_TRIP_ID,
    kind: 'pack',
    title: 'Critical Route Advisory: Fuel at Tandi',
    text: 'Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh. The distance to the next fuel pump is 365 km with zero filling stations in between. Travelers must carry at least 10 liters spare fuel in approved jerry cans.',
    source: 'cloud',
    retrievedAt: Date.now(),
    updatedAt: Date.now()
  },
  {
    id: 'emergency-helpline-06',
    tripId: SAMPLE_TRIP_ID,
    kind: 'emergency',
    title: 'Official Emergency Numbers & Medical Posts',
    text: 'National Emergency: 112. Himachal Disaster Management Authority: 1077. Army Medical Post with hyperbaric chamber available at Sarchu Military Transit Camp and Pang Camp.',
    source: 'static',
    updatedAt: Date.now()
  }
];
