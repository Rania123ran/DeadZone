import AsyncStorage from '@react-native-async-storage/async-storage';
import { RouteCoordinate, RouteStop, Trip } from '../types';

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
  if (!trip.stops || trip.stops.length < 2) {
    return generateCurvedRoadPolyline(trip.stops || []);
  }

  const key = routeKey(trip);

  try {
    const query = 'overview=full&geometries=geojson&steps=false';
    const response = await fetch(`https://router.project-osrm.org/route/v1/driving/${key}?${query}`, { signal });
    if (!response.ok) throw new Error('OSRM server response error');
    const result = await response.json();
    const route = result.routes?.[0];
    const points = route?.geometry?.coordinates;

    if (
      result.code === 'Ok' &&
      Array.isArray(points) &&
      points.length >= 2 &&
      Number.isFinite(route.distance) &&
      route.distance > 0
    ) {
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
  } catch (e: any) {
    if (signal?.aborted || e?.name === 'AbortError' || String(e)?.includes('Aborted') || String(e?.message)?.includes('Aborted')) {
      return generateCurvedRoadPolyline(trip.stops);
    }
    console.warn('[RoutingService] OSRM route fetch failed, using fallback corridor geometry:', e?.message || e);
  }

  return generateCurvedRoadPolyline(trip.stops);
}

function generateCurvedRoadPolyline(stops: RouteStop[]): RouteGeometryResult {
  if (stops.length < 2) {
    return {
      coordinates: stops.map((s) => s.coordinate),
      distanceKm: 0,
      durationMinutes: 0,
    };
  }

  const coordinates: RouteCoordinate[] = [];
  let totalDistKm = 0;

  for (let i = 0; i < stops.length - 1; i++) {
    const c1 = stops[i].coordinate;
    const c2 = stops[i + 1].coordinate;
    const dist = haversineDistanceKm(c1, c2);
    totalDistKm += dist;

    const steps = 20;
    for (let j = 0; j <= steps; j++) {
      if (i > 0 && j === 0) continue;
      const t = j / steps;
      // Add slight road curvature offset
      const curveOffset = Math.sin(t * Math.PI) * 0.006 * (i % 2 === 0 ? 1 : -1);
      const lat = c1.latitude + (c2.latitude - c1.latitude) * t + curveOffset;
      const lon = c1.longitude + (c2.longitude - c1.longitude) * t + curveOffset * 0.6;
      coordinates.push({ latitude: lat, longitude: lon });
    }
  }

  return {
    coordinates,
    distanceKm: Math.round(totalDistKm),
    durationMinutes: Math.round(totalDistKm * 1.4),
  };
}

function haversineDistanceKm(c1: RouteCoordinate, c2: RouteCoordinate): number {
  const R = 6371;
  const dLat = ((c2.latitude - c1.latitude) * Math.PI) / 180;
  const dLon = ((c2.longitude - c1.longitude) * Math.PI) / 180;
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos((c1.latitude * Math.PI) / 180) *
      Math.cos((c2.latitude * Math.PI) / 180) *
      Math.sin(dLon / 2) *
      Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return R * c;
}
