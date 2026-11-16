import { useState, useEffect } from 'react';
import { DashboardContent } from 'src/layouts/dashboard';
import { Box, Card, Alert, Stack, Button, MenuItem, TextField, Typography } from '@mui/material';

import { useAdmin } from '../../components/AdminContext';
import { write, directory } from '../../services/adminService';

const roles = ['DOCTOR', 'RECEPTIONIST', 'LABORATORY_STAFF', 'RADIOLOGY_STAFF'];
const blank = { name: '', email: '', role: 'DOCTOR' };
export default function RegisteredBranchStaffPage() {
  const context = useAdmin();
  const [tick, setTick] = useState(0);
  const [editing, setEditing] = useState(null);
  const [requestCategory, setRequestCategory] = useState('ACCESS_REQUEST');
  const [requestTitle, setRequestTitle] = useState('');
  const [form, setForm] = useState(blank);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [records, setRecords] = useState([]);
  const [pendingRequests, setPendingRequests] = useState([]);
  const [denied, setDenied] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (!context.session || !context.branch) {
      setDenied('Sign in with an authorized branch account.');
      return () => {};
    }
    let cancelled = false;
    (async () => {
      try {
        const staff = await directory(context.api, context.session, context.branch);
        if (!cancelled) setRecords(staff);
      } catch (e) {
        if (!cancelled) setDenied(e.message || 'Unable to load branch staff.');
      }
    })();
    return () => { cancelled = true; };
  }, [context.api, context.session, context.branch]);
  function submit(event) {
    event.preventDefault(); setError(''); setMessage('');
    if (!context.session || !context.branch) { setDenied('Sign in with an authorized branch account.'); return; }
    if (busy) return;
    setBusy(true);
    (async () => {
      try {
        const payload = {
          name: form.name.trim(),
          email: form.email.trim().toLowerCase(),
          role: form.role,
          branchId: context.branch.id,
          organizationId: context.session.user.organizationId,
        };
        if (editing) {
          await write(context.api, 'PUT', `/api/v1/staff/${editing.id}`, payload);
          setMessage('Staff record updated.');
        } else {
          await write(context.api, 'POST', '/api/v1/staff', payload);
          setMessage('Branch staff created.');
        }
        setEditing(null); setForm(blank); setTick((n) => n + 1);
      } catch (e) { setError(e.message || 'Unable to save staff record.'); }
      finally { setBusy(false); }
    })();
  }
  function changeStatus(record, action) {
    setError(''); setMessage('');
    if (!context.session || !context.branch) { setDenied('Sign in with an authorized branch account.'); return; }
    setError(`Backend staff ${action} API is not yet available.`);
  }
  function select(record) { setEditing(record); setForm({ name: record.name || '', email: record.email || '', role: record.role || 'DOCTOR' }); setError(''); setMessage(''); }
  return <DashboardContent>
    <Typography variant="h4" sx={{ mb: 2 }}>Branch Staff — Create / Edit</Typography>
    {denied ? <Alert severity="error">Access denied. {denied}</Alert> : <Stack spacing={2}>
      <Alert severity="info">Branch {context.branch?.name || context.branch?.branchId}. Staff records loaded from the backend. Creating or editing staff requires a real backend staff API.</Alert>
      {error && <Alert severity="error">{error}</Alert>}{message && <Alert severity="success">{message}</Alert>}
      <Card sx={{ p: 3 }}><Typography variant="h6" sx={{ mb: 2 }}>{editing ? 'Edit staff' : 'Create staff'}</Typography>
        <Box component="form" onSubmit={submit}><Stack spacing={2}>
          <TextField required label="Full name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} inputProps={{ maxLength: 120 }} disabled={busy} />
          <TextField required type="email" label="Email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} disabled={busy} />
          <TextField select label="Staff role" value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>{roles.map((role) => <MenuItem key={role} value={role}>{role.replaceAll('_', ' ')}</MenuItem>)}</TextField>
          <Stack direction="row" spacing={1}><Button variant="contained" type="submit" disabled={busy}>{editing ? 'Save staff changes' : 'Create staff'}</Button>{editing && <Button onClick={() => { setEditing(null); setForm(blank); }}>Cancel</Button>}</Stack>
        </Stack></Box>
      </Card>
      <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" alignItems="center" spacing={1}>
        <Typography variant="h6">Branch staff ({records.length})</Typography>
      </Stack>
      {records.length === 0 && <Alert severity="info">No branch staff found.</Alert>}
      {records.map((record) => <Card key={record.id} sx={{ p: 2 }}><Stack direction={{ xs: 'column', sm: 'row' }} alignItems="center" justifyContent="space-between" spacing={1}><Box><Typography fontWeight={600}>{record.firstName + ' ' + record.lastName}</Typography><Typography variant="body2">{record.email} · {record.role || 'Not assigned'} · {record.accountStatus || 'Unknown'}</Typography></Box><Stack direction="row" spacing={1}>
        <Button onClick={() => select(record)} variant="outlined">Edit</Button>
        <Button onClick={() => changeStatus(record, 'deactivate')} variant="outlined" color="error">Deactivate</Button>
      </Stack></Stack></Card>)}
    </Stack>}
  </DashboardContent>;
}
