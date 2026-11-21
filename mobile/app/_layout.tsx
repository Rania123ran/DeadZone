import { DarkTheme, DefaultTheme, Stack, ThemeProvider } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { AppThemeProvider, useAppTheme } from '../hooks/useAppTheme';
import { TripsProvider } from '../hooks/useTrips';
import { PendingQuestionsProvider } from '../hooks/usePendingQuestions';
import { EmergencyContactsProvider } from '../hooks/useEmergencyContacts';

export const unstable_settings = { anchor: '(tabs)' };

function ThemedRoutes() {
  const { colors, scheme } = useAppTheme();
  const base = scheme === 'dark' ? DarkTheme : DefaultTheme;
  const navigationTheme = {
    ...base,
    colors: {
      primary: colors.action,
      background: colors.background,
      card: colors.surface,
      text: colors.text,
      border: colors.border,
      notification: colors.statuses.error.indicator,
    },
  };

  return (
    <ThemeProvider value={navigationTheme}>
      <StatusBar style={scheme === 'dark' ? 'light' : 'dark'} />
      <Stack screenOptions={{ headerShown: false }} />
    </ThemeProvider>
  );
}

export default function RootLayout() {
  return (
    <AppThemeProvider>
      <TripsProvider>
        <PendingQuestionsProvider>
          <EmergencyContactsProvider>
            <ThemedRoutes />
          </EmergencyContactsProvider>
        </PendingQuestionsProvider>
      </TripsProvider>
    </AppThemeProvider>
  );
}
