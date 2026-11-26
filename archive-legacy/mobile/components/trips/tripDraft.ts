import type { ItineraryEvent, Trip, TripSchedule, TripStatus, TransportationType } from '../../types/travel';
import { calendarDate, isCalendarDate } from '../../utils/tripDates';

export const transportTypes = ['Flight', 'Train', 'Bus', 'Car', 'Ferry', 'Other'] as const satisfies readonly TransportationType[];

export const blankTripDraft = {
  name: '', departureCity: '', destinationCity: '', departureDate: '', returnDate: '',
  transportType: '' as TransportationType | '', departureLocation: '', arrivalLocation: '',
  transportDepartureTime: '', transportArrivalDate: '', transportArrivalTime: '',
  accommodationName: '', accommodationAddress: '', checkInDate: '', checkInTime: '',
  checkOutDate: '', checkOutTime: '', contactName: '', contactPhone: '', notes: '',
};

export type TripDraft = typeof blankTripDraft;
export type DraftErrors = Partial<Record<keyof TripDraft, string>>;
export type FormStep = 1 | 2 | 3 | 4;

const isClockTime = (time: string) => /^(?:[01]\d|2[0-3]):[0-5]\d$/.test(time);
const optional = (value: string) => value.trim() || undefined;

function toTimestamp({ date, time }: TripSchedule) {
  if (!date || !time || !isCalendarDate(date) || !isClockTime(time)) return undefined;
  const value = new Date(`${date}T${time}:00`);
  return Number.isFinite(value.getTime()) ? value.toISOString() : undefined;
}

function schedules(draft: TripDraft) {
  const day = optional(draft.departureDate);
  const arrivalDay = optional(draft.transportArrivalDate) ?? day;
  return {
    departure: { date: day, time: optional(draft.transportDepartureTime) },
    arrival: { date: arrivalDay, time: optional(draft.transportArrivalTime) },
    checkIn: { date: optional(draft.checkInDate) ?? arrivalDay, time: optional(draft.checkInTime) },
    checkOut: { date: optional(draft.checkOutDate) ?? optional(draft.returnDate), time: optional(draft.checkOutTime) },
  };
}

export function validateTripStep(draft: TripDraft, step: FormStep): DraftErrors {
  const errors: DraftErrors = {};
  const departure = draft.departureDate.trim();
  const returning = draft.returnDate.trim();

  if (step === 1) {
    if (!draft.name.trim()) errors.name = 'Enter a trip name.';
    if (!draft.departureCity.trim()) errors.departureCity = 'Enter a departure city.';
    if (!draft.destinationCity.trim()) errors.destinationCity = 'Enter a destination city.';
    if (!isCalendarDate(departure)) errors.departureDate = 'Enter a valid date as YYYY-MM-DD.';
    if (returning && !isCalendarDate(returning)) errors.returnDate = 'Enter a valid date as YYYY-MM-DD.';
    else if (returning && !errors.departureDate && returning < departure) errors.returnDate = 'Choose a date on or after departure.';
  }

  if (step === 2) {
    const transportDetails = [draft.departureLocation, draft.arrivalLocation, draft.transportDepartureTime, draft.transportArrivalDate, draft.transportArrivalTime];
    const lodgingDetails = [draft.accommodationAddress, draft.checkInDate, draft.checkInTime, draft.checkOutDate, draft.checkOutTime];
    if (!draft.transportType && transportDetails.some(value => value.trim())) errors.transportType = 'Choose a transportation type.';
    if (!draft.accommodationName.trim() && lodgingDetails.some(value => value.trim())) errors.accommodationName = 'Enter the accommodation name.';

    for (const key of ['transportArrivalDate', 'checkInDate', 'checkOutDate'] as const) {
      const value = draft[key].trim();
      if (!value) continue;
      if (!isCalendarDate(value)) errors[key] = 'Enter a valid date as YYYY-MM-DD.';
      else if (value < departure || (returning && value > returning)) errors[key] = 'Choose a date within your trip.';
    }
    for (const key of ['transportDepartureTime', 'transportArrivalTime', 'checkInTime', 'checkOutTime'] as const) {
      const value = draft[key].trim();
      if (value && !isClockTime(value)) errors[key] = 'Enter a time as HH:MM (24-hour clock).';
    }

    const dates = schedules(draft);
    const leaves = toTimestamp(dates.departure);
    const arrives = toTimestamp(dates.arrival);
    const checkIn = toTimestamp(dates.checkIn);
    const checkOut = toTimestamp(dates.checkOut);
    if (!errors.transportArrivalDate && !errors.transportArrivalTime && leaves && arrives && arrives < leaves) {
      errors.transportArrivalTime = 'Arrival must follow departure. For overnight trips, enter the arrival date.';
    }
    if (!dates.checkOut.date && dates.checkOut.time) errors.checkOutDate = 'Enter a date for this check-out time.';
    if (!errors.checkOutDate && dates.checkOut.date && dates.checkIn.date && dates.checkOut.date < dates.checkIn.date) {
      errors.checkOutDate = 'Choose a date on or after check-in.';
    } else if (!errors.checkOutTime && checkIn && checkOut && checkOut < checkIn) {
      errors.checkOutTime = 'Check-out must follow check-in.';
    }
  }

  if (step === 3) {
    const phone = draft.contactPhone.trim();
    if (phone && (!/^\+?[\d ().-]+$/.test(phone) || !/^\d{7,15}$/.test(phone.replace(/\D/g, '')))) {
      errors.contactPhone = 'Enter a phone number with 7 to 15 digits.';
    }
  }

  return errors;
}

export function draftFromTrip(trip: Trip): TripDraft {
  const arrivalDate = trip.transportation?.arrival.date ?? trip.departureDate;
  const checkInDate = trip.accommodation?.checkIn.date;
  const checkOutDate = trip.accommodation?.checkOut.date;
  return {
    name: trip.name, departureCity: trip.departureCity ?? '', destinationCity: trip.destinationCity ?? '',
    departureDate: trip.departureDate ?? '', returnDate: trip.returnDate ?? '',
    transportType: trip.transportation?.type ?? '', departureLocation: trip.transportation?.departureLocation ?? '',
    arrivalLocation: trip.transportation?.arrivalLocation ?? '', transportDepartureTime: trip.transportation?.departure.time ?? '',
    transportArrivalDate: arrivalDate === trip.departureDate ? '' : arrivalDate ?? '', transportArrivalTime: trip.transportation?.arrival.time ?? '',
    accommodationName: trip.accommodation?.name ?? '', accommodationAddress: trip.accommodation?.address ?? '',
    checkInDate: checkInDate === arrivalDate ? '' : checkInDate ?? '', checkInTime: trip.accommodation?.checkIn.time ?? '',
    checkOutDate: checkOutDate === trip.returnDate ? '' : checkOutDate ?? '', checkOutTime: trip.accommodation?.checkOut.time ?? '',
    contactName: trip.emergencyContacts[0]?.name ?? '', contactPhone: trip.emergencyContacts[0]?.phone ?? '', notes: trip.notes ?? '',
  };
}

export function tripFromDraft(draft: TripDraft, id: string, previous?: Trip): Trip {
  const dates = schedules(draft);
  const transportation = draft.transportType ? {
    type: draft.transportType, departureLocation: optional(draft.departureLocation), arrivalLocation: optional(draft.arrivalLocation),
    departure: dates.departure, arrival: dates.arrival,
  } : undefined;
  const accommodationName = optional(draft.accommodationName);
  const accommodation = accommodationName ? {
    name: accommodationName, address: optional(draft.accommodationAddress), checkIn: dates.checkIn, checkOut: dates.checkOut,
  } : undefined;
  const contact = { name: optional(draft.contactName), phone: optional(draft.contactPhone) };
  const emergencyContacts = [...(contact.name || contact.phone ? [contact] : []), ...(previous?.emergencyContacts.slice(1) ?? [])];
  const managedIds = { transport: `${id}-transport`, arrival: `${id}-arrival`, checkIn: `${id}-check-in`, checkOut: `${id}-check-out` };
  const itinerary: ItineraryEvent[] = (previous?.itinerary ?? []).filter(event => !Object.values(managedIds).includes(event.id));

  if (transportation) {
    itinerary.push({
      id: managedIds.transport, type: 'transportation', title: `${transportation.type} departure`,
      location: transportation.departureLocation, startsAt: toTimestamp(dates.departure), endsAt: toTimestamp(dates.arrival),
    });
    if (transportation.arrivalLocation || dates.arrival.time) itinerary.push({
      id: managedIds.arrival, type: 'transportation', title: `${transportation.type} arrival`,
      location: transportation.arrivalLocation, startsAt: toTimestamp(dates.arrival),
    });
  }
  if (accommodation) {
    itinerary.push({ id: managedIds.checkIn, type: 'hotel-check-in', title: `${accommodation.name} check-in`, address: accommodation.address, startsAt: toTimestamp(dates.checkIn) });
    if (dates.checkOut.date || dates.checkOut.time) itinerary.push({
      id: managedIds.checkOut, type: 'hotel-check-out', title: `${accommodation.name} check-out`, address: accommodation.address, startsAt: toTimestamp(dates.checkOut),
    });
  }

  const departureDate = draft.departureDate.trim();
  const returnDate = optional(draft.returnDate);
  const today = calendarDate();
  let status: TripStatus = 'active';
  if (departureDate > today) status = 'upcoming';
  else if ((returnDate ?? departureDate) < today) status = 'completed';

  return {
    id, name: draft.name.trim(), departureCity: optional(draft.departureCity), destinationCity: optional(draft.destinationCity),
    departureDate, returnDate, status, itinerary, transportation, accommodation, emergencyContacts, notes: optional(draft.notes),
  };
}
