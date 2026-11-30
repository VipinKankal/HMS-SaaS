import { useEffect } from 'react';
import CssBaseline from '@mui/material/CssBaseline';
import { ThemeProvider as ThemeVarsProvider } from '@mui/material/styles';

import { createTheme } from './create-theme';

function ThemeProvider({ themeOverrides, children, ...other }) {
  useEffect(() => {
    localStorage.removeItem('hms-theme-mode');
    document.documentElement.setAttribute('data-color-scheme', 'light');
    document.documentElement.style.colorScheme = 'light';
  }, []);
  const theme = createTheme({ themeOverrides });
  return (
    <ThemeVarsProvider disableTransitionOnChange theme={theme} {...other}>
      <CssBaseline />
      {children}
    </ThemeVarsProvider>
  );
}
export { ThemeProvider };
