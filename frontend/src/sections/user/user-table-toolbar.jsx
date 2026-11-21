import Tooltip from '@mui/material/Tooltip';
import Toolbar from '@mui/material/Toolbar';
import Typography from '@mui/material/Typography';
import IconButton from '@mui/material/IconButton';

import { Iconify } from '../../components/iconify';

function UserTableToolbar({ numSelected, onDelete }) {
  if (!numSelected) return null;
  return (
    <Toolbar
      sx={{
        height: 96,
        display: 'flex',
        justifyContent: 'space-between',
        p: (theme) => theme.spacing(0, 1, 0, 3),
        ...(numSelected > 0 && {
          color: 'primary.main',
          bgcolor: 'primary.lighter',
        }),
      }}
    >
      <Typography component="div" variant="subtitle1">{numSelected} selected</Typography>

      <Tooltip title="Delete">
          <IconButton aria-label="Delete selected" onClick={onDelete} disabled={!onDelete}>
            <Iconify icon="solar:trash-bin-trash-bold" />
          </IconButton>
      </Tooltip>
    </Toolbar>
  );
}
export { UserTableToolbar };
