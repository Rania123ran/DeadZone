import { createContext, useContext, useState, type PropsWithChildren } from 'react';
import { useColorScheme } from 'react-native';
import { themes } from '../constants/theme';

export type Appearance = 'system' | 'light' | 'dark';

interface AppTheme {
  appearance: Appearance;
  setAppearance: (appearance: Appearance) => void;
  scheme: 'light' | 'dark';
  colors: (typeof themes)['light'];
}

const AppThemeContext = createContext<AppTheme | null>(null);

export function AppThemeProvider({ children }: PropsWithChildren) {
  const deviceScheme = useColorScheme();
  const [appearance, setAppearance] = useState<Appearance>('system');
  const scheme = appearance === 'system' ? (deviceScheme ?? 'light') : appearance;

  return (
    <AppThemeContext.Provider value={{ appearance, setAppearance, scheme, colors: themes[scheme] }}>
      {children}
    </AppThemeContext.Provider>
  );
}

export function useAppTheme() {
  const theme = useContext(AppThemeContext);
  if (!theme) throw new Error('useAppTheme must be used within AppThemeProvider');
  return theme;
}
