import { useRef, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { spacing } from '../../constants/theme';
import type { ContactDraft } from '../../types/emergency';
import { validateContact } from '../../utils/emergencyInfo';
import { TripField } from '../trips/TripField';
import { TripControl } from '../trips/TripUi';
import { AppCard } from '../ui/AppCard';
import { PrimaryButton } from '../ui/PrimaryButton';
import { SectionHeader } from '../ui/SectionHeader';

const emptyContact: ContactDraft = { name: '', relationship: '', countryCode: '', phoneNumber: '', note: '' };

export function EmergencyContactForm({ initial, onSave, onCancel }: {
  initial?: ContactDraft; onSave: (draft: ContactDraft) => void; onCancel: () => void;
}) {
  const [draft, setDraft] = useState(initial ?? emptyContact);
  const [errors, setErrors] = useState<ReturnType<typeof validateContact>['errors']>({});
  const submitted = useRef(false);

  function field(key: keyof ContactDraft, label: string, options: Pick<React.ComponentProps<typeof TripField>, 'kind' | 'hint'> = {}) {
    return <TripField label={label} required={key !== 'note'} value={draft[key] ?? ''} error={errors[key]} onChange={value => {
      setDraft(previous => ({ ...previous, [key]: value }));
      setErrors(previous => previous[key] ? { ...previous, [key]: undefined } : previous);
    }} {...options} />;
  }

  function submit() {
    const result = validateContact(draft);
    setErrors(result.errors);
    if (Object.keys(result.errors).length || submitted.current) return;
    submitted.current = true;
    onSave(result.contact);
  }

  return (
    <AppCard>
      <SectionHeader title={initial ? 'Edit Contact' : 'Add Emergency Contact'} />
      {field('name', 'Full name')}
      {field('relationship', 'Relationship')}
      {field('countryCode', 'Country calling code', { kind: 'phone', hint: 'Enter an international calling code such as +1.' })}
      {field('phoneNumber', 'Phone number', { kind: 'phone', hint: 'Enter the number without its country calling code.' })}
      {field('note', 'Optional note', { kind: 'notes' })}
      <PrimaryButton label="Save Contact" onPress={submit} />
      <View style={styles.actions}><TripControl label="Cancel" onPress={onCancel} /></View>
    </AppCard>
  );
}

const styles = StyleSheet.create({ actions: { flexDirection: 'row', gap: spacing.sm } });
