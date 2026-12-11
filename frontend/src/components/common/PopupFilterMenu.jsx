import './PopupFilterMenu.css';

import { useState } from 'react';
import Menu from '@mui/material/Menu';
import Button from '@mui/material/Button';
import MenuItem from '@mui/material/MenuItem';
import ExpandMoreIcon from '@mui/icons-material/ExpandMore';

export default function PopupFilterMenu({
  label,
  value,
  options,
  onChange,
  ariaLabel,
  className,
  menuClassName,
  buttonSx,
  startIcon,
  hideLabelPrefix = false,
  menuItemClassName,
  disabled = false,
}) {
  const [anchorEl, setAnchorEl] = useState(null);
  const selectedOption = options.find((option) => option.value === value);
  const selectedLabel = selectedOption?.label ?? value;

  return (
    <>
      <Button
        aria-label={ariaLabel || `${label}: ${selectedLabel}`}
        aria-haspopup="menu"
        aria-expanded={Boolean(anchorEl) || undefined}
        className={className}
        endIcon={<ExpandMoreIcon fontSize="small" />}
        onClick={(event) => setAnchorEl(event.currentTarget)}
        disabled={disabled}
        startIcon={startIcon}
        sx={{ textTransform: 'none', whiteSpace: 'nowrap', ...buttonSx }}
        variant="outlined"
      >
        {hideLabelPrefix ? selectedLabel : `${label}: ${selectedLabel}`}
      </Button>
      <Menu
        anchorEl={anchorEl}
        className={menuClassName}
        container={anchorEl?.closest('dialog') || undefined}
        open={Boolean(anchorEl)}
        onClose={() => setAnchorEl(null)}
        slotProps={{
          paper: {
            sx: {
              minWidth: anchorEl?.clientWidth,
              maxWidth: 'calc(100vw - 16px)',
              maxHeight: 'min(360px, calc(100vh - 32px))',
              overflowY: 'auto',
            },
          },
        }}
      >
        {options.map((option) => (
          <MenuItem
            key={option.value}
            className={menuItemClassName}
            selected={option.value === value}
            onClick={() => {
              onChange(option.value);
              setAnchorEl(null);
            }}
          >
            {option.label}
            {option.count !== undefined && (
              <span style={{ marginLeft: 16, opacity: 0.7 }}>{option.count}</span>
            )}
          </MenuItem>
        ))}
      </Menu>
    </>
  );
}
