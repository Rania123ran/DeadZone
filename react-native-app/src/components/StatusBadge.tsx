import React from 'react';
import { View, Text, StyleSheet } from 'react-native';

interface Props {
  label: string;
  containerColor?: string;
  contentColor?: string;
  size?: 'sm' | 'md';
}

export const StatusBadge: React.FC<Props> = ({
  label,
  containerColor = 'rgba(212, 246, 61, 0.15)',
  contentColor = '#D4F63D',
  size = 'md',
}) => {
  return (
    <View style={[styles.badge, { backgroundColor: containerColor }]}>
      <Text
        style={[
          styles.text,
          { color: contentColor, fontSize: size === 'sm' ? 10 : 11 },
        ]}
      >
        {label}
      </Text>
    </View>
  );
};

const styles = StyleSheet.create({
  badge: {
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 6,
    alignSelf: 'flex-start',
    borderWidth: 1,
    borderColor: 'rgba(255, 255, 255, 0.08)',
  },
  text: {
    fontWeight: '600',
  },
});
