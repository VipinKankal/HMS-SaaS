import { Link } from 'react-router-dom';

import { Card, Alert, Stack, Button, Typography } from '@mui/material';

export function PendingActionCenter({ data }) {
  const actions = [
    ['Staff reviews', data?.pendingReviews ?? data?.incompleteOnboarding ?? 0, '/hospital-admin/staff'],
    ['Invitations', data?.pendingInvitations ?? 0, '/hospital-admin/invitations'],
    ['Access activation', data?.accessAlerts ?? data?.pendingAccess ?? 0, '/hospital-admin/access'],
    ['Shift conflicts', data?.shiftConflicts ?? 0, '/hospital-admin/shifts'],
    ['Role change requests', data?.roleChangeRequests ?? 0, '/hospital-admin/staff'],
  ].filter(([, count]) => Number(count) > 0);
  return <Card sx={{ p: 2, mb: 2 }}><Typography variant="h6">Pending Action Center</Typography>{actions.length ? <Stack spacing={1} sx={{ mt: 1 }}>{actions.map(([label, count, to]) => <Alert key={label} severity="warning" action={<Button component={Link} to={to}>Review</Button>}>{label}: {count}</Alert>)}</Stack> : <Typography color="text.secondary" sx={{ mt: 1 }}>No pending administrative actions.</Typography>}</Card>;
}
