import React from 'react';
import { StyleSheet, ViewStyle, StyleProp, Pressable } from 'react-native';
import { Colors } from '../theme/colors';

interface Props {
  children: React.ReactNode;
  style?: StyleProp<ViewStyle>;
  onPress?: () => void;
  variant?: 'card' | 'interactive' | 'hero' | 'danger' | 'pill' | 'sky' | 'amber';
}

export const GradientSurface: React.FC<Props> = ({
  children,
  style,
  onPress,
  variant = 'card',
}) => {
  const getVariantStyle = () => {
    switch (variant) {
      case 'hero':
        return styles.heroSurface;
      case 'interactive':
        return styles.interactiveSurface;
      case 'danger':
        return styles.dangerSurface;
      case 'pill':
        return styles.pillSurface;
      case 'sky':
        return styles.skySurface;
      case 'amber':
        return styles.amberSurface;
      case 'card':
      default:
        return styles.cardSurface;
    }
  };

  if (onPress) {
    return (
      <Pressable
        onPress={onPress}
        style={({ pressed }) => [
          getVariantStyle(),
          style,
          pressed && styles.pressed,
        ]}
      >
        {children}
      </Pressable>
    );
  }

  return <Pressable style={[getVariantStyle(), style]}>{children}</Pressable>;
};

const styles = StyleSheet.create({
  cardSurface: {
    backgroundColor: Colors.cardBg,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    padding: 16,
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.35,
    shadowRadius: 8,
    elevation: 5,
  },
  heroSurface: {
    backgroundColor: Colors.navy700,
    borderRadius: 24,
    borderWidth: 1.5,
    borderColor: Colors.cardBorder,
    padding: 20,
    shadowColor: Colors.expeditionLime,
    shadowOffset: { width: 0, height: 6 },
    shadowOpacity: 0.2,
    shadowRadius: 12,
    elevation: 8,
    overflow: 'hidden',
  },
  interactiveSurface: {
    backgroundColor: '#132136',
    borderRadius: 16,
    borderWidth: 1,
    borderColor: 'rgba(56, 189, 248, 0.25)',
    padding: 14,
  },
  dangerSurface: {
    backgroundColor: Colors.redBg,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: Colors.redError,
    padding: 16,
  },
  pillSurface: {
    backgroundColor: Colors.expeditionLimeDark,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: Colors.expeditionLime,
    paddingHorizontal: 12,
    paddingVertical: 6,
  },
  skySurface: {
    backgroundColor: Colors.skyBlueBg,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: Colors.skyBlue,
    padding: 14,
  },
  amberSurface: {
    backgroundColor: Colors.amberBg,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: Colors.amberWarning,
    padding: 14,
  },
  pressed: {
    opacity: 0.88,
    transform: [{ scale: 0.985 }],
  },
});
