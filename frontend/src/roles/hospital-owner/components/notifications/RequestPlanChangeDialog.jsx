import { useState, useEffect } from 'react';

import {
  Box,
  Card,
  Radio,
  Button,
  Dialog,
  Checkbox,
  MenuItem,
  TextField,
  Typography,
  RadioGroup,
  DialogTitle,
  DialogActions,
  DialogContent,
  FormControlLabel,
} from '@mui/material';

const changeTypes = [
  'Different Subscription Plan',
  'Capacity / Usage Limit Change',
  'Subscription Pricing Review',
  'Included Features Change',
  'Other Changes',
];
const plans = ['Basic', 'Professional', 'Enterprise'];

export function RequestPlanChangeDialog({ open, notification, onClose, onSubmit }) {
  const details = notification?.metadata;
  const [changeType, setChangeType] = useState('');
  const [preferredPlan, setPreferredPlan] = useState('');
  const [reason, setReason] = useState('');
  const [confirmed, setConfirmed] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  useEffect(() => {
    if (!open) return;
    setChangeType('');
    setPreferredPlan('');
    setReason('');
    setConfirmed(false);
  }, [open, notification?.id]);
  const reasonError = reason.trim().length > 0 && reason.trim().length < 15;
  const valid =
    changeType &&
    reason.trim().length >= 15 &&
    reason.length <= 1000 &&
    confirmed &&
    (changeType !== 'Different Subscription Plan' || preferredPlan);
  const submit = () => {
    if (!valid || submitting) return;
    setSubmitting(true);
    onSubmit({ changeType, preferredPlan: preferredPlan || null, reason: reason.trim(), recommendationId: details?.recommendationId });
    setSubmitting(false);
  };
  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>Request Plan Change</DialogTitle>
      <DialogContent sx={{ display: 'grid', gap: 3, pt: 2 }}>
        <Typography color="text.secondary">
          Tell us what you would like to change in the recommended subscription.
        </Typography>
        <Card variant="outlined" sx={{ p: 2 }}>
          <Typography variant="h6" sx={{ mb: 1.5 }}>Recommended Plan Details</Typography>
          {[
            ['Hospital Name', details?.hospital],
            ['Branch Name', details?.branch],
            ['Recommended Plan', details?.recommendedPlan],
            ['Plan Price', details?.planPrice],
            ['Billing Cycle', details?.billingCycle],
            ['Capacity / Visit Limit', details?.visitLimit],
            ['Recommended By', details?.recommendedBy],
          ].map(([label, value]) => (
            <Box key={label} sx={{ display: 'grid', gridTemplateColumns: '190px 1fr', gap: 1, py: 0.5 }}>
              <Typography color="text.secondary" variant="body2">{label}</Typography>
              <Typography variant="body2">{value || 'Not available'}</Typography>
            </Box>
          ))}
        </Card>
        <Box>
          <Typography variant="subtitle1">Change Type</Typography>
          <RadioGroup value={changeType} onChange={(event) => setChangeType(event.target.value)}>
            {changeTypes.map((type) => <FormControlLabel key={type} value={type} control={<Radio />} label={type} />)}
          </RadioGroup>
        </Box>
        {changeType === 'Different Subscription Plan' && (
          <TextField select fullWidth label="Preferred Plan" value={preferredPlan} onChange={(event) => setPreferredPlan(event.target.value)}>
            {plans.filter((plan) => plan !== details?.recommendedPlan).map((plan) => <MenuItem key={plan} value={plan}>{plan}</MenuItem>)}
          </TextField>
        )}
        <TextField
          required
          fullWidth
          multiline
          minRows={4}
          label="Change Reason"
          value={reason}
          onChange={(event) => setReason(event.target.value.slice(0, 1000))}
          error={reasonError}
          helperText={reasonError ? 'Enter at least 15 characters.' : `${reason.length}/1000`}
        />
        <FormControlLabel
          control={<Checkbox checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />}
          label="I understand that this change request will be reviewed by SUPER_ADMIN and will not activate my subscription."
        />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!valid || submitting} onClick={submit}>Submit Change Request</Button>
      </DialogActions>
    </Dialog>
  );
}
