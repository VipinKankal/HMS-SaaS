import './owner-invitation-email.css';

import { useState, useEffect } from 'react';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';
import { Box, Card, Alert, Stack, Button, Divider, Typography, CircularProgress } from '@mui/material';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';

function OwnerInvitationEmailPreviewPage() {
  const { hospitalId } = useParams();
  const [search] = useSearchParams();
  const branchId = search.get('branchId');
  const navigate = useNavigate();
  const [state, setState] = useState({ loading: true, error: '', hospital: null, branch: null, url: null, invitation: null });
  useEffect(() => {
    let active = true;
    Promise.all([
      apiFetch(`/api/v1/organizations/${hospitalId}`), apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/url`),
      apiFetch(`/api/v1/branches/${branchId}`), apiFetch(`/api/v1/invitations?organizationId=${encodeURIComponent(hospitalId)}&size=100`),
    ]).then(async (responses) => {
      const bodies = await Promise.all(responses.map((response) => response.json().catch(() => ({}))));
      if (responses.some((response) => !response.ok)) throw new Error('Unable to load invitation email details.');
      const invitations = bodies[3].data?.content || [];
      const invitation = invitations.find((item) => item.roleCode === 'HOSPITAL_OWNER' && item.status === 'PENDING') || null;
      if (active) setState({ loading: false, error: '', hospital: bodies[0].data, url: bodies[1].data, branch: bodies[2].data, invitation });
    }).catch((error) => active && setState({ loading: false, error: error.message, hospital: null, branch: null, url: null, invitation: null }));
    return () => { active = false; };
  }, [branchId, hospitalId]);
  if (state.loading) return <DashboardContent maxWidth="md"><CircularProgress /></DashboardContent>;
  if (state.error || !state.hospital || !state.branch) return <DashboardContent maxWidth="md"><Alert severity="error">{state.error || 'Invitation details not found.'}</Alert></DashboardContent>;
  const { hospital, branch, url, invitation } = state;
  const expiry = invitation?.expiresAt ? new Date(invitation.expiresAt).toLocaleString() : 'Invitation expiry is set by the backend';
  return <DashboardContent maxWidth="md"><Card className="hms-owner-email">
    <Typography variant="overline" color="primary">Email preview · Owner password setup</Typography>
    <Typography variant="h5" sx={{ mb: 2 }}>Set Up Your Hospital Owner Account</Typography>
    <Box className="hms-owner-email-meta"><Typography><b>From:</b> HMS SaaS</Typography><Typography><b>To:</b> {hospital.ownerEmail}</Typography><Typography><b>Subject:</b> Set Up Your Hospital Owner Account</Typography></Box>
    <Divider />
    <Box className="hms-owner-email-body"><Typography>Hello {hospital.ownerName || 'Hospital Owner'},</Typography><Typography>Welcome to {hospital.name}. Your Main Branch setup is complete.</Typography>
      <Box className="hms-owner-email-details"><Typography><b>Hospital Name:</b> {hospital.name}</Typography><Typography><b>Hospital Code:</b> {hospital.code}</Typography><Typography><b>Main Branch:</b> {branch.name}</Typography><Typography><b>Account Role:</b> HOSPITAL_OWNER</Typography><Typography><b>Hospital URL:</b> {url?.fullUrl || 'Unavailable'}</Typography></Box>
      <Typography>Create your password using the secure, single-use invitation. It expires: {expiry}.</Typography>
      {invitation?.inviteUrl ? <Button variant="contained" component="a" href={invitation.inviteUrl} target="_blank" rel="noopener noreferrer">Set Up Your Password</Button> : <Alert severity="info">The backend has not returned an active invitation link yet.</Alert>}
      <Typography>Thank you,<br />HMS SaaS</Typography>
    </Box>
    <Stack direction="row" spacing={1}><Button variant="contained" onClick={() => navigate(`/super-admin/branch-registration-success/${branch.id}?hospitalId=${hospital.id}`)}>Back to Setup Success</Button><Button onClick={() => navigate('/super-admin/hospitals')}>Close</Button></Stack>
  </Card></DashboardContent>;
}

export { OwnerInvitationEmailPreviewPage };
