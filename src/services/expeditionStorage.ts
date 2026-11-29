import AsyncStorage from '@react-native-async-storage/async-storage';
import { Trip, TripFact } from '../types';

const tripKey = '@deadzone/expeditions/v1';
const noteKey = (tripId: string) => `@deadzone/trip-notes/v1/${tripId}`;

export type ExpeditionPreferences = { trips: Trip[]; selectedId: string };

export async function readExpeditions(): Promise<ExpeditionPreferences | null> {
  const serialized = await AsyncStorage.getItem(tripKey);
  return serialized ? JSON.parse(serialized) as ExpeditionPreferences : null;
}

export function writeExpeditions(value: ExpeditionPreferences): Promise<void> {
  return AsyncStorage.setItem(tripKey, JSON.stringify(value));
}

export async function readTripNotes(tripId: string): Promise<TripFact[]> {
  const value = await AsyncStorage.getItem(noteKey(tripId));
  return value ? JSON.parse(value) as TripFact[] : [];
}

export function writeTripNotes(tripId: string, notes: TripFact[]): Promise<void> {
  return AsyncStorage.setItem(noteKey(tripId), JSON.stringify(notes));
}
