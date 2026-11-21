import { Text } from 'react-native';
import { typography } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

export function SectionHeader({ title }: { title: string }) {
  const { colors } = useAppTheme();

  return <Text accessibilityRole="header" style={[typography.section, { color: colors.text }]}>{title}</Text>;
}
