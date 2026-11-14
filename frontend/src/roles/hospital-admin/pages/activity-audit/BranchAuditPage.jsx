import './BranchAuditPage.css';

import { useState, useEffect } from 'react';
import { DashboardContent } from 'src/layouts/dashboard';
import { Card, Alert, Stack, Button, Typography } from '@mui/material';

import { loadList } from '../../services/adminService';
import { useAdmin } from '../../components/AdminContext';

export default function BranchAuditPage() {
  const context = useAdmin();
  const [revision, refresh] = useState(0);
  const [events, setEvents] = useState([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (!context.session || !context.branch) {
      setError('Sign in with an authorized branch account.');
      return () => {};
    }
    let cancelled = false;
    (async () => {
      setBusy(true);
      try {
        const audit = await loadList(context.api, context.session, context.branch, 'audit');
        if (!cancelled) setEvents(audit);
      } catch (failure) {
        if (!cancelled) setError(failure.message || 'Unable to load branch audit events.');
      } finally {
        if (!cancelled) setBusy(false);
      }
    })();
    return () => { cancelled = true; };
  }, [context.api, context.session, context.branch, revision]);
  return <DashboardContent key={revision}>
    <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
      <Typography variant="h4">Branch Activity & Audit</Typography>
      <Button onClick={() => refresh((n) => n + 1)} disabled={busy}>Refresh</Button>
    </Stack>
    <Alert severity="info" sx={{ mb: 2 }}>Read-only audit for your current authorized branch. Sensitive details are masked.</Alert>
    {error && <Alert severity="error">{error}</Alert>}
    {!error && !events.length && <Typography>No branch audit events available.</Typography>}
    {!error && events.map((event) => <Card key={event.id} sx={{ p: 2, mb: 1 }}>
      <Typography variant="subtitle2">{event.type || 'Activity'}</Typography>
      <Typography variant="body2">{event.at || event.createdAt || 'Time unavailable'} · Actor: {event.actorId || event.actor || 'System'}</Typography>
      {event.taskId && <Typography variant="body2">Task: {event.taskId}</Typography>}
      {event.reason && <Typography variant="body2">Reason: {event.reason}</Typography>}
    </Card>)}
  </DashboardContent>;
}
