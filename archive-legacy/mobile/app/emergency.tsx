import { setStringAsync } from 'expo-clipboard';
import { useFocusEffect, useLocalSearchParams, useRouter } from 'expo-router';
import { useCallback, useState } from 'react';
import { Alert, BackHandler, Keyboard, KeyboardAvoidingView, Platform, StyleSheet, Text, View } from 'react-native';
import { ContactDetailsCard, EmergencyContactCard, EmergencyHeader, EmergencyNumberCard, ImportantAddressCard } from '../components/emergency/EmergencyCards';
import { EmergencyContactForm } from '../components/emergency/EmergencyContactForm';
import { TripControl } from '../components/trips/TripUi';
import { AppCard } from '../components/ui/AppCard';
import { EmptyState } from '../components/ui/EmptyState';
import { PrimaryButton } from '../components/ui/PrimaryButton';
import { ScreenContainer } from '../components/ui/ScreenContainer';
import { SectionHeader } from '../components/ui/SectionHeader';
import { spacing, typography } from '../constants/theme';
import { useAppTheme } from '../hooks/useAppTheme';
import { useEmergencyContacts } from '../hooks/useEmergencyContacts';
import { useTrips } from '../hooks/useTrips';
import type { EmergencyCenterContact } from '../types/emergency';
import { getImportantAddresses } from '../utils/emergencyInfo';

type Pane = { kind: 'list' | 'add' } | { kind: 'contact' | 'edit' | 'address'; id: string };
const list: Pane = { kind: 'list' };
const showDemoCall = () => Alert.alert('Demo Mode', 'Calling is not enabled in demo mode.');

export default function EmergencyScreen() {
  const router = useRouter();
  const { tripId } = useLocalSearchParams<{ tripId?: string }>();
  const { trips } = useTrips();
  const { colors } = useAppTheme();
  const { contacts, add, update, remove } = useEmergencyContacts();
  const [pane, setPane] = useState<Pane>(list);
  const [feedback, setFeedback] = useState<{ text: string; failed?: boolean }>();
  const trip = trips.find(item => item.id === tripId);
  const addresses = getImportantAddresses(tripId ? (trip ? [trip] : []) : trips);
  const contact = 'id' in pane && pane.kind !== 'address' ? contacts.find(item => item.id === pane.id) : undefined;
  const address = pane.kind === 'address' ? addresses.find(item => item.id === pane.id) : undefined;
  const editing = pane.kind === 'add' || (pane.kind === 'edit' && !!contact);
  const detailsMissing = pane.kind === 'address' ? !address : (pane.kind === 'contact' || pane.kind === 'edit') && !contact;

  function open(next: Pane) {
    setFeedback(undefined);
    setPane(next);
  }

  const goBack = useCallback(() => {
    Keyboard.dismiss();
    setFeedback(undefined);
    if (pane.kind === 'edit') setPane({ kind: 'contact', id: pane.id });
    else if (pane.kind !== 'list') setPane(list);
    else if (router.canGoBack()) router.back();
    else router.replace('/');
  }, [pane, router]);

  useFocusEffect(useCallback(() => {
    if (pane.kind === 'list') return;
    const subscription = BackHandler.addEventListener('hardwareBackPress', () => {
      goBack();
      return true;
    });
    return () => subscription.remove();
  }, [pane.kind, goBack]));

  async function copy(value: string, label: 'Phone number' | 'Address') {
    try {
      const copied = await setStringAsync(value);
      if (!copied) throw new Error('Clipboard rejected the text');
      setFeedback({ text: `${label} copied to clipboard.` });
    } catch {
      setFeedback({ text: 'Could not copy. You can select the text and copy it manually.', failed: true });
    }
  }

  const copyPhone = (item: EmergencyCenterContact) => void copy(`${item.countryCode} ${item.phoneNumber}`, 'Phone number');

  function confirmRemove(item: EmergencyCenterContact) {
    Alert.alert('Delete this demo contact?', `“${item.name}” will be removed from this session.`, [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Delete', style: 'destructive', onPress: () => {
        remove(item.id);
        setPane(list);
        setFeedback({ text: 'Contact removed from this session.' });
      } },
    ], { cancelable: true });
  }

  return (
    <KeyboardAvoidingView style={styles.screen} behavior={editing ? (Platform.OS === 'ios' ? 'padding' : 'height') : undefined}>
      <ScreenContainer key={pane.kind}>
        <TripControl label="Back" icon="arrow-back" onPress={goBack} />
        <EmergencyHeader />
        {feedback && (
          <Text accessibilityLiveRegion="polite" style={[typography.label, { color: feedback.failed ? colors.statuses.error.text : colors.text }]}>{feedback.text}</Text>
        )}
        {pane.kind === 'list' && (
          <>
            <View style={styles.section}>
              <SectionHeader title="Emergency Contacts" />
              <Text style={[typography.label, { color: colors.secondaryText }]}>Sample contacts are fictional. Contact changes last for this app session.</Text>
              <PrimaryButton label="Add Contact" onPress={() => open({ kind: 'add' })} />
              {contacts.length ? contacts.map(item => (
                <EmergencyContactCard key={item.id} contact={item} onCall={showDemoCall} onCopy={() => copyPhone(item)} onView={() => open({ kind: 'contact', id: item.id })} />
              )) : (
                <AppCard><EmptyState icon="people-outline" title="No emergency contacts yet." description="Add a demo contact to keep their details handy for this session." /></AppCard>
              )}
            </View>
            <View style={styles.section}>
              <SectionHeader title="Important Addresses" />
              {trip && <Text style={[typography.label, { color: colors.secondaryText }]}>{trip.name}</Text>}
              {addresses.length ? addresses.map(item => (
                <ImportantAddressCard key={item.id} item={item} onCopy={() => void copy(item.address, 'Address')} onView={() => open({ kind: 'address', id: item.id })} />
              )) : (
                <AppCard><EmptyState icon="location-outline" title="No addresses available." description="Addresses appear when recorded in the trip’s accommodation or itinerary details." /></AppCard>
              )}
            </View>
            <EmergencyNumberCard />
          </>
        )}
        {editing && (
          <EmergencyContactForm initial={pane.kind === 'edit' ? contact : undefined} onCancel={goBack} onSave={draft => {
            Keyboard.dismiss();
            if (pane.kind === 'edit') {
              update(pane.id, draft);
              setPane({ kind: 'contact', id: pane.id });
              setFeedback({ text: 'Contact updated for this session.' });
            } else {
              setPane({ kind: 'contact', id: add(draft) });
              setFeedback({ text: 'Contact added for this session.' });
            }
          }} />
        )}
        {pane.kind === 'contact' && contact && (
          <ContactDetailsCard contact={contact} onCall={showDemoCall} onCopy={() => copyPhone(contact)}
            onEdit={() => open({ kind: 'edit', id: contact.id })} onDelete={() => confirmRemove(contact)} />
        )}
        {address && <ImportantAddressCard item={address} onCopy={() => void copy(address.address, 'Address')} />}
        {detailsMissing && (
          <AppCard><EmptyState icon="information-circle-outline" title="Details unavailable." description="Return to the Emergency Center to see the information available in this session." /></AppCard>
        )}
      </ScreenContainer>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({ screen: { flex: 1 }, section: { gap: spacing.md } });
