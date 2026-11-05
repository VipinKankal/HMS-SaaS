import { Link } from 'react-router-dom';
import { useState, useEffect } from 'react';

import { Card, Chip, Alert, Stack, Button, Typography } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { pendingTaskReviews } from 'src/roles/super-admin/services/pendingTaskRecoveryDemoService';
import { assertOnboardingAdminAccess } from 'src/roles/super-admin/services/adminReplacementDemoService';
import { listenHospitalOnboardingEvent } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';
import { readOnboardingSession, ONBOARDING_SESSION_EVENT } from 'src/roles/super-admin/services/onboardingDemoSession';

const sections = {
  invitations: { title: 'Staff Invitations', category: 'STAFF_INVITATION' },
  access: { title: 'Access Requests', category: 'ACCESS_REQUEST' },
  shifts: { title: 'Shift Changes', category: 'SHIFT_CHANGE' },
};

/** Only verified, branch-scoped recovery records. Never render legacy fixed-branch fixtures. */
export default function BranchOperationsPage({ section }) {
  const [, refresh] = useState(0);
  useEffect(() => {
    const update = () => refresh((n) => n + 1);
    const unsubscribe = listenHospitalOnboardingEvent(update);
    window.addEventListener('storage', update);
    window.addEventListener(ONBOARDING_SESSION_EVENT, update);
    return () => { unsubscribe?.(); window.removeEventListener('storage', update); window.removeEventListener(ONBOARDING_SESSION_EVENT, update); };
  }, []);
  const config = sections[section];
  const session = readOnboardingSession('HOSPITAL_ADMIN');
  let tasks = []; let failure = '';
  try {
    assertOnboardingAdminAccess(session);
    tasks = pendingTaskReviews(session).filter((task) => task.category === config.category);
  } catch (error) { failure = error.message; }
  return <DashboardContent>
    <Typography variant="h4" sx={{ mb: 2 }}>{config.title}</Typography>
    {failure ? <Alert severity="error">Access denied. {failure}</Alert> : <>
      <Alert severity="info" sx={{ mb: 2 }}>Registered branch {session.branchId}. Showing verified recovery records only. Staff creation and approval require a verified branch-scoped source; recovery actions never approve the original request.</Alert>
      {tasks.length === 0 && <Card sx={{ p: 3 }}><Typography>No verified records for this branch.</Typography></Card>}
      <Stack spacing={2}>{tasks.map((task) => <Card key={task.id} sx={{ p: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" alignItems={{ xs: 'start', sm: 'center' }} spacing={1}>
          <Stack spacing={0.5}><Typography fontWeight={600}>{task.title || task.id}</Typography><Typography variant="caption">Source: {task.sourceId || 'Onboarding recovery'} · Version {task.version || 1}</Typography><Chip size="small" label={task.status} color={task.overdue ? 'warning' : 'default'} sx={{ alignSelf: 'start' }} /></Stack>
          <Button component={Link} to="/hospital-admin/pending-tasks" variant="outlined">Review / Audit</Button>
        </Stack>
      </Card>)}</Stack>
    </>}
  </DashboardContent>;
}
