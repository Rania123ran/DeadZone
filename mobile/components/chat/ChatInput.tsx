import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

const messageLimit = 2000;

export function ChatInput({ value, onChange, onSend, sending }: {
  value: string; onChange: (text: string) => void; onSend: () => void; sending: boolean;
}) {
  const { colors } = useAppTheme();
  const disabled = sending || !value.trim();

  return (
    <View style={[styles.bar, { backgroundColor: colors.surface, borderColor: colors.border }]}>
      <View style={styles.inner}>
        <View style={styles.field}>
          <TextInput
            accessibilityLabel="Message"
            accessibilityHint="Ask about the selected trip"
            multiline
            maxLength={messageLimit}
            value={value}
            onChangeText={onChange}
            placeholder="Ask about your trip…"
            placeholderTextColor={colors.secondaryText}
            style={[typography.body, styles.input, { color: colors.text, borderColor: colors.border, backgroundColor: colors.background }]}
          />
          {value.length >= messageLimit - 100 && (
            <Text style={[typography.badge, { color: colors.secondaryText }]}>{value.length} / {messageLimit}</Text>
          )}
        </View>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel="Send message"
          accessibilityState={{ disabled, busy: sending }}
          disabled={disabled}
          onPress={onSend}
          style={({ pressed }) => [styles.send, {
            backgroundColor: disabled ? colors.surfaceSubtle : colors.action,
            opacity: pressed ? 0.78 : 1,
          }]}
        >
          <Ionicons name={sending ? 'ellipsis-horizontal' : 'send'} size={20} color={disabled ? colors.secondaryText : colors.onAction} />
        </Pressable>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  bar: { borderTopWidth: 1, paddingHorizontal: spacing.lg, paddingVertical: spacing.sm },
  inner: { width: '100%', maxWidth: 680, alignSelf: 'center', flexDirection: 'row', gap: spacing.sm, alignItems: 'flex-start' },
  field: { flex: 1, gap: spacing.xs },
  input: { minHeight: 48, maxHeight: 120, borderWidth: 1, borderRadius: radius.control, paddingHorizontal: spacing.md, paddingVertical: spacing.sm, textAlignVertical: 'center' },
  send: { width: 48, height: 48, borderRadius: radius.control, justifyContent: 'center', alignItems: 'center' },
});
