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

import {
  planCatalog,
  capacityFields,
  facilityFields,
  branchRequestSchema,
} from '../../schemas/branchRequestSchema';

export function BranchRequestSummary({ values }) {
  const plan = planCatalog.find((item) => item.id === values.preferredPlan);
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
    ['Preferred Subscription Plan', plan?.name || 'Not selected'],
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
          Demo Mode: this request will be stored on this device only. Nothing is sent to
          SUPER_ADMIN.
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
export function BranchRequestStatus({ open, record, workflow, onClose }) {
  return (
    <Dialog
      open={open}
      onClose={onClose}
      fullWidth
      maxWidth="sm"
      aria-labelledby="branch-status-title"
    >
      <DialogTitle id="branch-status-title">Local Request Status</DialogTitle>
      <DialogContent>
        <Chip
          label={record.status}
          color={record.status === 'Submitted' ? 'info' : 'default'}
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
          Local demo state only. No server review, approval, payment verification or notification
          delivery has occurred.
        </Alert>
        {branchRequestSchema.safeParse(record.values).success && (
          <BranchRequestSummary values={record.values} />
        )}
        {workflow && <Box sx={{ mt: 3 }}>
          <Typography variant="h6">Request Workflow</Typography>
          {[
            ['SUPER_ADMIN Review', workflow.status], ['Site Visit', workflow.siteVisitStatus || 'Pending'],
            ['Inspection Report', workflow.inspectionReport?.status || 'Not submitted'], ['Inspection Approval', workflow.inspectionReport?.review?.status || 'Pending'],
            ['Plan Recommendation', workflow.inspectionReport?.recommendations?.at(-1)?.planId || 'Not published'], ['Owner Decision', workflow.inspectionReport?.ownerConfirmation?.response || 'Pending'],
            ['Authorization', workflow.authorization?.status || 'Pending'], ['Admin Invitation', workflow.adminInvitation?.status || 'Not ready'], ['First Admin Login', workflow.admin?.firstLoginAt ? 'Completed' : 'Pending'], ['Subscription Start', workflow.subscription?.status || 'Pending'],
          ].map(([label, value]) => <Typography key={label} variant="body2"><strong>{label}:</strong> {value}</Typography>)}
          <Typography variant="subtitle2" sx={{ mt: 2 }}>Timeline</Typography>
          {(workflow.timeline || []).slice(-8).reverse().map((event, index) => <Typography key={event.id || `${event.at}-${index}`} variant="caption" display="block">{event.at ? new Date(event.at).toLocaleString('en-IN') : ''} · {event.description || event.label || event.type}</Typography>)}
        </Box>}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
