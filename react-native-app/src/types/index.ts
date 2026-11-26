export type AppTab = 'home' | 'route' | 'ai' | 'pack';

export type ConnectivityState = 'ONLINE' | 'WEAK' | 'OFFLINE';

export interface RouteCoordinate {
  latitude: number;
  longitude: number;
}

export interface RouteStop {
  id: string;
  name: string;
  shortName: string;
  coordinate: RouteCoordinate;
  elevationMeters?: number;
  isOrigin?: boolean;
  isDestination?: boolean;
}

export interface RouteResource {
  id: string;
  name: string;
  category: 'FUEL' | 'HOTEL' | 'MEDICAL' | 'MECHANIC' | 'POI' | 'PHOTO' | 'GHAT';
  coordinate: RouteCoordinate;
  distanceKm?: number;
  elevationMeters?: number;
  description?: string;
}

export interface RouteStage {
  id: string;
  fromName: string;
  toName: string;
  distanceKm: number;
  durationMinutes: number;
  signalState: 'Good' | 'Weak' | 'Dead Zone';
}

export interface TripFact {
  id: string;
  title: string;
  category: 'TRANSPORT' | 'HOTEL' | 'ROUTE' | 'FUEL' | 'MEDICAL' | 'NOTES';
  text: string;
  distanceKm?: number;
  coordinate?: RouteCoordinate;
}

export interface Trip {
  id: string;
  title: string;
  origin: string;
  destination: string;
  dates: string;
  travelMode: string;
  factsCount: number;
  readinessScore: number;
  imageUrl?: string;
  stops: RouteStop[];
  stages: RouteStage[];
  resources: RouteResource[];
  facts: TripFact[];
}

export interface ChatMessage {
  id: string;
  isUser: boolean;
  text: string;
  path?: 'CLOUD' | 'ON_DEVICE' | 'OFFLINE_VAULT';
  modelName?: string;
  citation?: {
    factId?: string;
    quote: string;
  };
  locationRef?: {
    title: string;
    coordinate: RouteCoordinate;
  };
  requiresLiveCheck?: boolean;
}
