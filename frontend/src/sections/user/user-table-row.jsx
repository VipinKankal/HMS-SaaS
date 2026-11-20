import Box from '@mui/material/Box';
import Avatar from '@mui/material/Avatar';
import Popover from '@mui/material/Popover';
import { useState, useCallback } from 'react';
import TableRow from '@mui/material/TableRow';
import Checkbox from '@mui/material/Checkbox';
import MenuList from '@mui/material/MenuList';
import TableCell from '@mui/material/TableCell';
import IconButton from '@mui/material/IconButton';
import MoreVertIcon from '@mui/icons-material/MoreVert';
import MenuItem, { menuItemClasses } from '@mui/material/MenuItem';

import { Label } from '../../components/label';
import { Iconify } from '../../components/iconify';

function UserTableRow({ row, selected, onSelectRow, showAvatar = true, showVerified = true, showStatus = true, showCity = false, onView, onEdit, onContinueSetup, onRemove }) {
  const [openPopover, setOpenPopover] = useState(null);
  const handleOpenPopover = useCallback((event) => {
    setOpenPopover(event.currentTarget);
  }, []);
  const handleClosePopover = useCallback(() => {
    setOpenPopover(null);
  }, []);
  return (
    <>
      <TableRow hover tabIndex={-1} role="checkbox" selected={selected}>
        <TableCell padding="checkbox">
          <Checkbox disableRipple checked={selected} onChange={onSelectRow} />
        </TableCell>

        <TableCell component="th" scope="row">
          <Box
            sx={{
              gap: 2,
              display: 'flex',
              alignItems: 'center',
            }}
          >
            {showAvatar && <Avatar alt={row.name} src={row.avatarUrl} />}
            {row.name}
          </Box>
        </TableCell>

        <TableCell>{row.company}</TableCell>

        <TableCell>{row.role}</TableCell>

        {showCity && <TableCell>{row.city || '—'}</TableCell>}

        {showVerified && <TableCell align="center">
          {row.isVerified ? <Iconify width={22} icon="solar:check-circle-bold" sx={{ color: 'success.main' }} /> : '-'}
        </TableCell>}

        {showStatus && (
          <TableCell>
            <Label
              color={
                ((row.status === 'banned' || row.status === 'expired') && 'error') ||
                ((String(row.status).toLowerCase().includes('pending') || row.status === 'draft') && 'warning') ||
                'success'
              }
            >
              {row.status}
            </Label>
          </TableCell>
        )}

        <TableCell align="right">
          <IconButton onClick={handleOpenPopover}>
            <MoreVertIcon fontSize="small" />
          </IconButton>
        </TableCell>
      </TableRow>

      <Popover
        open={!!openPopover}
        anchorEl={openPopover}
        onClose={handleClosePopover}
        anchorOrigin={{ vertical: 'top', horizontal: 'left' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
      >
        <MenuList
          disablePadding
          sx={{
            p: 0.5,
            gap: 0.5,
            width: 140,
            display: 'flex',
            flexDirection: 'column',
            [`& .${menuItemClasses.root}`]: {
              px: 1,
              gap: 2,
              borderRadius: 0.75,
              [`&.${menuItemClasses.selected}`]: { bgcolor: 'action.selected' },
            },
          }}
        >
          {onView && <MenuItem onClick={() => { handleClosePopover(); onView(row); }}>
            <Iconify icon="solar:eye-bold" />
            View
          </MenuItem>}

          {onEdit && <MenuItem onClick={() => { handleClosePopover(); onEdit(row); }}>
            <Iconify icon="solar:pen-bold" />
            Edit
          </MenuItem>}

          {onContinueSetup && (
            <MenuItem
              onClick={() => {
                handleClosePopover();
                onContinueSetup();
              }}
            >
              <Iconify icon="solar:restart-bold" />
              Continue Setup
            </MenuItem>
          )}

          {onRemove && (
            <MenuItem onClick={() => { handleClosePopover(); onRemove(row); }} sx={{ color: 'error.main' }}>
              <Iconify icon="solar:trash-bin-trash-bold" />
              Remove
            </MenuItem>
          )}
        </MenuList>
      </Popover>
    </>
  );
}
export { UserTableRow };
