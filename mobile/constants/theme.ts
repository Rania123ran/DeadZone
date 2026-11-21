export const palette = {
  navy: '#0B1220',
  blue: '#3B82F6',
  emerald: '#10B981',
  light: '#F8FAFC',
  white: '#FFFFFF',
  ink: '#111827',
  slate: '#64748B',
  amber: '#F59E0B',
  red: '#EF4444',
};

export const spacing = { xs: 4, sm: 8, md: 12, lg: 16, xl: 24, xxl: 32, section: 40 };
export const radius = { control: 12, card: 20, pill: 999 };

export const typography = {
  page: { fontSize: 34, lineHeight: 42, fontWeight: '700' },
  section: { fontSize: 20, lineHeight: 28, fontWeight: '700' },
  card: { fontSize: 17, lineHeight: 24, fontWeight: '700' },
  body: { fontSize: 16, lineHeight: 24 },
  label: { fontSize: 14, lineHeight: 20, fontWeight: '600' },
  badge: { fontSize: 12, lineHeight: 16, fontWeight: '600' },
  tab: { fontSize: 11, lineHeight: 14, fontWeight: '600' },
} as const;

const light = {
  background: palette.light,
  surface: palette.white,
  surfaceSubtle: '#EEF2F7',
  text: palette.ink,
  secondaryText: '#526176',
  border: '#DCE4EE',
  icon: palette.slate,
  primary: palette.blue,
  action: '#1D4ED8',
  onAction: palette.white,
  selected: '#DBEAFE',
  hero: palette.navy,
  heroBorder: '#223249',
  onHero: palette.white,
  onHeroSecondary: '#C5D3E5',
  heroAccent: palette.emerald,
  statuses: {
    neutral: { background: '#EEF2F7', text: '#435268', indicator: palette.slate },
    success: { background: '#D1FAE5', text: '#065F46', indicator: '#047857' },
    warning: { background: '#FEF3C7', text: '#78350F', indicator: '#B45309' },
    error: { background: '#FEE2E2', text: '#991B1B', indicator: '#B91C1C' },
  },
};

const dark: typeof light = {
  ...light,
  background: palette.navy,
  surface: '#131E30',
  surfaceSubtle: '#1C2A40',
  text: palette.light,
  secondaryText: '#AAB9CF',
  border: '#2A3A51',
  icon: '#AAB9CF',
  action: '#93C5FD',
  onAction: palette.navy,
  selected: '#203958',
  hero: '#14243A',
  heroBorder: '#2A4260',
  statuses: {
    neutral: { background: '#253449', text: '#D0DCEE', indicator: '#AAB9CF' },
    success: { background: '#12382F', text: '#A7F3D0', indicator: palette.emerald },
    warning: { background: '#3B2C16', text: '#FDE68A', indicator: palette.amber },
    error: { background: '#46232A', text: '#FECACA', indicator: palette.red },
  },
};

export const themes = { light, dark };
export type StatusTone = keyof typeof light.statuses;
