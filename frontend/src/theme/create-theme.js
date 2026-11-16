import { createTheme as createMuiTheme } from '@mui/material/styles';

import { shadows } from './core/shadows';
import { palette } from './core/palette';
import { themeConfig } from './theme-config';
import { components } from './core/components';
import { typography } from './core/typography';
import { customShadows } from './core/custom-shadows';

const baseTheme = {
  colorSchemes: {
    light: {
      palette: palette.light,
      shadows: shadows.light,
      customShadows: customShadows.light,
    },
    dark: {
      palette: {
        ...palette.light,
        mode: 'dark',
        background: { default: '#141a21', paper: '#1d252d', neutral: '#26313b' },
        text: { primary: '#f4f6f8', secondary: '#aeb9c4', disabled: '#71808d' },
        divider: 'rgba(255,255,255,0.12)',
      },
      shadows: shadows.dark,
      customShadows: customShadows.dark,
    },
  },
  components,
  typography,
  shape: { borderRadius: 8 },
  cssVariables: themeConfig.cssVariables,
};
function createTheme({ themeOverrides = {} } = {}) {
  const theme = createMuiTheme(baseTheme, themeOverrides);
  return theme;
}
export { baseTheme, createTheme };
