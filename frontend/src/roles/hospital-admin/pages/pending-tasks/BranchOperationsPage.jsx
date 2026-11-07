import { Link } from 'react-router-dom';
import { useState, useEffect } from 'react';

import { Card, Chip, Alert, Stack, Button, Typography } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

const sections = {
  invitations: { title: 'Staff Invitations', category: 'STAFF_INVITATION' },
  access: { title: 'Access Requests', category: 'ACCESS_REQUEST' },
  shifts: { title: 'Shift Changes', category: 'SHIFT_CHANGE' },
};

/** Branch-scoped recovery records only. Never render legacy fixed-branch fixtures. */
export default function BranchOperationsPage({ section }) {
  const [, refresh] = useState(0);
  const [tasks, setTasks] = useState([]);
  const [session] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem('hms-hospital-admin-auth') || 'null');
    } catch { return null; }
  });
  const config = sections[section];
  useEffect(() => {
    if (!session?.accessToken || !config) return;
    fetch(`/api/v1/hospital-admin/branch-operations?category=${config.category}`, {
      headers: { Authorization: `Bearer ${session.accessToken}` },
    })
      .then((r) => r.json())
      .then((data) => setTasks(Array.isArray(data) ? data : []))
      .catch(() => setTasks([]));
  }, [session, config]);
  return <DashboardContent>
    <Typography variant="h4" sx={{ mb: 2 }}>{config.title}</Typography>
    <Alert severity="info" sx={{ mb: 2 }}>Registered branch. Showing verified recovery records only. Staff creation and approval require a verified branch-scoped source; recovery actions never approve the original request.</Alert>
    {tasks.length === 0 && <Card sx={{ p: 3 }}><Typography>No verified records for this branch.</Typography></Card>}
    <Stack spacing={2}>{tasks.map((task) => <Card key={task.id} sx={{ p: 2 }}>
      <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" alignItems={{ xs: 'start', sm: 'center' }} spacing={1}>
        <Stack spacing={0.5}><Typography fontWeight={600}>{task.title || task.id}</Typography><Typography variant="caption">Source: {task.sourceId || 'Onboarding recovery'} · Version {task.version || 1}</Typography><Chip size="small" label={task.status} color={task.overdue ? 'warning' : 'default'} sx={{ alignSelf: 'start' }} /></Stack>
        <Button component={Link} to="/hospital-admin/pending-tasks" variant="outlined">Review / Audit</Button>
      </Stack>
    </Card>)}</Stack>
  </DashboardContent>;
}
