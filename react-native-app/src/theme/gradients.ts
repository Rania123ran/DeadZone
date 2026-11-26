import { Colors } from './colors';

export const GutterTheme = {
  obsidianDark: Colors.navy900,
  obsidianMid: Colors.navy800,
  obsidianLight: Colors.navy700,

  cardBg: Colors.cardBg,
  cardBgHover: '#16253C',
  cardBorder: Colors.cardBorder,
  cardBorderAccent: Colors.cardBorderSubtle,

  lime: Colors.expeditionLime,
  limeDark: Colors.expeditionLimeDark,
  limeGlow: Colors.expeditionLimeMuted,

  emerald: Colors.emeraldGreen,
  emeraldBg: Colors.emeraldBg,

  amber: Colors.amberWarning,
  amberBg: Colors.amberBg,

  terracotta: Colors.redError,
  terracottaBg: Colors.redBg,

  sky: Colors.skyBlue,
  skyBg: Colors.skyBlueBg,

  violet: Colors.violetPlum,
  violetBg: Colors.violetBg,

  textLight: Colors.lightText,
  textMuted: Colors.slateText,
  textDark: Colors.darkText,

  userBubble: Colors.userBubble,
  userBubbleText: Colors.userBubbleText,
  aiBubble: Colors.aiBubble,
  aiBubbleBorder: Colors.aiBubbleBorder,

  // Aliases for component compatibility
  emeraldTeal: Colors.expeditionLime,
  emeraldTealDark: Colors.expeditionLimeDark,
  emeraldTealGlow: Colors.expeditionLimeMuted,
  copperGlow: Colors.amberWarning,
  copperBg: Colors.amberBg,
} as const;
