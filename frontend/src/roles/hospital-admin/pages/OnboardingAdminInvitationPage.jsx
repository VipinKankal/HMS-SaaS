import './OnboardingAdminInvitationPage.css';

import { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

import { Card, Alert, Stack, Button, Typography } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { apiFetch } from 'src/services/apiClient';

export default function OnboardingAdminInvitationPage() {
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const hospitalId = search.get('hospitalId');
  const branchId = search.get('branchId');
  const invitationId = search.get('invitationId');
  const replacementId = search.get('replacementId');
  const emergencyRecoveryId = search.get('emergencyRecoveryId');
  const organizationId = search.get('organizationId');
  const [hospital, setHospital] = useState(null);
  const [branch, setBranch] = useState(null);
  const [replacement, setReplacement] = useState(null);
  const [emergency, setEmergency] = useState(null);
  const [invitation, setInvitation] = useState(null);
  const [admin, setAdmin] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!hospitalId || !branchId || !invitationId) return;
    setBusy(true);
    fetch(`/api/v1/hospital-admin/invitations/${invitationId}`, {
      headers: {
        Authorization: `Bearer ${JSON.parse(localStorage.getItem('hms-hospital-admin-auth') || 'null')?.accessToken || ''}`,
      },
    })
      .then((r) => {
        if (!r.ok) throw new Error('Invitation not found.');
        return r.json();
      })
      .then((data) => {
        setHospital(data.hospital);
        setBranch(data.branch);
        setInvitation(data.invitation);
        setReplacement(data.replacement || null);
        setEmergency(data.emergency || null);
        setAdmin(data.admin || null);
      })
      .catch((failure) => setError(failure.message))
      .finally(() => setBusy(false));
  }, [hospitalId, branchId, invitationId]);

  const accept = async () => {
    try {
      setError('');
      setBusy(true);
      const endpoint = emergency
        ? `/api/v1/hospital-admin/emergency-recovery/${emergencyRecoveryId}/accept`
        : replacement
          ? `/api/v1/hospital-admin/replacements/${replacementId}/accept`
          : `/api/v1/hospital-admin/invitations/${invitationId}/accept`;
      const response = await apiFetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
      });
      if (!response.ok) {
        const body = await response.json().catch(() => ({}));
        throw new Error(body.message || 'Accept failed.');
      }
      setError('');
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  };

  const login = () => {
    try {
      const session = {
        hospitalId,
        organizationId: hospital?.organizationId,
        branchId,
        adminId: admin?.id,
      };
      localStorage.setItem('hms-hospital-admin-auth', JSON.stringify(session));
      navigate('/hospital-admin');
    } catch (failure) {
      setError(failure.message);
    }
  };

  if (!hospital || !branch || invitation?.id !== invitationId)
    return (
      <DashboardContent>
        <Alert severity="error">This Hospital Admin invitation is invalid or unavailable.</Alert>
      </DashboardContent>
    );

  const blocked = replacement && ['CANCELLED', 'EXPIRED', 'RECOVERY_REQUIRED'].includes(replacement.status);

  return (
    <DashboardContent maxWidth="sm">
      <Card sx={{ p: 3 }}>
        <Stack spacing={2}>
          <Typography variant="h4">Hospital Admin Invitation</Typography>
          <Typography>{hospital.hospitalName} · {branch.name}</Typography>
          <Typography>{invitation.email} · {invitation.status}</Typography>
          {error && <Alert severity="error">{error}</Alert>}
          {replacement && (
            <Typography>Replacement: {replacement.status} · Incoming account: {admin?.status || 'SETUP_PENDING'}</Typography>
          )}
          {emergency && <Typography>Emergency recovery: {emergency.recovery.status} · Incident: {emergency.incident.status}</Typography>}
          {blocked && (
            <Alert severity="warning">Replacement {replacement.status}. Branch access is unavailable. Contact your Hospital Owner.</Alert>
          )}
          {!blocked && invitation.status === 'PENDING' && (
            <Button variant="contained" disabled={busy} onClick={accept}>Complete Account Setup</Button>
          )}
          {!replacement && admin?.status === 'READY' && (
            <Button variant="contained" onClick={login}>Complete First Login</Button>
          )}
          {replacement?.status === 'READY_FOR_HANDOVER' && (
            <>
              <Alert severity="info">Your account is READY. The outgoing Admin remains active until the Owner confirms handover. Branch operations are not available yet.</Alert>
              <Button onClick={login}>Open Branch Workspace</Button>
            </>
          )}
          {emergency?.recovery.status === 'READY_FOR_ACTIVATION' && <Alert severity="info">Your account is READY. The Hospital Owner must activate the emergency replacement before branch access is available.</Alert>}
          {admin?.status === 'REVOKED' && <Alert severity="error">Access denied. This invitation belongs to the outgoing Admin whose branch assignment was revoked.</Alert>}
          {admin?.status === 'ACTIVE' && admin.id === branch.admin?.id && !blocked && (
            <>
              <Alert severity="success">Admin is active and the assigned branch subscription is active.</Alert>
              <Button variant="contained" onClick={login}>Sign In to Branch Workspace</Button>
            </>
          )}
        </Stack>
      </Card>
    </DashboardContent>
  );
}
