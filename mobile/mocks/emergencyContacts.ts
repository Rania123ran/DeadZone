import type { EmergencyCenterContact } from '../types/emergency';

// NANPA reserves 555-0100 through 555-0199 as fictitious, non-working numbers.
export const demoEmergencyContacts: readonly EmergencyCenterContact[] = [
  { id: 'sample-companion', name: 'Alex Demo', relationship: 'Sample travel companion', countryCode: '+1', phoneNumber: '202-555-0104', note: 'Fictional contact for this demo.' },
  { id: 'sample-check-in', name: 'Jordan Demo', relationship: 'Sample check-in contact', countryCode: '+1', phoneNumber: '202-555-0136' },
];
