import type { Trip } from '../types/travel';

export function summarizeDemoTrips(trips: readonly Trip[]) {
  const itineraryCount = trips.reduce((total, trip) => total + trip.itinerary.length, 0);
  const accommodations = trips.flatMap(trip => trip.accommodation ? [trip.accommodation] : []);
  const contacts = trips.flatMap(trip => trip.emergencyContacts);

  return {
    tripCount: trips.length,
    itineraryCount,
    accommodationCount: accommodations.length,
    contactCount: contacts.length,
    hasDepartureTime: trips.some(trip => !!trip.transportation?.departure.time?.trim()),
    hasAccommodationAddress: accommodations.some(place => !!place.address?.trim()),
    hasEmergencyPhone: contacts.some(contact => !!contact.phone?.trim()),
  };
}
