import { createContext, useCallback, useContext, useMemo, useRef, useState, type PropsWithChildren } from 'react';
import { tripFromDraft, type TripDraft } from '../components/trips/tripDraft';
import { createSampleTrips, type DemoTrip } from '../mocks/trips';

interface TripsState {
  trips: readonly DemoTrip[];
  addTrip: (draft: TripDraft) => DemoTrip;
  updateTrip: (id: string, draft: TripDraft) => void;
  deleteTrip: (id: string) => void;
}

const TripsContext = createContext<TripsState | null>(null);

export function TripsProvider({ children }: PropsWithChildren) {
  const [trips, setTrips] = useState(createSampleTrips);
  const nextId = useRef(1);

  const addTrip = useCallback((draft: TripDraft): DemoTrip => {
    const trip: DemoTrip = { ...tripFromDraft(draft, `session-${nextId.current++}`), origin: 'session' };
    setTrips(previous => [trip, ...previous]);
    return trip;
  }, []);

  const updateTrip = useCallback((id: string, draft: TripDraft) => {
    setTrips(previous => previous.map(trip => trip.id === id
      ? { ...tripFromDraft(draft, id, trip), origin: trip.origin }
      : trip));
  }, []);

  const deleteTrip = useCallback((id: string) => {
    setTrips(previous => previous.filter(trip => trip.id !== id));
  }, []);

  const value = useMemo(() => ({ trips, addTrip, updateTrip, deleteTrip }), [trips, addTrip, updateTrip, deleteTrip]);

  return <TripsContext.Provider value={value}>{children}</TripsContext.Provider>;
}

export function useTrips() {
  const context = useContext(TripsContext);
  if (!context) throw new Error('useTrips must be used within TripsProvider');
  return context;
}
