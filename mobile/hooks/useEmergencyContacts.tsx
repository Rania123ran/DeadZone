import { createContext, useContext, useRef, useState, type PropsWithChildren } from 'react';
import { demoEmergencyContacts } from '../mocks/emergencyContacts';
import type { ContactDraft, EmergencyCenterContact } from '../types/emergency';

interface EmergencyContactsState {
  contacts: readonly EmergencyCenterContact[];
  add: (draft: ContactDraft) => string;
  update: (id: string, draft: ContactDraft) => void;
  remove: (id: string) => void;
}

const EmergencyContacts = createContext<EmergencyContactsState | null>(null);

export function EmergencyContactsProvider({ children }: PropsWithChildren) {
  const [contacts, setContacts] = useState(demoEmergencyContacts);
  const sequence = useRef(0);
  const value: EmergencyContactsState = {
    contacts,
    add: draft => {
      const id = `session-contact-${++sequence.current}`;
      setContacts(previous => [...previous, { ...draft, id }]);
      return id;
    },
    update: (id, draft) => setContacts(previous => previous.map(contact => contact.id === id ? { ...draft, id } : contact)),
    remove: id => setContacts(previous => previous.filter(contact => contact.id !== id)),
  };

  return <EmergencyContacts.Provider value={value}>{children}</EmergencyContacts.Provider>;
}

export function useEmergencyContacts() {
  const context = useContext(EmergencyContacts);
  if (!context) throw new Error('useEmergencyContacts must be used within EmergencyContactsProvider');
  return context;
}
