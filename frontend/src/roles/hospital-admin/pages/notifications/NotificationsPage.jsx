import './NotificationsPage.css';

import { useState } from 'react';
import { Link } from 'react-router-dom';

import { Card, Chip, Alert, Stack, Button, TableRow, TableHead, TableBody, TableCell, Typography, TableContainer } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { useOnboardingNotifications } from 'src/roles/super-admin/services/useOnboardingNotifications';

import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

import { AdminList } from '../../components/AdminList';

export default function NotificationsPage() {
  const onboarding = useOnboardingNotifications('HOSPITAL_ADMIN');
  const [error, setError] = useState('');
  const act = (action, id) => {
    try { onboarding.update(action, id); setError(''); }
    catch (failure) { setError(failure.message); }
  };
  if (!onboarding.context) return <AdminList module="notifications" />;
  return (
    <DashboardContent className="hospital-admin-page">
      <Typography variant="h4" sx={{ mb: 3 }}>Notifications</Typography>
      {(error || onboarding.error) && <Alert severity="error">{error || onboarding.error}</Alert>}
      <Stack direction="row" spacing={1} sx={{ mb: 2 }}>
        <Button disabled={!onboarding.records.some((row) => !row.read)} onClick={() => act('read-all')}>Mark All as Read</Button>
        <Button color="error" disabled={!onboarding.records.length} onClick={() => act('clear-all')}>Clear All</Button>
      </Stack>
      <Card>
        <TableContainer>
          <MinimalsTable>
            <TableHead><TableRow>{['Title', 'Message', 'Event Type', 'Created', 'Read Status', 'Actions'].map((label) => <TableCell key={label}>{label}</TableCell>)}</TableRow></TableHead>
            <TableBody>
              {onboarding.records.map((row) => (
                <TableRow key={row.id}>
                  <TableCell>{row.title}</TableCell>
                  <TableCell>{row.body || row.message}</TableCell>
                  <TableCell>{row.eventType}</TableCell>
                  <TableCell>{new Date(row.createdAt).toLocaleString('en-IN')}</TableCell>
                  <TableCell><Chip size="small" label={row.read ? 'Read' : 'Unread'} color={row.read ? 'default' : 'info'} /></TableCell>
                  <TableCell>
                    <Stack direction="row" spacing={1}>
                      {!row.read && <Button onClick={() => act('read', row.id)}>Mark as Read</Button>}
                      <Button color="error" onClick={() => act('clear', row.id)}>Clear</Button>
                      <Button component={Link} to={row.relatedPath || '/hospital-admin'}>Open Related Record</Button>
                    </Stack>
                  </TableCell>
                </TableRow>
              ))}
              {!onboarding.records.length && <TableRow><TableCell colSpan={6}>No notifications to display</TableCell></TableRow>}
            </TableBody>
          </MinimalsTable>
        </TableContainer>
      </Card>
    </DashboardContent>
  );
}
