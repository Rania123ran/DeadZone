import { useFocusEffect } from 'expo-router';
import { useCallback, useRef, useState } from 'react';
import { BackHandler, Keyboard, Pressable, StyleSheet, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { AppCard } from '../ui/AppCard';
import { AppHeader } from '../ui/AppHeader';
import { PrimaryButton } from '../ui/PrimaryButton';
import { ScreenContainer } from '../ui/ScreenContainer';
import { SectionHeader } from '../ui/SectionHeader';
import { AccommodationContent, EmergencyContactContent, TransportationContent, TripFact, TripOverview } from './TripContent';
import { TripField } from './TripField';
import { DemoNotice, TripControl } from './TripUi';
import { blankTripDraft, transportTypes, tripFromDraft, validateTripStep, type DraftErrors, type FormStep, type TripDraft } from './tripDraft';

const steps = ['Basic Information', 'Transportation & Accommodation', 'Additional Information', 'Review'] as const;

interface TripFormProps {
  initial?: TripDraft;
  onCancel: () => void;
  onSubmit: (draft: TripDraft) => void;
}

export function TripForm({ initial, onCancel, onSubmit }: TripFormProps) {
  const { colors } = useAppTheme();
  const [draft, setDraft] = useState<TripDraft>(initial ?? blankTripDraft);
  const [step, setStep] = useState<FormStep>(1);
  const [errors, setErrors] = useState<DraftErrors>({});
  const submitted = useRef(false);

  const previousStep = useCallback(() => {
    Keyboard.dismiss();
    setErrors({});
    if (step === 1) onCancel();
    else setStep((step - 1) as FormStep);
  }, [step, onCancel]);

  useFocusEffect(useCallback(() => {
    if (step === 1) return;
    const subscription = BackHandler.addEventListener('hardwareBackPress', () => {
      previousStep();
      return true;
    });
    return () => subscription.remove();
  }, [step, previousStep]));

  function change<K extends keyof TripDraft>(key: K, value: TripDraft[K]) {
    setDraft(previous => ({ ...previous, [key]: value }));
    setErrors(previous => previous[key] ? { ...previous, [key]: undefined } : previous);
  }

  function advance() {
    Keyboard.dismiss();
    const validation = validateTripStep(draft, step);
    setErrors(validation);
    if (Object.keys(validation).length) return;

    if (step !== 4) {
      setStep((step + 1) as FormStep);
    } else if (!submitted.current) {
      submitted.current = true;
      onSubmit(draft);
    }
  }

  function field(key: Exclude<keyof TripDraft, 'transportType'>, label: string, options: Pick<React.ComponentProps<typeof TripField>, 'required' | 'kind' | 'hint'> = {}) {
    return <TripField label={label} value={draft[key]} onChange={value => change(key, value)} error={errors[key]} {...options} />;
  }

  const review = step === 4 ? tripFromDraft(draft, 'review') : undefined;

  return (
    <ScreenContainer key={step}>
      <TripControl label="Back" icon="arrow-back" onPress={previousStep} />
      <AppHeader title={initial ? 'Edit Trip' : 'Create Trip'} subtitle={steps[step - 1]} />
      <DemoNotice />
      <View style={styles.progress} accessibilityRole="progressbar" accessibilityLabel="Trip form progress" accessibilityValue={{ min: 1, max: 4, now: step }}>
        <Text style={[typography.label, { color: colors.secondaryText }]}>Step {step} of 4</Text>
        <View style={styles.segments}>
          {steps.map((title, index) => <View key={title} style={[styles.segment, { backgroundColor: index < step ? colors.action : colors.border }]} />)}
        </View>
      </View>
      {step === 1 && (
        <AppCard>
          {field('name', 'Trip name', { required: true })}
          {field('departureCity', 'Departure city', { required: true })}
          {field('destinationCity', 'Destination city', { required: true })}
          {field('departureDate', 'Departure date', { kind: 'date', required: true })}
          {field('returnDate', 'Return date', { kind: 'date', hint: 'Optional' })}
        </AppCard>
      )}
      {step === 2 && (
        <>
          <Text style={[typography.label, { color: colors.secondaryText }]}>Optional. Enter times in your device’s current time zone.</Text>
          <AppCard>
            <SectionHeader title="Transportation" />
            <Text style={[typography.label, { color: colors.text }]}>Transportation type</Text>
            <View style={styles.choices} accessibilityRole="radiogroup" accessibilityLabel="Transportation type">
              {(['', ...transportTypes] as const).map(type => {
                const checked = draft.transportType === type;
                return (
                  <Pressable key={type} accessibilityRole="radio" accessibilityState={{ checked }} onPress={() => change('transportType', type)}
                    style={[styles.choice, { borderColor: checked ? colors.action : colors.border, backgroundColor: checked ? colors.selected : colors.surface }]}
                  >
                    <Text style={[typography.label, { color: checked ? colors.action : colors.text }]}>{type || 'None'}</Text>
                  </Pressable>
                );
              })}
            </View>
            {!!errors.transportType && <Text accessibilityLiveRegion="polite" style={[typography.badge, { color: colors.statuses.error.text }]}>{errors.transportType}</Text>}
            {field('departureLocation', 'Departure location')}
            {field('arrivalLocation', 'Arrival location')}
            {field('transportDepartureTime', 'Departure time', { kind: 'time' })}
            {field('transportArrivalDate', 'Arrival date', { kind: 'date', hint: 'Defaults to the departure date.' })}
            {field('transportArrivalTime', 'Arrival time', { kind: 'time' })}
          </AppCard>
          <AppCard>
            <SectionHeader title="Accommodation" />
            {field('accommodationName', 'Accommodation name')}
            {field('accommodationAddress', 'Accommodation address')}
            {field('checkInDate', 'Check-in date', { kind: 'date', hint: 'Defaults to the arrival date.' })}
            {field('checkInTime', 'Check-in time', { kind: 'time' })}
            {field('checkOutDate', 'Check-out date', { kind: 'date', hint: 'Defaults to the return date, if set.' })}
            {field('checkOutTime', 'Check-out time', { kind: 'time' })}
          </AppCard>
        </>
      )}
      {step === 3 && (
        <AppCard>
          <SectionHeader title="Emergency Contact" />
          {field('contactName', 'Emergency contact name', { hint: 'Optional' })}
          {field('contactPhone', 'Emergency contact phone', { kind: 'phone', hint: 'Optional' })}
          {field('notes', 'Additional notes', { kind: 'notes', hint: 'Optional' })}
        </AppCard>
      )}
      {review && (
        <>
          <AppCard><SectionHeader title="Trip Overview" /><TripFact label="Trip name" value={review.name} /><TripOverview trip={review} /></AppCard>
          <AppCard><SectionHeader title="Transportation" /><TransportationContent transportation={review.transportation} /></AppCard>
          <AppCard><SectionHeader title="Accommodation" /><AccommodationContent accommodation={review.accommodation} /></AppCard>
          <AppCard><SectionHeader title="Emergency Contact" /><EmergencyContactContent contacts={review.emergencyContacts} /></AppCard>
        </>
      )}
      <PrimaryButton label={step === 4 ? initial ? 'Apply Demo Changes' : 'Create Trip' : 'Next'} onPress={advance} />
    </ScreenContainer>
  );
}

const styles = StyleSheet.create({
  progress: { gap: spacing.sm },
  segments: { flexDirection: 'row', gap: spacing.xs },
  segment: { flex: 1, height: 4, borderRadius: radius.pill },
  choices: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  choice: { minHeight: 48, justifyContent: 'center', paddingHorizontal: spacing.md, borderWidth: 1, borderRadius: radius.control },
});
