import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

import { Card, Alert, Stack, Button, Typography } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { writeOnboardingSession } from 'src/roles/super-admin/services/onboardingDemoSession';
import { getOnboardedHospital, acceptOwnerInvitation, recordOwnerFirstLogin } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';

export function OwnerInvitationAcceptancePage() {
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const hospitalId = search.get('hospitalId');
  const invitationId = search.get('invitationId');
  const [hospital, setHospital] = useState(() => getOnboardedHospital(hospitalId));
  const [error, setError] = useState('');
  const invitation = hospital?.ownerInvitation;
  const accept = () => {
    try { setHospital(acceptOwnerInvitation(hospitalId, invitationId, hospital.organizationId)); setError(''); }
    catch (failure) { setError(failure.message); }
  };
  const login = () => {
    try {
      const loggedIn = recordOwnerFirstLogin(hospitalId, hospital.organizationId);
      writeOnboardingSession('HOSPITAL_OWNER', { ownerId: loggedIn.ownerReferenceId, hospitalId: loggedIn.id, organizationId: loggedIn.organizationId });
      setHospital(loggedIn);
      navigate('/hospital-owner');
    }
    catch (failure) { setError(failure.message); }
  };
  if (!hospital || !invitation || invitation.id !== invitationId) return <DashboardContent><Alert severity="error">This Owner invitation is invalid or unavailable.</Alert></DashboardContent>;
  return <DashboardContent maxWidth="sm"><Card sx={{ p: 3 }}><Stack spacing={2}>
    <Typography variant="h4">Hospital Owner Invitation</Typography>
    <Typography color="text.secondary">Demo invitation acceptance. No password is stored and no email delivery is claimed.</Typography>
    <Typography>{hospital.hospitalName} · {hospital.organizationId}</Typography>
    <Typography>{hospital.ownerName} · {hospital.ownerEmail}</Typography>
    <Typography variant="body2">Invitation: {invitation.id} · Expires {new Date(invitation.expiresAt).toLocaleString('en-IN')}</Typography>
    <Typography variant="body2">Invitation status: {invitation.status} · Account: {hospital.ownerAccount?.status || 'NOT_PROVISIONED'}</Typography>
    {error && <Alert severity="error">{error}</Alert>}
    {hospital.ownerAccount?.status === 'SETUP_PENDING' && <Button variant="contained" onClick={accept}>Complete Demo Account Setup</Button>}
    {hospital.ownerAccount?.status === 'READY' && <Button variant="contained" onClick={login}>Complete First Demo Login</Button>}
    {hospital.ownerAccount?.status === 'ACTIVE' && <Alert severity="success">Owner account is active. Subscription activation remains dependent on the first eligible Hospital Admin login.</Alert>}
    {hospital.ownerAccount?.status === 'ACTIVE' && <Button onClick={login}>Sign In to Owner Workspace</Button>}
  </Stack></Card></DashboardContent>;
}
