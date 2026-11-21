import { Pressable, StyleSheet, Text } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

type PrimaryButtonProps = { label: string } & (
  | { disabled: true; onPress?: never }
  | { disabled?: false; onPress: () => void }
);

export function PrimaryButton({ label, disabled = false, onPress }: PrimaryButtonProps) {
  const { colors } = useAppTheme();

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [styles.button, {
        backgroundColor: disabled ? colors.surfaceSubtle : colors.action,
        opacity: pressed ? 0.82 : 1,
      }]}
    >
      <Text style={[typography.label, { color: disabled ? colors.secondaryText : colors.onAction }]}>
        {label}
      </Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: {
    minHeight: 48,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.md,
    borderRadius: radius.control,
  },
});
