import './BranchAuditPage.css';

import { useState, useEffect } from 'react';

import { Card, Alert, Stack, Button, Typography } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { listenHospitalOnboardingEvent } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';
import { readOnboardingSession, ONBOARDING_SESSION_EVENT } from 'src/roles/super-admin/services/onboardingDemoSession';

import { readBranchAudit } from '../../services/branchAuditDemoService';

export default function BranchAuditPage() {
  const [revision, refresh] = useState(0);
  useEffect(() => {
    const update = () => refresh((n) => n + 1);
    const stop = listenHospitalOnboardingEvent(update);
    window.addEventListener('storage', update);
    window.addEventListener(ONBOARDING_SESSION_EVENT, update);
    return () => { stop?.(); window.removeEventListener('storage', update); window.removeEventListener(ONBOARDING_SESSION_EVENT, update); };
  }, []);
  let events = []; let error = '';
  try { events = readBranchAudit(readOnboardingSession('HOSPITAL_ADMIN')); }
  catch (failure) { error = failure.message; }
  return <DashboardContent key={revision}>
    <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
      <Typography variant="h4">Branch Activity & Audit</Typography>
      <Button onClick={() => refresh((n) => n + 1)}>Refresh</Button>
    </Stack>
    <Alert severity="info" sx={{ mb: 2 }}>Read-only audit for your current authorized branch. Sensitive details are masked. Refresh before taking any task action in another tab.</Alert>
    {error && <Alert severity="error">{error}</Alert>}
    {!error && !events.length && <Typography>No branch audit events available.</Typography>}
    {!error && events.map((event) => <Card key={event.id} sx={{ p: 2, mb: 1 }}>
      <Typography variant="subtitle2">{event.type || 'Activity'}</Typography>
      <Typography variant="body2">{event.at || 'Time unavailable'} · Actor: {event.actorId || 'System'}</Typography>
      {event.taskId && <Typography variant="body2">Task: {event.taskId}</Typography>}
      {event.reason && <Typography variant="body2">Reason: {event.reason}</Typography>}
    </Card>)}
  </DashboardContent>;
}

