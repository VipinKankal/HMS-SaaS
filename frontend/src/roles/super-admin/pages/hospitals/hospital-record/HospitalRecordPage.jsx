import { LockKeyhole } from 'lucide-react';
import { apiFetch } from 'src/services/apiClient';
import { useState, useEffect, useCallback } from 'react';
import { DashboardContent } from 'src/layouts/dashboard';
import {
  Box,
  Card,
  Chip,
  Alert,
  Stack,
  Button,
  Dialog,
  Typography,
  DialogTitle,
  DialogActions,
  DialogContent,
  CircularProgress,
} from '@mui/material';

import { BranchRegistrationSuccessPage } from '../../branches/BranchRegistrationSuccessPage';

function invitationStatusLabel(status) {
  return ({
    ACCEPTED: 'Accepted',
    EXPIRED: 'Expired',
    PENDING: 'Pending',
    REVOKED: 'Revoked',
  })[status] || status || 'Not invited';
}

function HospitalRecordPage({ hospitalId, branchSetupId }) {
  const [record, setRecord] = useState({ hospital: null, invitation: null, email: null, branch: null });
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [actionMessage, setActionMessage] = useState('');
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState(false);
  const [confirmRevoke, setConfirmRevoke] = useState(false);
  const [now, setNow] = useState(Date.now());

  const loadRecord = useCallback(async () => {
    try {
      const responses = await Promise.all([
        apiFetch(`/api/v1/organizations/${hospitalId}`),
        apiFetch(`/api/v1/invitations?organizationId=${encodeURIComponent(hospitalId)}&size=100`),
        apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/email-status?templateCode=HOSPITAL_OWNER_INVITATION`),
        apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/branches`),
      ]);
      const bodies = await Promise.all(responses.map((response) => response.json().catch(() => ({}))));
      const failed = responses.findIndex((response) => !response.ok);
      if (failed !== -1) throw new Error(bodies[failed].message || 'Unable to load hospital account details.');
      const invitations = bodies[1].data?.content || [];
      const ownerInvitations = invitations
        .filter((invitation) => invitation.roleCode === 'HOSPITAL_OWNER')
        .sort((left, right) => new Date(right.createdAt || 0) - new Date(left.createdAt || 0));
      const branches = Array.isArray(bodies[3].data) ? bodies[3].data : [];
      const branch = branches.find((item) => item.id === branchSetupId)
        || branches.find((item) => item.mainBranch && item.setupStatus === 'SETUP_COMPLETED')
        || null;
      setRecord({ hospital: bodies[0].data, invitation: ownerInvitations[0] || null, email: bodies[2].data, branch });
      setError('');
    } catch (failure) {
      setError(failure.message || 'Unable to load hospital account details.');
    } finally {
      setLoading(false);
    }
  }, [branchSetupId, hospitalId]);

  useEffect(() => {
    setLoading(true);
    loadRecord();
    const refresh = window.setInterval(loadRecord, 5000);
    const clock = window.setInterval(() => setNow(Date.now()), 1000);
    return () => {
      window.clearInterval(refresh);
      window.clearInterval(clock);
    };
  }, [loadRecord]);

  const runInvitationAction = async (action) => {
    if (action !== 'send' && !record.invitation?.id) return;
    setActionLoading(true);
    setActionError('');
    setActionMessage('');
    try {
      const response = action === 'send'
        ? await apiFetch('/api/v1/invitations', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ organizationId: hospitalId, email: hospital.ownerEmail, roleCode: 'HOSPITAL_OWNER' }),
          })
        : await apiFetch(`/api/v1/invitations/${record.invitation.id}/${action}`, { method: 'POST' });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || `Unable to ${action} invitation.`);
      setConfirmRevoke(false);
      setActionMessage(action === 'revoke' ? 'The owner invitation has been revoked.' : 'A new secure invitation has been queued for the owner.');
      await loadRecord();
    } catch (failure) {
      setActionError(failure.message || `Unable to ${action} invitation.`);
    } finally {
      setActionLoading(false);
    }
  };

  const hospital = record.hospital;
  const invitation = record.invitation;
  const isPending = invitation?.status === 'PENDING';
  const resendAt = invitation?.createdAt ? new Date(invitation.createdAt).getTime() + 5 * 60 * 1000 : 0;
  const resendWait = Math.max(0, Math.ceil((resendAt - now) / 1000));
  const accountStatus = invitation?.status === 'ACCEPTED' ? 'Active' : isPending ? 'Invitation pending' : 'Not activated';
  const emailStatus = record.email?.status || 'NOT_QUEUED';

  return (
    <DashboardContent maxWidth="xl">
      <Typography variant="h4" sx={{ mb: 3 }}>Hospital Details</Typography>
      {loading && <CircularProgress aria-label="Loading hospital details" />}
      {!loading && error && <Alert severity="error">{error}</Alert>}
      {!loading && !error && hospital && (
        <Stack spacing={2} sx={{ maxWidth: 820 }}>
          {record.branch?.setupStatus === 'SETUP_COMPLETED' && (
            <BranchRegistrationSuccessPage branchId={record.branch.id} hospitalId={hospitalId} embedded />
          )}
          <Card sx={{ p: 3 }}>
            <Typography variant="h6">{hospital.name}</Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
              Hospital Code: {hospital.code || '—'}
            </Typography>
            <Box sx={{ mt: 3, p: 2, borderRadius: 1, bgcolor: 'action.hover' }}>
              <Stack direction="row" spacing={1} alignItems="center">
                <LockKeyhole size={18} aria-hidden="true" />
                <Typography variant="subtitle1">Private Hospital URL</Typography>
              </Stack>
              <Typography variant="body2" color="primary" sx={{ mt: 1, overflowWrap: 'anywhere' }}>
                {hospital.hospitalUrl || 'URL is not available from the backend.'}
              </Typography>
              <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 1 }}>
                Reserved URL does not activate hospital access. Branch approval and owner activation are still required.
              </Typography>
            </Box>
          </Card>

          <Card sx={{ p: 3 }}>
            <Stack spacing={1.5}>
              <Typography variant="h6">Owner Account & Invitation</Typography>
              <Typography><b>Owner:</b> {hospital.ownerName || 'Unavailable'}</Typography>
              <Typography><b>Email:</b> {hospital.ownerEmail || 'Unavailable'}</Typography>
              <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                <Chip size="small" label={`Account: ${accountStatus}`} color={accountStatus === 'Active' ? 'success' : 'default'} />
                <Chip size="small" label={`Invitation: ${invitationStatusLabel(invitation?.status)}`} color={isPending ? 'info' : invitation?.status === 'ACCEPTED' ? 'success' : 'default'} />
                <Chip size="small" label={`Email: ${emailStatus}`} color={emailStatus === 'FAILED' ? 'error' : emailStatus === 'SENT' ? 'success' : 'default'} />
              </Stack>
              {invitation?.expiresAt && <Typography variant="body2" color="text.secondary">Invitation expires: {new Date(invitation.expiresAt).toLocaleString()}</Typography>}
              {invitation?.status === 'ACCEPTED' && invitation.acceptedAt && <Typography variant="body2" color="text.secondary">Account activated: {new Date(invitation.acceptedAt).toLocaleString()}</Typography>}
              {record.email?.lastError && emailStatus === 'FAILED' && <Alert severity="error">{record.email.lastError}</Alert>}
              {actionError && <Alert severity="error">{actionError}</Alert>}
              {actionMessage && <Alert severity="success">{actionMessage}</Alert>}
              {isPending && (
                <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1}>
                  <Button variant="contained" disabled={actionLoading || resendWait > 0} onClick={() => runInvitationAction('resend')}>
                    {actionLoading ? 'Working…' : resendWait > 0 ? `Resend available in ${Math.floor(resendWait / 60)}:${String(resendWait % 60).padStart(2, '0')}` : 'Resend Invitation'}
                  </Button>
                  <Button color="error" disabled={actionLoading} onClick={() => setConfirmRevoke(true)}>Revoke Invitation</Button>
                </Stack>
              )}
              {!isPending && invitation?.status !== 'ACCEPTED' && (
                <Button
                  variant="contained"
                  disabled={actionLoading || !hospital.ownerEmail}
                  onClick={() => runInvitationAction('send')}
                >
                  {actionLoading ? 'Working…' : 'Send Owner Invitation'}
                </Button>
              )}
              {!invitation && <Typography variant="body2" color="text.secondary">No owner invitation has been created yet.</Typography>}
            </Stack>
          </Card>
        </Stack>
      )}

      <Dialog open={confirmRevoke} onClose={() => !actionLoading && setConfirmRevoke(false)}>
        <DialogTitle>Revoke owner invitation?</DialogTitle>
        <DialogContent>
          <Typography>The current invitation link will stop working. You can issue another invitation later.</Typography>
        </DialogContent>
        <DialogActions>
          <Button disabled={actionLoading} onClick={() => setConfirmRevoke(false)}>Cancel</Button>
          <Button color="error" variant="contained" disabled={actionLoading} onClick={() => runInvitationAction('revoke')}>
            Revoke Invitation
          </Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}

export { HospitalRecordPage };
