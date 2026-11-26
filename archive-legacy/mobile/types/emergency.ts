export interface EmergencyCenterContact {
  id: string;
  name: string;
  relationship: string;
  countryCode: string;
  phoneNumber: string;
  note?: string;
}

export type ContactDraft = Omit<EmergencyCenterContact, 'id'>;

export interface ImportantAddress {
  id: string;
  title: string;
  tripName: string;
  address: string;
  kind: 'Accommodation' | 'Itinerary stop';
}
