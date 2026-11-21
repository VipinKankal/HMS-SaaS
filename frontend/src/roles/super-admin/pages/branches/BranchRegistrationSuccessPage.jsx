import './branch-success.css';

import { useState, useEffect } from 'react';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';
import CheckCircleRoundedIcon from '@mui/icons-material/CheckCircleRounded';
import { Box, Card, Chip, Alert, Stack, Button, Typography, CircularProgress } from '@mui/material';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';

function BranchRegistrationSuccessPage({ branchId: branchIdProp, hospitalId: hospitalIdProp, embedded = false }) {
  const navigate = useNavigate();
  const { branchId: routeBranchId } = useParams();
  const [search] = useSearchParams();
  const branchId = branchIdProp || routeBranchId;
  const hospitalId = hospitalIdProp || search.get('hospitalId');
  const [state, setState] = useState({ loading: true, error: '', hospital: null, branch: null, url: null, email: null });
  const [clock, setClock] = useState(Date.now());

  useEffect(() => {
    const timer = window.setInterval(() => setClock(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    if (!hospitalId || !branchId) {
      setState({ loading: false, error: 'Branch registration details are missing.', hospital: null, branch: null, url: null, email: null });
      return undefined;
    }
    let active = true;
    const load = async () => {
      try {
        const responses = await Promise.all([
          apiFetch(`/api/v1/organizations/${hospitalId}`),
          apiFetch(`/api/v1/branches/${branchId}`),
          apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/url`),
          apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/email-status?templateCode=HOSPITAL_OWNER_INVITATION`),
        ]);
        const bodies = await Promise.all(responses.map((response) => response.json().catch(() => ({}))));
        if (responses.some((response) => !response.ok)) throw new Error('Unable to load the completed branch setup.');
        if (active) setState({ loading: false, error: '', hospital: bodies[0].data, branch: bodies[1].data, url: bodies[2].data, email: bodies[3].data });
      } catch (error) {
        if (active) setState((current) => ({ ...current, loading: false, error: error.message || 'Unable to load branch setup.' }));
      }
    };
    load();
    const poll = window.setInterval(load, 2000);
    return () => { active = false; window.clearInterval(poll); };
  }, [branchId, hospitalId]);

  const wrap = (content) => embedded ? content : <DashboardContent maxWidth="md">{content}</DashboardContent>;
  if (state.loading) return wrap(<Card className="hms-branch-success"><CircularProgress size={26} /><Typography>Loading branch setup status...</Typography></Card>);
  if (state.error || !state.hospital || !state.branch) {
    return wrap(<><Alert severity="error">{state.error || 'Branch setup not found.'}</Alert><Button sx={{ mt: 2 }} onClick={() => navigate('/super-admin/hospitals')}>Close</Button></>);
  }

  const { hospital, branch, url, email } = state;
  const remaining = email?.scheduledAt ? Math.max(0, Math.ceil((new Date(email.scheduledAt).getTime() - clock) / 1000)) : null;
  const emailStatus = email?.status || 'NOT_QUEUED';
  return wrap(<Card className="hms-branch-success">
    <CheckCircleRoundedIcon color="success" sx={{ fontSize: 58 }} />
    <Typography variant="h4" color="success.main">Hospital Setup Completed!</Typography>
    <Chip color="success" label="Main Branch setup submitted" />
    <Box className="hms-branch-success-info">
      <Typography><b>Hospital Name:</b> {hospital.name}</Typography>
      <Typography><b>Hospital Code:</b> {hospital.code}</Typography>
      <Typography><b>Hospital ID:</b> {hospital.id}</Typography>
      <Typography><b>Main Branch:</b> {branch.name}</Typography>
      <Typography><b>Hospital Setup:</b> COMPLETED</Typography>
      <Typography><b>Branch Status:</b> SUBMITTED</Typography>
      <Typography><b>Branch Authorization:</b> PENDING</Typography>
      <Typography><b>Private Hospital URL:</b> {url?.fullUrl || 'Unavailable'}</Typography>
      <Typography><b>URL Status:</b> {url?.status || 'Unavailable'}</Typography>
      <Typography><b>Owner email:</b> {hospital.ownerEmail || 'Unavailable'}</Typography>
      <Typography><b>Owner Password Setup Invitation:</b> {emailStatus}{email?.sentAt ? ' (provider accepted; delivery unconfirmed)' : ''}</Typography>
      {remaining !== null && remaining > 0 && <Typography><b>Send starts in:</b> 00:{String(remaining).padStart(2, '0')}</Typography>}
      {emailStatus === 'FAILED' && email?.lastError && <Alert severity="error">Email failed: {email.lastError}</Alert>}
      <Alert severity="info">URL activation does not authorize the branch or grant operational access.</Alert>
    </Box>
    {!embedded && <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.25}>
      <Button variant="outlined" onClick={() => navigate(`/super-admin/hospitals/${hospital.id}`)}>View Hospital Details</Button>
      <Button variant="outlined" onClick={() => navigate(`/super-admin/hospitals/${hospital.id}/branches/${branch.id}`)}>View Branch Details</Button>
      <Button variant="outlined" onClick={() => navigate(`/super-admin/hospitals/${hospital.id}/timelines`)}>View Complete Timeline</Button>
      <Button onClick={() => navigate('/super-admin/branch-setup')}>Close – Return to Branch Setup</Button>
    </Stack>}
  </Card>);
}

export { BranchRegistrationSuccessPage };
