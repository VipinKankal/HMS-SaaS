import './NotificationsPage.css';

import { Link } from 'react-router-dom';
import { useState, useEffect } from 'react';
import { apiFetch } from 'src/services/apiClient';
import { DashboardContent } from 'src/layouts/dashboard';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';
import { Card, Chip, Alert, Stack, Button, TableRow, TableBody, TableCell, TableHead, Typography, TableContainer } from '@mui/material';

const pageSize = 20;

function responseMessage(body, fallback) {
  return body?.message || fallback;
}

export default function NotificationsPage() {
  const [filter, setFilter] = useState('all');
  const [page, setPage] = useState(0);
  const [data, setData] = useState({ content: [], totalPages: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    apiFetch(`/api/v1/notifications?page=${page}&size=${pageSize}&unreadOnly=${filter === 'unread'}`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok || body.success === false) throw new Error(responseMessage(body, 'Unable to load notifications.'));
        if (active) setData(body.data || { content: [], totalPages: 0 });
      })
      .catch((failure) => { if (active) { setData({ content: [], totalPages: 0 }); setError(failure.message || 'Unable to load notifications.'); } })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [filter, page, refreshKey]);

  const records = data.content || [];
  const run = async (path, options = {}) => {
    const response = await apiFetch(path, options);
    const body = await response.json().catch(() => ({}));
    if (!response.ok || body.success === false) throw new Error(responseMessage(body, 'Notification action failed.'));
  };
  const markRead = async (id) => {
    try { await run(`/api/v1/notifications/${id}/read`, { method: 'POST' }); setRefreshKey((value) => value + 1); }
    catch (failure) { setError(failure.message || 'Unable to mark notification as read.'); }
  };
  const clearOne = async (id) => {
    try { await run(`/api/v1/notifications/${id}/clear`, { method: 'POST' }); setRefreshKey((value) => value + 1); }
    catch (failure) { setError(failure.message || 'Unable to clear notification.'); }
  };
  const markAllRead = async () => {
    try { await run('/api/v1/notifications/read-all', { method: 'POST' }); setRefreshKey((value) => value + 1); }
    catch (failure) { setError(failure.message || 'Unable to mark notifications as read.'); }
  };
  const clearAll = async () => {
    try { await run('/api/v1/notifications/clear-all', { method: 'POST' }); setRefreshKey((value) => value + 1); }
    catch (failure) { setError(failure.message || 'Unable to clear notifications.'); }
  };

  return (
    <DashboardContent className="hospital-admin-page">
      <Typography variant="h4" sx={{ mb: 3 }}>Notifications</Typography>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
      <Stack direction="row" spacing={1} sx={{ mb: 2 }}>
        <Button variant={filter === 'all' ? 'contained' : 'text'} onClick={() => { setFilter('all'); setPage(0); }}>All</Button>
        <Button variant={filter === 'unread' ? 'contained' : 'text'} onClick={() => { setFilter('unread'); setPage(0); }}>Unread</Button>
        <Button disabled={!records.some((row) => !row.readAt)} onClick={markAllRead}>Mark All as Read</Button>
        <Button color="error" disabled={!records.length} onClick={clearAll}>Clear All</Button>
      </Stack>
      <Card>
        <TableContainer>
          <MinimalsTable>
            <TableHead><TableRow>{['Title', 'Message', 'Event Type', 'Created', 'Read Status', 'Actions'].map((label) => <TableCell key={label}>{label}</TableCell>)}</TableRow></TableHead>
            <TableBody>
              {loading && <TableRow><TableCell colSpan={6}>Loading notifications...</TableCell></TableRow>}
              {!loading && records.map((row) => (
                <TableRow key={row.id}>
                  <TableCell>{row.title || row.eventType || 'Notification'}</TableCell>
                  <TableCell>{row.body || ''}</TableCell>
                  <TableCell>{row.eventType || 'SYSTEM'}</TableCell>
                  <TableCell>{row.createdAt ? new Date(row.createdAt).toLocaleString('en-IN') : '-'}</TableCell>
                  <TableCell><Chip size="small" label={row.readAt ? 'Read' : 'Unread'} color={row.readAt ? 'default' : 'info'} /></TableCell>
                  <TableCell><Stack direction="row" spacing={1}>
                    {!row.readAt && <Button onClick={() => markRead(row.id)}>Mark as Read</Button>}
                    <Button color="error" onClick={() => clearOne(row.id)}>Clear</Button>
                    <Button component={Link} to={row.relatedPath || '/hospital-admin'}>Open Related Record</Button>
                  </Stack></TableCell>
                </TableRow>
              ))}
              {!loading && !records.length && <TableRow><TableCell colSpan={6}>No notifications to display</TableCell></TableRow>}
            </TableBody>
          </MinimalsTable>
        </TableContainer>
        {!loading && data.totalPages > 1 && <Stack direction="row" justifyContent="flex-end" spacing={2} sx={{ p: 2 }}>
          <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Previous</Button>
          <Typography sx={{ alignSelf: 'center' }}>Page {page + 1} of {data.totalPages}</Typography>
          <Button disabled={page + 1 >= data.totalPages} onClick={() => setPage((value) => value + 1)}>Next</Button>
        </Stack>}
      </Card>
    </DashboardContent>
  );
}
