import { useState } from 'react';

import { Box, Chip, Paper, Button, Drawer, Typography, CircularProgress } from '@mui/material';

import { currency } from '../../schemas/ownerPricingSchema';
import { versionStatus } from '../../services/ownerWorkspaceService';

export function PricingHistoryDrawer({ open, onClose, item, data, loading = false, error = null }) {
  const itemId = item?.id;
  const [page, setPage] = useState(0);
  const pageSize = 5;

  const versions =
    open && itemId
      ? (data?.versions || [])
          .filter((version) => version.itemId === itemId)
          .sort(
            (a, b) =>
              b.effectiveFrom.localeCompare(a.effectiveFrom) ||
              b.createdAt.localeCompare(a.createdAt)
          )
      : [];

  const current = item?.doctorId
    ? item.current
    : open && itemId
      ? (data?.versions || [])
          .filter(
            (version) =>
              version.itemId === itemId &&
              !version.cancelledAt &&
              version.effectiveFrom <= new Date().toLocaleDateString('en-CA')
          )
          .sort(
            (a, b) =>
              b.effectiveFrom.localeCompare(a.effectiveFrom) ||
              b.createdAt.localeCompare(a.createdAt)
          )[0]
      : null;

  const totalPages = Math.max(1, Math.ceil(versions.length / pageSize));
  const paged = versions.slice(page * pageSize, (page + 1) * pageSize);

  return (
    <Drawer
      anchor="right"
      open={Boolean(open && itemId)}
      onClose={onClose}
      slotProps={{
        paper: {
          role: 'dialog',
          'aria-modal': true,
          'aria-labelledby': 'pricing-history-title',
          sx: { width: { xs: '100%', sm: 640 }, p: 0, display: 'flex', flexDirection: 'column' },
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
          <Typography id="pricing-history-title" variant="h6">
            Price Version History
          </Typography>
          <Button onClick={onClose}>Close</Button>
        </Box>
        <Box
          sx={{
            p: 3,
            flex: 1,
            overflowY: 'auto',
            borderBottom: '1px solid',
          }}
        >
          {loading && (
            <Box sx={{ display: 'flex', flexDirection: 'column', alignItems: 'center', py: 4 }}>
              <CircularProgress />
              <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
                Loading price versions…
              </Typography>
            </Box>
          )}
          {error && (
            <Box sx={{ display: 'flex', flexDirection: 'column', alignItems: 'center', py: 4 }}>
              <Typography color="error">Unable to load price history.</Typography>
              <Typography variant="caption" color="text.secondary" sx={{ mt: 1 }}>
                {error}
              </Typography>
            </Box>
          )}
          {!loading && !error && (!item || !data) && (
            <Typography variant="body2" color="text.secondary" sx={{ py: 4, textAlign: 'center' }}>
              Select a record to view its price version history.
            </Typography>
          )}
          {!loading && !error && item && data && versions.length === 0 && (
            <Typography variant="body2" color="text.secondary" sx={{ py: 4, textAlign: 'center' }}>
              No price versions recorded for this item.
            </Typography>
          )}
          {!loading && !error && item && data && versions.length > 0 && (
            <Box>
              <Box sx={{ mb: 2, pb: 2, borderBottom: '1px solid' }}>
                <Typography variant="subtitle2" sx={{ mb: 1 }}>
                  {item.name}
                </Typography>
                <Box sx={{ display: 'flex', gap: 2, flexWrap: 'wrap', mb: 2 }}>
                  <Typography variant="body2" color="text.secondary">
                    Branch: {item.branchName}
                  </Typography>
                  {item.code && (
                    <Typography variant="body2" color="text.secondary">
                      Code: {item.code}
                    </Typography>
                  )}
                </Box>
                <Box sx={{ display: 'flex', gap: 2, alignItems: 'baseline', mb: 2 }}>
                  {item.doctorId && <Typography variant="caption">Consultation Type: New consultation / Follow-up</Typography>}
                  <Typography variant="h5">
                    {current ? currency(current.cents) : 'Not Configured'}
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    Current Active Price
                  </Typography>
                </Box>
              </Box>
              {paged.map((version) => {
                const prev =
                  (data?.versions || [])
                    .filter(
                      (v) =>
                        v.itemId === itemId &&
                        !v.cancelledAt &&
                        v.effectiveFrom < version.effectiveFrom
                    )
                    .sort(
                      (a, b) =>
                        b.effectiveFrom.localeCompare(a.effectiveFrom) ||
                        b.createdAt.localeCompare(a.createdAt)
                    )[0] || null;
                const status = versionStatus(data, version);
                return (
                  <Box
                    key={version.id}
                    sx={{
                      pl: 2,
                      borderLeft: '3px solid',
                      borderColor: 'divider',
                      pb: 2,
                      mb: 2,
                      overflowWrap: 'anywhere',
                    }}
                  >
                    <Box
                      sx={{
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'baseline',
                        mb: 1,
                      }}
                    >
                      <Typography variant="subtitle2">
                        Version {version.versionNumber ?? version.id.replace('base-', 'Base ')}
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
                    <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 1, mb: 1 }}>
                      <Typography variant="body2" color="text.secondary">
                        Previous Price: {prev ? currency(prev.cents) : '—'}
                      </Typography>
                      <Typography variant="body2" color="text.secondary">
                        New Price: {currency(version.cents)}
                      </Typography>
                      <Typography variant="body2" color="text.secondary">
                        Effective From: {version.effectiveFrom}
                      </Typography>
                      <Typography variant="body2" color="text.secondary">
                        Effective Until: {version.effectiveFrom || '—'}
                      </Typography>
                    </Box>
                    <Box sx={{ mb: 1 }}>
                      <Typography variant="body2" color="text.secondary">
                        Version Status: <strong>{status}</strong>
                      </Typography>
                    </Box>
                    <Box sx={{ mb: 1 }}>
                      <Typography variant="body2" color="text.secondary">
                        Changed By: <strong>{version.actor || '—'}</strong>
                      </Typography>
                    </Box>
                    <Box sx={{ mb: 1 }}>
                      <Typography variant="body2" color="text.secondary">
                        Changed At:{' '}
                        <strong>
                          {new Date(version.createdAt).toLocaleString('en-IN', {
                            dateStyle: 'medium',
                            timeStyle: 'short',
                          })}
                        </strong>
                      </Typography>
                    </Box>
                    {version.reason && (
                      <Box sx={{ mb: 1 }}>
                        <Typography variant="body2" color="text.secondary">
                          Change Reason: <strong>{version.reason}</strong>
                        </Typography>
                      </Box>
                    )}
                  </Box>
                );
              })}
              {versions.length > pageSize && (
                <Box sx={{ mt: 2, display: 'flex', justifyContent: 'center', gap: 1 }}>
                  <Button
                    size="small"
                    disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Prev
                  </Button>
                  <Typography variant="caption" color="text.secondary">
                    Page {page + 1} of {totalPages}
                  </Typography>
                  <Button
                    size="small"
                    disabled={page >= totalPages - 1}
                    onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                  >
                    Next
                  </Button>
                </Box>
              )}
            </Box>
          )}
        </Box>
      </Paper>
    </Drawer>
  );
}
