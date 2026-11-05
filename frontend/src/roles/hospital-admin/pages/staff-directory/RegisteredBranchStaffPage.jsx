import { useState, useEffect } from 'react';

import { Box, Card, Alert, Stack, Button, MenuItem, TextField, Typography } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { listenHospitalOnboardingEvent } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';
import { readOnboardingSession, ONBOARDING_SESSION_EVENT } from 'src/roles/super-admin/services/onboardingDemoSession';

import { reconcileBranchStaffInvitations, registerIssuedInvitationForRecovery } from '../../services/staffInvitationRecoveryIntegration';
import { listBranchPendingRequests, syncBranchPendingRequests, createBranchPendingRequest } from '../../services/branchPendingRequestsDemoService';
import { editBranchStaff, listBranchStaff, createBranchStaff, returnBranchStaffToDraft, approveBranchStaffReview, submitBranchStaffForReview, issueBranchStaffDemoInvitation, acceptBranchStaffDemoInvitation } from '../../services/branchStaffDemoService';

const roles = ['DOCTOR', 'RECEPTIONIST', 'LABORATORY_STAFF', 'RADIOLOGY_STAFF'];
const blank = { name: '', email: '', role: 'DOCTOR' };
export default function RegisteredBranchStaffPage() {
  const [tick, setTick] = useState(0);
  const [editing, setEditing] = useState(null);
  const [requestCategory, setRequestCategory] = useState('ACCESS_REQUEST');
  const [requestTitle, setRequestTitle] = useState('');
  const [form, setForm] = useState(blank);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  useEffect(() => {
    const update = () => setTick((n) => n + 1);
    const unsubscribe = listenHospitalOnboardingEvent(update);
    window.addEventListener('storage', update);
    window.addEventListener(ONBOARDING_SESSION_EVENT, update);
    return () => { unsubscribe?.(); window.removeEventListener('storage', update); window.removeEventListener(ONBOARDING_SESSION_EVENT, update); };
  }, []);
  const session = readOnboardingSession('HOSPITAL_ADMIN');
  let records = []; let pendingRequests = []; let denied = '';
  try { records = listBranchStaff(session); pendingRequests = listBranchPendingRequests(session); } catch (e) { denied = e.message; }
  function submit(event) {
    event.preventDefault(); setError(''); setMessage('');
    try {
      if (editing) editBranchStaff(session, editing.id, form, editing.version);
      else createBranchStaff(session, form);
      setMessage(editing ? 'Draft updated.' : 'Branch staff draft created. No account or invitation has been activated.');
      setEditing(null); setForm(blank); setTick((n) => n + 1);
    } catch (e) { setError(e.message); }
  }
  function changeStatus(record, action) {
    setError(''); setMessage('');
    try {
      if (action === 'approve') {
        approveBranchStaffReview(session, record.id, record.version);
        setMessage('Review approved. No invitation issued yet.');
      } else if (action === 'invite') {
        issueBranchStaffDemoInvitation(session, record.id, record.version);
        setMessage('Demo invitation issued. No email sent or account provisioned.');
      } else if (action === 'register-recovery') {
        const result = registerIssuedInvitationForRecovery(session, record.id);
        setMessage(result.created ? 'Pending invitation registered for Admin recovery.' : 'Invitation already registered for recovery.');
      } else if (action === 'accept') {
        acceptBranchStaffDemoInvitation(session, record.id, record.invitation?.id, record.email, record.version);
        setMessage('Demo invitation accepted. Real login activation requires backend integration.');
      } else if (action === 'submit') {
        submitBranchStaffForReview(session, record.id, record.version);
        setMessage('Submitted for demo review. No account or invitation was created.');
      } else {
        const reason = window.prompt('Reason for returning to draft (minimum 5 characters):');
        if (reason === null) return;
        returnBranchStaffToDraft(session, record.id, record.version, reason);
        setMessage('Returned to draft with an audit entry.');
      }
      setEditing(null); setForm(blank); setTick((n) => n + 1);
    } catch (e) { setError(e.message); }
  }
  function reconcileInvitations() {
    setError(''); setMessage('');
    try {
      const result = reconcileBranchStaffInvitations(session);
      setMessage(`Recovery synchronized: ${result.created} new, ${result.existing} already registered, ${result.checked} pending invitations checked.`);
      setTick((n) => n + 1);
    } catch (e) { setError(e.message); }
  }
  function createRequest(event) {
    event.preventDefault(); setError(''); setMessage('');
    try { createBranchPendingRequest(session, { category: requestCategory, title: requestTitle }); setRequestTitle(''); setMessage('Branch-scoped demo request saved. Sync to register it for recovery.'); setTick(n => n + 1); }
    catch (e) { setError(e.message); }
  }
  function syncRequests() {
    setError(''); setMessage('');
    try { const result = syncBranchPendingRequests(session); setMessage(`Requests synchronized: ${result.created} new, ${result.existing} existing.`); setTick(n => n + 1); }
    catch (e) { setError(e.message); }
  }
  function select(record) { setEditing(record); setForm({ name: record.name, email: record.email, role: record.role }); setError(''); setMessage(''); }
  return <DashboardContent>
    <Typography variant="h4" sx={{ mb: 2 }}>Branch Staff — Create / Edit</Typography>
    {denied ? <Alert severity="error">Access denied. {denied}</Alert> : <Stack spacing={2}>
      <Alert severity="info">Branch {session.branchId}. Frontend-only staff drafts, isolated from legacy fixed-branch fixtures. Saving a draft does not create a login, send an invitation, or approve access.</Alert>
      {error && <Alert severity="error">{error}</Alert>}{message && <Alert severity="success">{message}</Alert>}
      <Card sx={{ p: 3 }}><Typography variant="h6" sx={{ mb: 2 }}>{editing ? 'Edit staff draft' : 'Create staff draft'}</Typography>
        <Box component="form" onSubmit={submit}><Stack spacing={2}>
          <TextField required label="Full name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} inputProps={{ maxLength: 120 }} />
          <TextField required type="email" label="Email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          <TextField select label="Staff role" value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>{roles.map((role) => <MenuItem key={role} value={role}>{role.replaceAll('_', ' ')}</MenuItem>)}</TextField>
          <Stack direction="row" spacing={1}><Button variant="contained" type="submit">{editing ? 'Save draft changes' : 'Create draft'}</Button>{editing && <Button onClick={() => { setEditing(null); setForm(blank); }}>Cancel</Button>}</Stack>
        </Stack></Box>
      </Card>
      <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" alignItems="center" spacing={1}>
        <Typography variant="h6">Branch staff drafts ({records.length})</Typography>
        <Button variant="outlined" onClick={reconcileInvitations}>Sync pending invitations to recovery</Button>
      </Stack>
      <Card sx={{ p: 3 }}><Typography variant="h6" sx={{ mb: 2 }}>Access Requests & Shift Changes — Demo Recovery Sources</Typography>
        <Alert severity="info" sx={{ mb: 2 }}>These are branch-scoped demo requests, not actual staff access grants or shift approvals.</Alert>
        <Box component="form" onSubmit={createRequest}><Stack spacing={2}>
          <TextField select label="Request category" value={requestCategory} onChange={e => setRequestCategory(e.target.value)}><MenuItem value="ACCESS_REQUEST">Access Request</MenuItem><MenuItem value="SHIFT_CHANGE">Shift Change</MenuItem></TextField>
          <TextField required label="Request description" value={requestTitle} onChange={e => setRequestTitle(e.target.value)} inputProps={{ minLength: 5, maxLength: 160 }} />
          <Stack direction="row" spacing={1}><Button type="submit" variant="contained">Save pending request</Button><Button onClick={syncRequests} variant="outlined">Sync requests to recovery</Button></Stack>
        </Stack></Box>
        <Typography variant="body2" sx={{ mt: 2 }}>Saved requests: {pendingRequests.length}</Typography>
        {pendingRequests.map(r => <Typography variant="body2" key={r.id}>{r.category.replaceAll('_', ' ')} · {r.title} · {r.status} · v{r.version}</Typography>)}
      </Card>
      {records.length === 0 && <Alert severity="info">No branch staff drafts yet.</Alert>}
      {records.map((record) => <Card key={record.id} sx={{ p: 2 }}><Stack direction={{ xs: 'column', sm: 'row' }} alignItems="center" justifyContent="space-between" spacing={1}><Box><Typography fontWeight={600}>{record.name}</Typography><Typography variant="body2">{record.email} · {record.role} · {record.status} · v{record.version}</Typography></Box><Stack direction="row" spacing={1}>
        {record.status === 'DRAFT' && <Button onClick={() => select(record)} variant="outlined">Edit draft</Button>}
        {record.status === 'DRAFT' && <Button onClick={() => changeStatus(record, 'submit')} variant="contained">Submit for review</Button>}
        {record.status === 'PENDING_REVIEW' && <Button onClick={() => changeStatus(record, 'return')} variant="outlined">Return to draft</Button>}
        {record.status === 'PENDING_REVIEW' && <Button onClick={() => changeStatus(record, 'approve')} variant="contained">Approve review</Button>}
        {record.status === 'APPROVED' && <Button onClick={() => changeStatus(record, 'invite')} variant="contained">Issue demo invitation</Button>}
        {record.status === 'INVITED' && <Button onClick={() => changeStatus(record, 'register-recovery')} variant="outlined">Register recovery task</Button>}
        {record.status === 'INVITED' && <Button onClick={() => changeStatus(record, 'accept')} variant="outlined">Simulate recipient acceptance</Button>}
      </Stack></Stack></Card>)}
    </Stack>}
  </DashboardContent>;
}
