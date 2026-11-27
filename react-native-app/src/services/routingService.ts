import AsyncStorage from '@react-native-async-storage/async-storage';
import { RouteCoordinate, Trip } from '../types';

export type TravelMode = 'bike' | 'car' | 'walk';

export interface RouteGeometryResult {
  coordinates: RouteCoordinate[];
  distanceKm: number;
  durationMinutes: number;
}

function routeKey(trip: Trip) {
  return trip.stops.map(({ coordinate }) => `${coordinate.longitude},${coordinate.latitude}`).join(';');
}

export async function readRoadRoute(trip: Trip): Promise<RouteGeometryResult | null> {
  const key = routeKey(trip);
  if (!key || trip.stops.length < 2) return null;
  try {
    const value = await AsyncStorage.getItem(`@deadzone/osrm-driving/v1/${trip.id}`);
    if (!value) return null;
    const cached = JSON.parse(value);
    return cached.key === key ? cached.route : null;
  } catch {
    return null;
  }
}

export async function fetchRoadSnappedRoute(trip: Trip, signal: AbortSignal): Promise<RouteGeometryResult> {
  if (trip.stops.length < 2) throw new Error('Add at least two mapped stops.');
  const key = routeKey(trip);
  const query = 'overview=full&geometries=geojson&steps=false';
  const response = await fetch(`https://router.project-osrm.org/route/v1/driving/${key}?${query}`, { signal });
  if (!response.ok) throw new Error('The routing server is unavailable.');
  const result = await response.json();
  const route = result.routes?.[0];
  const points = route?.geometry?.coordinates;
  if (result.code !== 'Ok' || !Array.isArray(points) || points.length < 2 ||
      !Number.isFinite(route.distance) || route.distance <= 0 ||
      !Number.isFinite(route.duration) || route.duration <= 0 ||
      !points.every(point => Array.isArray(point) &&
        Number.isFinite(point[0]) && Math.abs(point[0]) <= 180 &&
        Number.isFinite(point[1]) && Math.abs(point[1]) <= 90)) {
    throw new Error('No verified road route was returned for these stops.');
  }
  const geometry: RouteGeometryResult = {
    coordinates: points.map(([longitude, latitude]) => ({ latitude, longitude })),
    distanceKm: route.distance / 1000,
    durationMinutes: route.duration / 60,
  };
  if (!signal.aborted) {
    void AsyncStorage.setItem(`@deadzone/osrm-driving/v1/${trip.id}`, JSON.stringify({ key, route: geometry })).catch(() => {});
  }
  return geometry;
}
