import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Switch, Text, View } from 'react-native';
import { radius, spacing, typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';
import { IconTile, type IconName } from '../ui/IconTile';

export function SettingsSelector<T extends string>({ label, value, choices, onChange }: {
  label: string; value: T; choices: readonly { value: T; label: string }[]; onChange: (value: T) => void;
}) {
  const { colors } = useAppTheme();
  return (
    <View accessibilityRole="radiogroup" accessibilityLabel={label} style={styles.options}>
      {choices.map(choice => {
        const checked = choice.value === value;
        return (
          <Pressable key={choice.value} accessibilityRole="radio" accessibilityLabel={choice.label} accessibilityState={{ checked }}
            onPress={() => onChange(choice.value)} style={({ pressed }) => [styles.option, {
              backgroundColor: checked ? colors.selected : colors.surface,
              borderColor: checked ? colors.action : colors.border,
              opacity: pressed ? 0.78 : 1,
            }]}
          >
            <Text style={[typography.label, styles.center, { color: checked ? colors.action : colors.text }]}>{choice.label}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}

export function SettingsToggle({ label, value, onChange }: {
  label: string; value: boolean; onChange: (enabled: boolean) => void;
}) {
  const { colors } = useAppTheme();
  return (
    <View style={[styles.toggle, { borderColor: colors.border }]}>
      <Text style={[typography.label, styles.copy, { color: colors.text }]}>{label}</Text>
      <Switch accessible accessibilityLabel={label} accessibilityRole="switch" accessibilityState={{ checked: value }} value={value}
        onValueChange={onChange} trackColor={{ false: colors.border, true: colors.action }} />
    </View>
  );
}

export function SettingsLink({ label, description, icon, onPress }: {
  label: string; description: string; icon: IconName; onPress: () => void;
}) {
  const { colors } = useAppTheme();
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={label} accessibilityHint={description} onPress={onPress}
      style={({ pressed }) => [styles.link, { backgroundColor: pressed ? colors.selected : colors.surface, borderColor: colors.border }]}
    >
      <IconTile name={icon} />
      <View style={styles.copy}>
        <Text style={[typography.card, { color: colors.text }]}>{label}</Text>
        <Text style={[typography.label, { color: colors.secondaryText }]}>{description}</Text>
      </View>
      <Ionicons name="chevron-forward" size={18} color={colors.action} />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  options: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  option: { flexGrow: 1, minHeight: 48, padding: spacing.md, justifyContent: 'center', borderWidth: 1, borderRadius: radius.control },
  center: { textAlign: 'center' },
  toggle: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, minHeight: 48, borderTopWidth: 1, paddingTop: spacing.xs },
  link: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, padding: spacing.lg, borderWidth: 1, borderRadius: radius.card },
  copy: { flex: 1, gap: spacing.xs },
});
