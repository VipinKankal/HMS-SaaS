import { useState } from 'react';
import MoreVertIcon from '@mui/icons-material/MoreVert';
import { Box, Menu, MenuItem, IconButton } from '@mui/material';

const initialLabels = {
  doctor: 'Set Initial Fee',
  laboratory: 'Set Initial Price',
  radiology: 'Set Initial Price',
  ward: 'Set Initial Rate',
  room: 'Set Initial Rate',
  bed: 'Set Initial Rate',
  package: 'Set Initial Price',
};

export function PricingRowActions({
  item,
  data,
  module,
  canChange = true,
  onChangePrice,
  onViewHistory,
  onViewDetails,
}) {
  const [anchorEl, setAnchorEl] = useState(null);
  const open = Boolean(anchorEl);

  const itemId = item?.id;
  const todayStr = new Date().toLocaleDateString('en-CA');
  const current = (data?.versions || [])
    .filter(
      (version) =>
        itemId &&
        version.itemId === itemId &&
        !version.cancelledAt &&
        version.effectiveFrom <= todayStr
    )
    .sort(
      (a, b) =>
        b.effectiveFrom.localeCompare(a.effectiveFrom) || b.createdAt.localeCompare(a.createdAt)
    )[0];
  const hasPrice =
    module === 'doctor'
      ? Boolean(item?.current || item?.branchBaseVersionId || item?.centralBaseVersionId)
      : Boolean(current);

  const label = hasPrice
    ? module === 'doctor'
      ? 'Change Fee'
      : 'Change Price'
    : initialLabels[module] || 'Set Initial Price';

  const handleClose = () => setAnchorEl(null);

  return (
    <Box sx={{ display: 'flex', justifyContent: 'flex-end' }}>
      <IconButton
        size="small"
        disabled={!itemId}
        onClick={(event) => setAnchorEl(event.currentTarget)}
        aria-label="Actions"
      >
        <MoreVertIcon fontSize="small" />
      </IconButton>
      <Menu
        anchorEl={anchorEl}
        open={open}
        onClose={handleClose}
        PaperProps={{
          sx: { borderRadius: 2, p: 1, minWidth: 200 },
        }}
      >
        <MenuItem
          disabled={!canChange || !itemId}
          onClick={() => {
            handleClose();
            if (itemId) onChangePrice(item);
          }}
          sx={{ py: 1, fontSize: '0.9375rem', minWidth: 200 }}
        >
          {label}
        </MenuItem>
        <MenuItem
          onClick={() => {
            handleClose();
            if (itemId) onViewHistory(item);
          }}
          sx={{ py: 1, fontSize: '0.9375rem', minWidth: 200 }}
        >
          View History
        </MenuItem>
        <MenuItem
          onClick={() => {
            handleClose();
            if (itemId) onViewDetails(item);
          }}
          sx={{ py: 1, fontSize: '0.9375rem', minWidth: 200 }}
        >
          View Details
        </MenuItem>
      </Menu>
    </Box>
  );
}
