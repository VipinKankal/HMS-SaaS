import { Box, Chip, Paper, Button, Drawer, Typography } from '@mui/material';

import { currency } from '../../schemas/ownerPricingSchema';
import { versionStatus, currentVersion } from '../../services/ownerWorkspaceService';

export function PricingDetailsDrawer({ open, onClose, item, data }) {
  const itemId = item?.id;
  const todayStr = new Date().toLocaleDateString('en-CA');
  const current = open && itemId && data ? currentVersion(data, itemId, todayStr) : null;

  const allVersions =
    open && itemId
      ? (data?.versions || [])
          .filter((version) => version.itemId === itemId)
          .sort(
            (a, b) =>
              b.effectiveFrom.localeCompare(a.effectiveFrom) ||
              (b.createdAt ?? '').localeCompare(a.createdAt ?? '')
          )
      : [];

  const scheduled = allVersions.find(
    (version) => !version.cancelledAt && (version.backendStatus ? version.backendStatus === 'Scheduled' : version.effectiveFrom > todayStr)
  );

  const status = item?.pricingStatus ?? (current ? versionStatus(data, current) : 'Not Configured');

  return (
    <Drawer
      anchor="right"
      open={Boolean(open && itemId)}
      onClose={onClose}
      slotProps={{
        paper: {
          role: 'dialog',
          'aria-modal': true,
          'aria-labelledby': 'pricing-details-title',
          sx: { width: { xs: '100%', sm: 600 }, p: 0, display: 'flex', flexDirection: 'column' },
        },
      }}
    >
      <Paper sx={{ flex: 1, display: 'flex', flexDirection: 'column', overflow: 'hidden' }}>
        <Box
          sx={{
            p: 3,
            borderBottom: '1px solid',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
          }}
        >
          <Typography id="pricing-details-title" variant="h6">
            Pricing Details
          </Typography>
          <Button onClick={onClose}>Close</Button>
        </Box>
        <Box sx={{ p: 3, flex: 1, overflowY: 'auto' }}>
          {!item && (
            <Typography variant="body2" color="text.secondary" sx={{ py: 4, textAlign: 'center' }}>
              Select a record to view its pricing details.
            </Typography>
          )}
          {item && (
            <Box>
              <Typography variant="subtitle2" sx={{ mb: 1 }}>
                {item.name}
              </Typography>
              <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap', mb: 3 }}>
                <Typography variant="body2" color="text.secondary">
                  Branch: {item.branchName}
                </Typography>
                {item.code && (
                  <Typography variant="body2" color="text.secondary">
                    Code: {item.code}
                  </Typography>
                )}
                <Typography variant="body2" color="text.secondary">
                  {item.doctorId ? 'Account status' : 'Status'}:{' '}
                  <strong>
                    {item.accountStatus ??
                      item.status ??
                      (item.doctorId ? 'Not provided' : 'ACTIVE')}
                  </strong>
                </Typography>
              </Box>
              <Box sx={{ mb: 3 }}>
                <Typography variant="body2" color="text.secondary">
                  Current Price
                </Typography>
                <Box sx={{ display: 'flex', alignItems: 'baseline', gap: 1, mb: 1 }}>
                  <Typography variant="h5">
                    {current ? currency(current.cents) : 'Not Configured'}
                  </Typography>
                  <Chip
                    label={status}
                    size="small"
                    color={
                      status === 'Active'
                        ? 'success'
                        : status === 'Scheduled'
                          ? 'warning'
                          : status === 'Cancelled'
                            ? 'error'
                            : 'default'
                    }
                  />
                </Box>
                {current && (
                  <Typography variant="caption" color="text.secondary">
                    Effective From: {current.effectiveFrom}
                  </Typography>
                )}
              </Box>
              {scheduled && (
                <Box sx={{ mb: 3 }}>
                  <Typography variant="body2" color="text.secondary">
                    Next Scheduled Price
                  </Typography>
                  <Box sx={{ display: 'flex', alignItems: 'baseline', gap: 1, mb: 1 }}>
                    <Typography variant="h5" color="warning.main">
                      {currency(scheduled.cents)}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      Effective From: {scheduled.effectiveFrom}
                    </Typography>
                  </Box>
                </Box>
              )}
              <Box sx={{ mb: 3 }}>
                <Typography variant="body2" color="text.secondary">
                  Pricing Configuration
                </Typography>
                {item.code && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Item Code: <strong>{item.code}</strong>
                    </Typography>
                  </Box>
                )}
                {item.category && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Category: <strong>{item.category}</strong>
                    </Typography>
                  </Box>
                )}
                {item.modality && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Modality: <strong>{item.modality}</strong>
                    </Typography>
                  </Box>
                )}
                {item.wardCategory && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Ward Category: <strong>{item.wardCategory}</strong>
                    </Typography>
                  </Box>
                )}
                {item.bedType && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Bed Type: <strong>{item.bedType}</strong>
                    </Typography>
                  </Box>
                )}
                {item.coverage && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Coverage: <strong>{item.coverage}</strong>
                    </Typography>
                  </Box>
                )}
                {item.duration && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Duration: <strong>{item.duration}</strong>
                    </Typography>
                  </Box>
                )}
                {item.followUpFee !== undefined && (
                  <Box sx={{ mb: 1 }}>
                    <Typography variant="body2" color="text.secondary">
                      Follow-up Fee: <strong>{currency(item.followUpFee)}</strong>
                    </Typography>
                  </Box>
                )}
              </Box>
              <Typography variant="caption" color="text.secondary" sx={{ mt: 3 }}>
                Read-only view. Use the Actions menu to change price or view version history.
              </Typography>
            </Box>
          )}
        </Box>
      </Paper>
    </Drawer>
  );
}
