import { useState } from 'react';
import { Link } from 'react-router-dom';

import MoreVertIcon from '@mui/icons-material/MoreVert';
import { Menu, MenuItem, IconButton } from '@mui/material';

export function HmsRowActionsMenu({ actions }) {
  const [anchor, setAnchor] = useState(null);
  const allowed = actions.filter((action) => action.allowed !== false);
  return (
    <>
      <IconButton
        aria-label="Actions"
        disabled={!allowed.length}
        onClick={(event) => setAnchor(event.currentTarget)}
      >
        <MoreVertIcon fontSize="small" />
      </IconButton>
      <Menu anchorEl={anchor} open={Boolean(anchor)} onClose={() => setAnchor(null)}>
        {allowed.map((action) => (
          <MenuItem
            key={action.label}
            component={action.to ? Link : 'li'}
            to={action.to}
            disabled={action.disabled}
            onClick={() => {
              setAnchor(null);
              action.run?.();
            }}
          >
            {action.label}
          </MenuItem>
        ))}
      </Menu>
    </>
  );
}
