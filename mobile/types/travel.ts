export type TripStatus = 'upcoming' | 'active' | 'completed';
export type EventType = 'transportation' | 'hotel-check-in' | 'hotel-check-out' | 'activity';
export type ConnectionStatus = 'online' | 'offline' | 'checking' | 'limited' | 'unknown' | 'not-checked';
export type ReadinessStatus = 'available' | 'unavailable' | 'not-checked' | 'setup-required';

export type TransportationType = 'Flight' | 'Train' | 'Bus' | 'Car' | 'Ferry' | 'Other';

export interface TripSchedule {
  date?: string;
  time?: string;
}

export interface Transportation {
  type: TransportationType;
  departureLocation?: string;
  arrivalLocation?: string;
  departure: TripSchedule;
  arrival: TripSchedule;
}

export interface Accommodation {
  name: string;
  address?: string;
  checkIn: TripSchedule;
  checkOut: TripSchedule;
}

export interface EmergencyContact {
  name?: string;
  phone?: string;
}

export interface ItineraryEvent {
  id: string;
  title: string;
  type: EventType;
  /** ISO timestamp with a UTC offset when the time is known. */
  startsAt?: string;
  endsAt?: string;
  timeZone?: string;
  location?: string;
  address?: string;
  description?: string;
}

export interface Trip {
  id: string;
  name: string;
  departureCity?: string;
  destinationCity?: string;
  /** Calendar date in YYYY-MM-DD format. */
  departureDate?: string;
  returnDate?: string;
  status: TripStatus;
  itinerary: readonly ItineraryEvent[];
  emergencyContacts: readonly EmergencyContact[];
  transportation?: Transportation;
  accommodation?: Accommodation;
  notes?: string;
}

export interface OfflineReadiness {
  offlineAvailability: ReadinessStatus;
  savedTripData: ReadinessStatus;
  emergencyContacts: ReadinessStatus;
  localAI: ReadinessStatus;
}

export interface TravelAlert {
  id: string;
  message: string;
}

export interface HomeDashboardData {
  trips: readonly Trip[];
  connection: ConnectionStatus;
  readiness: OfflineReadiness;
}

export interface HomeDashboardProvider {
  load: () => Promise<HomeDashboardData>;
}
