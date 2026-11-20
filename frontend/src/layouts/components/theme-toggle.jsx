import { useState } from 'react';
import Menu from '@mui/material/Menu';
import Tooltip from '@mui/material/Tooltip';
import MenuItem from '@mui/material/MenuItem';
import IconButton from '@mui/material/IconButton';

import { Iconify } from '../../components/iconify';
import { useThemeMode } from '../../theme/theme-provider';

export function ThemeToggle() {
  const { mode, setMode } = useThemeMode(); const [anchor, setAnchor] = useState(null);
  const icon = mode === 'dark' ? 'solar:moon-bold' : mode === 'light' ? 'solar:sun-2-bold' : 'solar:settings-bold';
  return <><Tooltip title={`Theme: ${mode}`}><IconButton aria-label={`Choose theme, current ${mode}`} onClick={(e) => setAnchor(e.currentTarget)}><Iconify icon={icon} /></IconButton></Tooltip><Menu anchorEl={anchor} open={!!anchor} onClose={() => setAnchor(null)}><MenuItem selected={mode === 'light'} onClick={() => { setMode('light'); setAnchor(null); }}>Light</MenuItem><MenuItem selected={mode === 'dark'} onClick={() => { setMode('dark'); setAnchor(null); }}>Dark</MenuItem><MenuItem selected={mode === 'system'} onClick={() => { setMode('system'); setAnchor(null); }}>System</MenuItem></Menu></>;
}
