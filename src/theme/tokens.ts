import { StyleSheet } from 'react-native';
import { Colors } from './colors';

export const Space = { xs: 4, sm: 8, md: 12, lg: 16, xl: 24, xxl: 32 } as const;
export const Radius = { sm: 8, md: 12, lg: 16 } as const;
export const IconSize = { sm: 16, md: 20, lg: 24 } as const;
export const Motion = { quick: 150, standard: 220 } as const;
export const Elevation = { flat: 0, sheet: 3 } as const;
export const Type = StyleSheet.create({
  display: { color: Colors.lightText, fontSize: 29, lineHeight: 35, fontWeight: '700', letterSpacing: -0.7 },
  title: { color: Colors.lightText, fontSize: 21, lineHeight: 27, fontWeight: '700', letterSpacing: -0.3 },
  label: { color: Colors.lightText, fontSize: 15, lineHeight: 21, fontWeight: '600' },
  body: { color: Colors.slateText, fontSize: 14, lineHeight: 21 },
  caption: { color: Colors.slateText, fontSize: 12, lineHeight: 17 },
});
