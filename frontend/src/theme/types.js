import CssBaseline from '@mui/material/CssBaseline';
import { ThemeProvider as ThemeVarsProvider } from '@mui/material/styles';
import { createContext, useContext, useEffect, useMemo, useState } from 'react';

import { createTheme } from './create-theme';

const ThemeModeContext = createContext(null);
function ThemeProvider({ themeOverrides, children, ...other }) {
  const [mode, setMode] = useState(() => localStorage.getItem('hms-theme-mode') || 'system');
  const [systemDark, setSystemDark] = useState(() => window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false);
  useEffect(() => { localStorage.setItem('hms-theme-mode', mode); }, [mode]);
  useEffect(() => { const media = window.matchMedia?.('(prefers-color-scheme: dark)'); if (!media) return undefined; const update = () => setSystemDark(media.matches); media.addEventListener?.('change', update); return () => media.removeEventListener?.('change', update); }, []);
  const resolvedMode = mode === 'system' ? (systemDark ? 'dark' : 'light') : mode;
  const theme = createTheme({ themeOverrides: { ...themeOverrides, ...(resolvedMode === 'dark' ? { palette: { mode: 'dark', background: { default: '#141a21', paper: '#1d252d' }, text: { primary: '#f4f6f8', secondary: '#aeb9c4' }, divider: 'rgba(255,255,255,0.12)' } } : {}) } });
  return (
    <ThemeModeContext.Provider value={useMemo(() => ({ mode, resolvedMode, setMode }), [mode, resolvedMode])}>
    <ThemeVarsProvider disableTransitionOnChange theme={theme} {...other}>
      <CssBaseline />
      {children}
    </ThemeVarsProvider>
    </ThemeModeContext.Provider>
  );
}
function useThemeMode() { return useContext(ThemeModeContext); }
export { ThemeProvider, useThemeMode };
