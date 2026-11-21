import type { ContactDraft, ImportantAddress } from '../types/emergency';
import type { Trip } from '../types/travel';

export function validateContact(draft: ContactDraft) {
  const errors: Partial<Record<keyof ContactDraft, string>> = {};
  const { name, relationship, countryCode, phoneNumber, note } = draft;
  const contact: ContactDraft = {
    name: name.trim(), relationship: relationship.trim(), countryCode: countryCode.trim(),
    phoneNumber: phoneNumber.trim(), note: note?.trim() || undefined,
  };
  if (!contact.name) errors.name = 'Enter a full name.';
  if (!contact.relationship) errors.relationship = 'Enter a relationship or description.';
  if (!/^\+[1-9]\d{0,2}$/.test(contact.countryCode)) errors.countryCode = 'Use + followed by 1 to 3 digits.';

  const digits = contact.phoneNumber.replace(/\D/g, '');
  const length = contact.countryCode.replace(/\D/g, '').length + digits.length;
  if (!/^[\d(). -]+$/.test(contact.phoneNumber) || digits.length < 4 || length < 7 || length > 15) {
    errors.phoneNumber = 'Enter a phone number with 7 to 15 digits including the calling code.';
  }
  return { contact, errors };
}

export function getImportantAddresses(trips: readonly Trip[]): ImportantAddress[] {
  return trips.flatMap(trip => {
    const addresses: ImportantAddress[] = [];
    const seen = new Set<string>();
    function add(id: string, title: string, kind: ImportantAddress['kind'], value?: string) {
      const address = value?.trim();
      if (!address || seen.has(address.toLowerCase())) return;
      seen.add(address.toLowerCase());
      addresses.push({ id: `${trip.id}:${id}`, tripName: trip.name, title, kind, address });
    }

    const lodging = trip.accommodation;
    if (lodging) add('accommodation', lodging.name, 'Accommodation', lodging.address);
    for (const event of trip.itinerary) add(`event:${event.id}`, event.title, 'Itinerary stop', event.address);
    return addresses;
  });
}
