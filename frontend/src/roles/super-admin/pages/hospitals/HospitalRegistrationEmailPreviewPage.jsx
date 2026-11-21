import './hospital-email-preview.css';

import { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { Box, Card, Alert, Stack, Button, Divider, Typography, CircularProgress } from '@mui/material';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';

function HospitalRegistrationEmailPreviewPage() {
  const { hospitalId } = useParams();
  const navigate = useNavigate();
  const [state, setState] = useState({ loading: true, error: '', hospital: null });
  useEffect(() => {
    let active = true;
    apiFetch(`/api/v1/organizations/${hospitalId}`).then(async (response) => {
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to load email recipient.');
      if (active) setState({ loading: false, error: '', hospital: body.data });
    }).catch((error) => active && setState({ loading: false, error: error.message, hospital: null }));
    return () => { active = false; };
  }, [hospitalId]);
  if (state.loading) return <DashboardContent maxWidth="md"><CircularProgress /></DashboardContent>;
  if (state.error || !state.hospital) return <DashboardContent maxWidth="md"><Alert severity="error">{state.error || 'Hospital not found.'}</Alert></DashboardContent>;
  const hospital = state.hospital;
  return <DashboardContent maxWidth="md"><Card className="hms-email-preview">
    <Typography variant="overline" color="primary">Email preview · Registration confirmation</Typography>
    <Typography variant="h5" sx={{ mb: 2 }}>Hospital Registration Successful – Owner Account</Typography>
    <Box className="hms-email-meta"><Typography><b>From:</b> HMS SaaS</Typography><Typography><b>To:</b> {hospital.ownerEmail}</Typography><Typography><b>Subject:</b> Hospital Registration Successful – Owner Account</Typography></Box>
    <Divider />
    <Box className="hms-email-body">
      <Typography>Hello {hospital.ownerName || 'Hospital Owner'},</Typography>
      <Typography>Hospital registration has been completed successfully.</Typography>
      <Box className="hms-email-details"><Typography><b>Hospital Name:</b> {hospital.name}</Typography><Typography><b>Hospital Code:</b> {hospital.code}</Typography><Typography><b>Hospital ID:</b> {hospital.id}</Typography><Typography><b>Account Role:</b> HOSPITAL_OWNER</Typography><Typography><b>Registration Status:</b> COMPLETED</Typography></Box>
      <Typography>A separate password setup invitation will arrive after Main Branch Setup is complete.</Typography>
      <Typography color="text.secondary">This confirmation does not include a password setup link.</Typography>
      <Typography>Thank you,<br />HMS SaaS</Typography>
    </Box>
    <Stack direction="row" spacing={1}><Button variant="contained" onClick={() => navigate(`/super-admin/hospitals/${hospitalId}/registration-success`)}>Back to Registration Success</Button><Button onClick={() => navigate('/super-admin/hospitals')}>Close</Button></Stack>
  </Card></DashboardContent>;
}

export { HospitalRegistrationEmailPreviewPage };
