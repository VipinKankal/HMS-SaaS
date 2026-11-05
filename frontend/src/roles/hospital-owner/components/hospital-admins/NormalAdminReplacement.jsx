import { useState } from 'react';
import toast from 'react-hot-toast';

import {
  Box,
  Alert,
  Stack,
  Button,
  Dialog,
  Checkbox,
  TextField,
  Typography,
  DialogTitle,
  DialogContent,
  DialogActions,
  FormControlLabel,
} from '@mui/material';

import { demoUuid } from 'src/utils/demo-uuid';

import { readOnboardingSession } from 'src/roles/super-admin/services/onboardingDemoSession';
import {
  getAdminReplacement,
  startAdminReplacement,
  completeAdminHandover,
  cancelAdminReplacement,
  replacementEligibility,
} from 'src/roles/super-admin/services/adminReplacementDemoService';

const terminal = ['HANDOVER_COMPLETED', 'CANCELLED', 'EXPIRED'];
const emptyForm = {
  reason: '',
  reasonDetails: '',
  name: '',
  email: '',
  mobile: '',
  confirmed: false,
  phrase: '',
};

export function NormalAdminReplacement({ hospital, branch, context }) {
  const [mode, setMode] = useState(null);
  const [form, setForm] = useState(emptyForm);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [snapshot, setSnapshot] = useState(null);
  const replacements = (branch.replacements || []).map((item) => {
    try {
      return getAdminReplacement({ hospitalId: hospital.id, organizationId: hospital.organizationId, branchId: branch.branchId, replacementId: item.id, invitationId: item.invitationId });
    } catch (failure) {
      return { ...item, status: 'RECOVERY_REQUIRED', recoveryReason: failure.message };
    }
  });
  const pending = replacements.find((item) => !terminal.includes(item.status));
  const eligibility = replacementEligibility(context, branch.branchId);
  const latest = pending || replacements.at(-1);
  const failed =
    pending?.attemptHistory?.at(-1)?.status === 'FAILED' ||
    pending?.attemptHistory?.at(-1)?.outcome === 'FAILED';
  const retry =
    failed || pending?.attemptHistory?.some((attempt) => attempt.error || attempt.failureReason);
  const open = (nextMode) => {
    setError('');
    setForm(emptyForm);
    setSnapshot({
      replacement: pending,
      version: pending?.version,
      attemptId: demoUuid(),
    });
    setMode(nextMode);
  };
  const field = (name) => ({
    value: form[name],
    onChange: (event) => setForm({ ...form, [name]: event.target.value }),
  });
  const submit = () => {
    if (busy) return;
    setBusy(true);
    try {
      const freshContext = readOnboardingSession('HOSPITAL_OWNER');
      if (freshContext?.hospitalId !== hospital.id)
        throw new Error('Owner session changed. Close this dialog and sign in again.');
      if (mode === 'start') startAdminReplacement(freshContext, branch.branchId, form);
      else if (mode === 'cancel')
        cancelAdminReplacement(freshContext, branch.branchId, snapshot.replacement.replacementId, {
          expectedVersion: snapshot.version,
          reason: form.reason,
          details: form.reasonDetails,
          confirmed: form.confirmed,
          phrase: form.phrase,
        });
      else {
        const failureMode =
          import.meta.env.MODE === 'test'
            ? sessionStorage.getItem('hms-e2e-handover-failure')
            : null;
        if (failureMode) sessionStorage.removeItem('hms-e2e-handover-failure');
        const outcome = completeAdminHandover(
          freshContext,
          branch.branchId,
          snapshot.replacement.replacementId,
          {
            expectedVersion: snapshot.version,
            confirmed: form.confirmed,
            phrase: form.phrase,
            attemptId: snapshot.attemptId,
          },
          localStorage,
          { failureMode }
        );
        if (outcome.status !== 'HANDOVER_COMPLETED') {
          toast.error(
            outcome.attemptHistory.at(-1)?.failureReason || 'Handover requires manual review.'
          );
          setMode(null);
          return;
        }
      }
      toast.success(
        mode === 'start'
          ? 'Normal replacement invitation created locally.'
          : mode === 'cancel'
            ? 'Replacement cancelled.'
            : 'Handover completed. Subscription unchanged.'
      );
      setMode(null);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  };
  const startValid =
    form.reason.trim() &&
    form.reasonDetails.trim().length >= 10 &&
    form.reasonDetails.trim().length <= 1000 &&
    form.name.trim().length >= 2 &&
    form.name.trim().length <= 100 &&
    /^\S+@\S+\.\S+$/.test(form.email.trim());
  const phrase = mode === 'cancel' ? 'CANCEL' : mode === 'retry' ? 'RETRY' : 'CONFIRM';
  const valid =
    form.confirmed &&
    (mode === 'start'
      ? startValid
      : form.phrase === phrase &&
        (mode !== 'cancel' || (form.reason.trim() && form.reasonDetails.trim().length >= 10)));
  return (
    <Box sx={{ mt: 1 }}>
      {eligibility.eligible && (
        <Button variant="outlined" onClick={() => open('start')}>
          Replace Admin
        </Button>
      )}
      {!eligibility.eligible && !pending && (
        <Typography variant="caption" color="text.secondary">
          {eligibility.reason}
        </Typography>
      )}
      {latest && (
        <Stack spacing={1} sx={{ mt: 1 }}>
          <Typography variant="subtitle2">Normal Replacement · {latest.status}</Typography>
          <Typography variant="body2">
            Incoming Admin: {latest.incomingAdmin?.name || latest.invitation?.name} ·{' '}
            {latest.incomingAdmin?.email || latest.invitation?.email}
          </Typography>
          <Typography variant="caption">
            Invitation: {latest.invitation?.status} · Account:{' '}
            {latest.incomingAdmin?.status || 'NOT_CREATED'}
          </Typography>
          {pending?.invitation?.status === 'PENDING' && (
            <Button
              onClick={() =>
                navigator.clipboard?.writeText(
                  `${window.location.origin}/demo-admin-setup?hospitalId=${hospital.id}&organizationId=${hospital.organizationId}&branchId=${branch.branchId}&replacementId=${pending.replacementId}&invitationId=${pending.invitation.id}`
                )
              }
            >
              Copy Demo Invitation Link
            </Button>
          )}
          {pending?.status === 'READY_FOR_HANDOVER' && (
            <Button variant="outlined" onClick={() => open(retry ? 'retry' : 'review')}>
              {retry ? 'Retry Handover' : 'Review Handover'}
            </Button>
          )}
          {pending &&
            ['INVITATION_PENDING', 'REPLACEMENT_REQUESTED', 'READY_FOR_HANDOVER'].includes(
              pending.status
            ) && (
              <Button color="error" onClick={() => open('cancel')}>
                Cancel Replacement
              </Button>
            )}
          {pending?.status === 'RECOVERY_REQUIRED' && (
            <Alert severity="error">
              Handover outcome requires manual reconciliation. Contact the authorized support team
              before retrying or cancelling. {pending.recoveryReason}
            </Alert>
          )}
          {!!latest.attemptHistory?.length && (
            <Typography variant="body2">
              Last attempt:{' '}
              {latest.attemptHistory.at(-1).status || latest.attemptHistory.at(-1).outcome}{' '}
              {latest.attemptHistory.at(-1).error || latest.attemptHistory.at(-1).failureReason}
            </Typography>
          )}
          <Button onClick={() => open('history')}>Replacement History</Button>
        </Stack>
      )}
      <Dialog
        open={!!mode}
        onClose={() => !busy && setMode(null)}
        fullWidth
        maxWidth="sm"
        aria-labelledby="replacement-dialog-title"
      >
        <DialogTitle id="replacement-dialog-title">
          {mode === 'start'
            ? 'Replace Admin'
            : mode === 'cancel'
              ? 'Cancel Replacement'
              : mode === 'history'
                ? 'Replacement History'
                : mode === 'retry'
                  ? 'Retry Handover'
                  : 'Review Handover'}
        </DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {error && <Alert severity="error">{error}</Alert>}
            <TextField
              label="Hospital Name"
              value={hospital.hospitalName}
              slotProps={{ input: { readOnly: true } }}
            />
            <TextField
              label="Branch Name"
              value={branch.name}
              slotProps={{ input: { readOnly: true } }}
            />
            {mode === 'history' ? (
              replacements.map((replacement) => (
                <Box key={replacement.replacementId}>
                  <Typography variant="subtitle2">
                    {replacement.status} · {replacement.reason}
                  </Typography>
                  {(replacement.auditHistory || []).map((event) => (
                    <Typography key={event.id} variant="body2">
                      {event.at || event.timestamp} · {event.type || event.eventType} ·{' '}
                      {event.actorId || event.actor}
                    </Typography>
                  ))}
                </Box>
              ))
            ) : (
              <>
                <TextField
                  label="Current Admin Name"
                  value={branch.admin?.name || ''}
                  slotProps={{ input: { readOnly: true } }}
                />
                <TextField
                  label="Current Admin Email"
                  value={branch.admin?.email || ''}
                  slotProps={{ input: { readOnly: true } }}
                />
                {mode === 'start' ? (
                  <>
                    <TextField
                      label="Replacement Type"
                      value="Normal"
                      slotProps={{ input: { readOnly: true } }}
                    />
                    <TextField required label="Replacement Reason" {...field('reason')} />
                    <TextField
                      required
                      multiline
                      minRows={3}
                      label="Reason Details"
                      {...field('reasonDetails')}
                      helperText={`${form.reasonDetails.length}/1000 · Minimum 10 characters`}
                      slotProps={{ htmlInput: { maxLength: 1000 } }}
                    />
                    <TextField
                      required
                      label="Incoming Admin Full Name"
                      {...field('name')}
                      slotProps={{ htmlInput: { maxLength: 100 } }}
                    />
                    <TextField
                      required
                      type="email"
                      label="Incoming Admin Email"
                      {...field('email')}
                    />
                    <TextField label="Incoming Admin Mobile" {...field('mobile')} />
                  </>
                ) : mode === 'cancel' ? (
                  <>
                    <TextField required label="Cancellation Reason" {...field('reason')} />
                    <TextField
                      required
                      multiline
                      minRows={3}
                      label="Cancellation Details"
                      {...field('reasonDetails')}
                      helperText="Minimum 10 characters"
                    />
                    <Alert severity="info">
                      The outgoing Admin stays active. Any created incoming account is retained
                      without branch eligibility.
                    </Alert>
                  </>
                ) : (
                  <>
                    <Typography>
                      Incoming READY Admin: {snapshot?.replacement?.incomingAdmin?.name} ·{' '}
                      {snapshot?.replacement?.incomingAdmin?.email}
                    </Typography>
                    <Typography>
                      Reason: {snapshot?.replacement?.reason} ·{' '}
                      {snapshot?.replacement?.reasonDetails}
                    </Typography>
                    <Typography>
                      Invitation: {snapshot?.replacement?.invitation?.status} · Account:{' '}
                      {snapshot?.replacement?.incomingAdmin?.status}
                    </Typography>
                    <Typography>
                      Subscription: {branch.plan} · {branch.subscription?.status} · Original start:{' '}
                      {branch.subscription?.startedAt || 'Not started'}
                    </Typography>
                    <Alert severity="warning">
                      Complete Handover removes the outgoing Admin’s access to this branch and
                      activates the incoming Admin’s assignment. The existing subscription stays
                      unchanged.
                    </Alert>
                    {mode === 'retry' && (
                      <Alert severity="info">
                        Review the previous failed attempt and confirm both Admin identities and the
                        unchanged subscription before manually retrying.
                      </Alert>
                    )}
                  </>
                )}
                <FormControlLabel
                  control={
                    <Checkbox
                      checked={form.confirmed}
                      onChange={(event) => setForm({ ...form, confirmed: event.target.checked })}
                    />
                  }
                  label={
                    mode === 'start'
                      ? 'I confirm this Normal Replacement and the incoming Admin details.'
                      : 'I confirm the Admin identities, branch and unchanged subscription.'
                  }
                />
                {mode !== 'start' && (
                  <TextField
                    required
                    label="Confirmation phrase"
                    {...field('phrase')}
                    helperText={`Type ${phrase} to continue`}
                  />
                )}
              </>
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button disabled={busy} onClick={() => setMode(null)}>
            {mode === 'history' ? 'Close' : 'Cancel'}
          </Button>
          {mode !== 'history' && (
            <Button variant="contained" disabled={busy || !valid} onClick={submit}>
              {mode === 'start'
                ? 'Start Replacement'
                : mode === 'cancel'
                  ? 'Confirm Cancellation'
                  : mode === 'retry'
                    ? 'Retry Handover'
                    : 'Complete Handover'}
            </Button>
          )}
        </DialogActions>
      </Dialog>
    </Box>
  );
}
