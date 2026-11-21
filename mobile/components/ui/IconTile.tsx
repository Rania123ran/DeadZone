import Ionicons from '@expo/vector-icons/Ionicons';
import type { ComponentProps } from 'react';
import { StyleSheet, View } from 'react-native';
import { radius } from '../../constants/theme';
import { useAppTheme } from '../../hooks/useAppTheme';

export type IconName = ComponentProps<typeof Ionicons>['name'];

interface IconTileProps {
  name: IconName;
  variant?: 'surface' | 'hero';
}

export function IconTile({ name, variant = 'surface' }: IconTileProps) {
  const { colors } = useAppTheme();
  const isHero = variant === 'hero';

  return (
    <View style={[styles.tile, { backgroundColor: isHero ? colors.heroBorder : colors.selected }]}>
      <Ionicons name={name} size={23} color={isHero ? colors.heroAccent : colors.action} />
    </View>
  );
}

const styles = StyleSheet.create({
  tile: { width: 46, height: 46, borderRadius: radius.control, alignItems: 'center', justifyContent: 'center' },
});
