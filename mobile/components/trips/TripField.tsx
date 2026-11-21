import Ionicons from '@expo/vector-icons/Ionicons';
import { useState } from 'react';
import { Modal, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { calendarDate, formatTripDate } from '../../utils/tripDates';
import { AppCard } from '../ui/AppCard';
import { SectionHeader } from '../ui/SectionHeader';
import { TripControl } from './TripUi';

interface TripFieldProps {
  label: string;
  value: string;
  onChange: (value: string) => void;
  error?: string;
  required?: boolean;
  kind?: 'date' | 'time' | 'phone' | 'notes';
  hint?: string;
}

export function TripField({ label, value, onChange, error, required, kind, hint }: TripFieldProps) {
  const { colors } = useAppTheme();
  const [focused, setFocused] = useState(false);
  const [showChoices, setShowChoices] = useState(false);
  const selection = kind === 'date' || kind === 'time';
  const placeholder = kind === 'date' ? 'YYYY-MM-DD' : kind === 'time' ? 'HH:MM' : undefined;
  const options = kind === 'date' ? [calendarDate(), calendarDate(1), calendarDate(7)] : ['07:00', '09:00', '12:00', '15:00', '18:00', '21:00'];

  return (
    <View style={styles.field}>
      <Text style={[typography.label, { color: colors.text }]}>{label}{required ? ' *' : ''}</Text>
      <View style={[styles.inputRow, {
        borderColor: error ? colors.statuses.error.indicator : focused ? colors.action : colors.border,
        backgroundColor: colors.background,
      }]}>
        <TextInput
          accessibilityLabel={label}
          accessibilityHint={error ?? hint ?? placeholder}
          autoCapitalize={selection || kind === 'phone' ? 'none' : 'sentences'}
          autoCorrect={!selection && kind !== 'phone'}
          keyboardType={kind === 'phone' ? 'phone-pad' : 'default'}
          maxLength={kind === 'date' ? 10 : kind === 'time' ? 5 : kind === 'notes' ? 1000 : 160}
          multiline={kind === 'notes'}
          onBlur={() => setFocused(false)}
          onFocus={() => setFocused(true)}
          onChangeText={onChange}
          placeholder={placeholder}
          placeholderTextColor={colors.secondaryText}
          style={[typography.body, styles.input, kind === 'notes' && styles.notes, { color: colors.text }]}
          value={value}
        />
        {selection && (
          <Pressable
            accessibilityRole="button" accessibilityLabel={`Choose ${label.toLowerCase()}`}
            onPress={() => setShowChoices(true)} style={styles.picker}
          >
            <Ionicons name={kind === 'date' ? 'calendar-outline' : 'time-outline'} color={colors.action} size={23} />
          </Pressable>
        )}
      </View>
      {error ? (
        <Text accessibilityLiveRegion="polite" style={[typography.badge, { color: colors.statuses.error.text }]}>{error}</Text>
      ) : hint && <Text style={[typography.badge, { color: colors.secondaryText }]}>{hint}</Text>}
      {selection && showChoices && (
        <Modal transparent visible animationType="none" onRequestClose={() => setShowChoices(false)}>
          <View style={styles.overlay}>
            <View accessibilityViewIsModal style={styles.dialog}>
              <AppCard>
                <SectionHeader title={label} />
                <View style={styles.options}>
                  {options.map(option => (
                    <TripControl key={option} label={kind === 'date' ? formatTripDate(option) : option} onPress={() => {
                      onChange(option);
                      setShowChoices(false);
                    }} />
                  ))}
                </View>
                <TripControl label="Cancel selection" onPress={() => setShowChoices(false)} />
              </AppCard>
            </View>
          </View>
        </Modal>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  field: { gap: spacing.xs },
  inputRow: { flexDirection: 'row', alignItems: 'center', borderWidth: 1, borderRadius: radius.control },
  input: { flex: 1, minHeight: 50, paddingVertical: spacing.sm, paddingHorizontal: spacing.md },
  notes: { minHeight: 100, textAlignVertical: 'top' },
  picker: { width: 48, minHeight: 48, alignItems: 'center', justifyContent: 'center' },
  overlay: { flex: 1, justifyContent: 'center', alignItems: 'center', padding: spacing.xl, backgroundColor: '#00000080' },
  dialog: { width: '100%', maxWidth: 420 },
  options: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
});
