import './hospital-success.css';

import { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { Box, Card, Alert, Stack, Button, Typography, CircularProgress } from '@mui/material';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';

function HospitalRegistrationSuccessPage({ hospitalId: hospitalIdProp, embedded = false }) {
  const { hospitalId: routeHospitalId } = useParams();
  const hospitalId = hospitalIdProp || routeHospitalId;
  const navigate = useNavigate();
  const [state, setState] = useState({ loading: true, error: '', hospital: null, url: null, email: null });
  const [clock, setClock] = useState(Date.now());

  useEffect(() => {
    const timer = window.setInterval(() => setClock(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    let alive = true;
    const load = async () => {
      try {
        const [hospitalResponse, urlResponse, emailResponse] = await Promise.all([
          apiFetch(`/api/v1/organizations/${hospitalId}`),
          apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/url`),
          apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/email-status?templateCode=HOSPITAL_REGISTRATION_SUCCESS`),
        ]);
        const [hospitalBody, urlBody, emailBody] = await Promise.all([
          hospitalResponse.json(), urlResponse.json(), emailResponse.json(),
        ]);
        if (!hospitalResponse.ok || !urlResponse.ok || !emailResponse.ok) throw new Error('Unable to load registration status.');
        if (alive) setState({ loading: false, error: '', hospital: hospitalBody.data, url: urlBody.data, email: emailBody.data });
      } catch (error) {
        if (alive) setState((previous) => ({ ...previous, loading: false, error: error.message || 'Unable to load registration status.' }));
      }
    };
    if (hospitalId) {
      load();
      const poll = window.setInterval(load, 2000);
      return () => { alive = false; window.clearInterval(poll); };
    }
    setState({ loading: false, error: 'Hospital registration details are missing.', hospital: null, url: null, email: null });
    return () => { alive = false; };
  }, [hospitalId]);

  const wrap = (content) => embedded ? content : <DashboardContent maxWidth="md">{content}</DashboardContent>;
  if (state.loading) return wrap(<Card className="hms-success-card"><CircularProgress size={26} /><Typography>Loading registration status...</Typography></Card>);
  if (state.error || !state.hospital) return wrap(<Alert severity="error">{state.error || 'Hospital was not found.'}</Alert>);

  const { hospital, url, email } = state;
  const remaining = email?.scheduledAt ? Math.max(0, Math.ceil((new Date(email.scheduledAt).getTime() - clock) / 1000)) : null;
  const emailStatus = email?.status || 'NOT_QUEUED';
  return wrap(<Card className="hms-success-card">
     <Typography color="success.main">Registration Successful!</Typography>
     <Box className="hms-success-info">
      <Typography><b>Hospital Name:</b> {hospital.name}</Typography>
      <Typography><b>Hospital Code:</b> {hospital.code}</Typography>
      <Typography><b>Hospital ID:</b> {hospital.id}</Typography>
      <Typography><b>Hospital Setup:</b> SETUP_PENDING</Typography>
      <Typography><b>Private Hospital URL:</b> {url?.fullUrl || 'Unavailable'}</Typography>
      <Typography><b>URL status:</b> {url?.status === 'RESERVED' ? 'RESERVED – NOT ACTIVE' : (url?.status || 'Unavailable')}</Typography>
      <Typography><b>Registered Owner:</b> {hospital.ownerEmail || 'Unavailable'}</Typography>
      <Typography><b>Confirmation email:</b> {emailStatus}{email?.sentAt ? ' (provider accepted; delivery unconfirmed)' : ''}</Typography>
      {remaining !== null && remaining > 0 && <Typography><b>Send starts in:</b> 00:{String(remaining).padStart(2, '0')}</Typography>}
      {emailStatus === 'FAILED' && email?.lastError && <Alert severity="error">Email failed: {email.lastError}</Alert>}
    </Box>
    <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
      <Button variant="outlined" onClick={() => navigate(`/super-admin/hospitals/${hospital.id}`)}>View Hospital Details</Button>
      <Button variant="contained" onClick={() => navigate(`/super-admin/branch-setup/register?hospitalId=${hospital.id}`)}>Continue to Main Branch Setup</Button>
      <Button onClick={() => navigate('/super-admin/hospitals')}>Close – Return to Hospital List</Button>
    </Stack>
  </Card>);
}

export { HospitalRegistrationSuccessPage };
