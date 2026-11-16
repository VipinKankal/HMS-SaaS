import {
  Box,
  Chip,
  Alert,
  Dialog,
  Button,
  Typography,
  DialogTitle,
  DialogActions,
  DialogContent,
} from '@mui/material';

import { capacityFields, facilityFields, branchRequestSchema } from '../../schemas/branchRequestSchema';

export function BranchRequestSummary({ values }) {
  const rows = [
    ['Branch Name', values.branchName],
    ['Branch Type', values.branchType],
    ['Branch Category', values.branchCategory],
    ['Branch Email', values.branchEmail || 'Not provided'],
    ['Contact Number', values.contactNumber],
    ['Full Address', values.fullAddress],
    ['City', values.city],
    ['State', values.state],
    ['PIN Code', values.pinCode],
    ...Object.entries(capacityFields).map(([key, label]) => [
      label,
      values[key] === '' ? 'Not specified' : values[key],
    ]),
    ...Object.entries(facilityFields).map(([key, label]) => [label, values[key] ? 'Yes' : 'No']),
    ['Preferred Subscription Plan', values.preferredPlan || 'Not selected'],
  ];
  return (
    <Box component="dl" className="branch-request-summary">
      {rows.map(([label, value]) => (
        <Box key={label}>
          <Typography component="dt" variant="body2" color="text.secondary">
            {label}
          </Typography>
          <Typography component="dd" variant="body2">
            {value}
          </Typography>
        </Box>
      ))}
    </Box>
  );
}
export function BranchRequestConfirmation({ open, values, busy, onClose, onConfirm }) {
  return (
    <Dialog
      open={open}
      onClose={busy ? undefined : onClose}
      fullWidth
      maxWidth="sm"
      aria-labelledby="branch-confirm-title"
    >
      <DialogTitle id="branch-confirm-title">Submit branch request?</DialogTitle>
      <DialogContent>
        <Alert severity="info" sx={{ mb: 2 }}>
          This request will be sent to Super Admin for review.
        </Alert>
        <BranchRequestSummary values={values} />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={busy}>
          Keep Editing
        </Button>
        <Button variant="contained" disabled={busy} onClick={onConfirm}>
          {busy ? 'Submitting...' : 'Confirm Submit'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
export function BranchRequestStatus({ open, record, onClose }) {
  return (
    <Dialog
      open={open}
      onClose={onClose}
      fullWidth
      maxWidth="sm"
      aria-labelledby="branch-status-title"
    >
      <DialogTitle id="branch-status-title">Branch Request Status</DialogTitle>
      <DialogContent>
        <Chip
          label={record.status}
          color={record.status === 'DRAFT' ? 'default' : 'info'}
          sx={{ mb: 2 }}
        />
        <Typography variant="subtitle2" sx={{ overflowWrap: 'anywhere' }}>
          {record.id}
        </Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          Last updated:{' '}
          {record.updatedAt ? new Date(record.updatedAt).toLocaleString('en-IN') : 'Not saved yet'}
        </Typography>
        <Alert severity="info" sx={{ mb: 2 }}>
          The backend workflow controls review, approval, payment verification and activation.
        </Alert>
        {branchRequestSchema.safeParse(record.values).success && (
          <BranchRequestSummary values={record.values} />
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
