import './PendingTasksReviewPage.css';

import { useEffect, useState } from 'react';

import { Card, Stack, Alert, Button, Dialog, TextField, Typography, DialogTitle, DialogActions, DialogContent } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

import { AuditDetailsDrawer } from '../../components/pending-tasks/AuditDetailsDrawer';
import { StateConflictDialog } from '../../components/pending-tasks/StateConflictDialog';

const categories = ['STAFF_INVITATION', 'ACCESS_REQUEST', 'SHIFT_CHANGE'];
export default function PendingTasksReviewPage() {
  const [revision, setRevision] = useState(0); const [selected, setSelected] = useState(null); const [action, setAction] = useState(''); const [reason, setReason] = useState(''); const [followUpAt, setFollowUpAt] = useState(''); const [replacementTaskId, setReplacementTaskId] = useState(''); const [error, setError] = useState(''); const [conflict, setConflict] = useState(null); const [audit, setAudit] = useState(false);
  const [tasks, setTasks] = useState([]);
  const [session] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem('hms-hospital-admin-auth') || 'null');
    } catch { return null; }
  });
  useEffect(() => {
    if (!session?.accessToken) return;
    fetch(`/api/v1/hospital-admin/pending-tasks`, {
      headers: { Authorization: `Bearer ${session.accessToken}` },
    })
      .then((r) => r.json())
      .then((data) => setTasks(Array.isArray(data) ? data : []))
      .catch(() => setTasks([]));
  }, [session]);
  const closeReview = () => { setSelected(null); setAction(''); setReason(''); setFollowUpAt(''); setReplacementTaskId(''); setError(''); };
  const submit = async () => {
    try {
      setError('');
      const response = await fetch(`/api/v1/hospital-admin/pending-tasks/${selected.id}/review`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${session?.accessToken || ''}` },
        body: JSON.stringify({ action, confirmed: true, reason, followUpAt, replacementTaskId }),
      });
      if (!response.ok) {
        const body = await response.json().catch(() => ({}));
        throw new Error(body.message || 'Review failed.');
      }
      closeReview();
      setRevision((value) => value + 1);
    } catch (failure) {
      setError(failure.message);
    }
  };
  return <DashboardContent key={revision}><Typography variant="h4" sx={{ mb: 2 }}>Pending Tasks Review</Typography>{error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}{categories.map((category) => { const categoryTasks = tasks.filter((task) => task.category === category && !['INVALID', 'RESOLVED'].includes(task.status)); return <Card key={category} sx={{ p: 2, mb: 2 }}><Typography variant="h6">{category.replaceAll('_', ' ')}</Typography>{categoryTasks.length ? categoryTasks.map((task) => <Stack key={task.id} direction="row" justifyContent="space-between" sx={{ py: 1 }}><Typography>{task.title || task.id} · {task.overdue ? 'OVERDUE REVIEW' : task.status}</Typography><Button onClick={() => { closeReview(); setSelected(task); }}>Review</Button></Stack>) : <Typography color="text.secondary">No pending tasks.</Typography>}</Card>; })}<Dialog open={!!selected} onClose={closeReview} fullWidth maxWidth="sm"><DialogTitle>Review Pending Task</DialogTitle><DialogContent><Stack spacing={2} sx={{ pt: 1 }}><Typography>{selected?.title || selected?.id}</Typography><TextField select SelectProps={{ native: true }} label="Action" value={action} onChange={(event) => setAction(event.target.value)}><option value="">Select action</option><option value="ACCEPT">Accept Responsibility</option><option value="INVALID">Mark Invalid / Expired</option><option value="REVIEW">Keep Under Review</option></TextField><TextField required multiline label="Reason" value={reason} onChange={(event) => setReason(event.target.value)} />{action === 'INVALID' && <TextField label="Existing replacement task ID (optional)" value={replacementTaskId} onChange={(event) => setReplacementTaskId(event.target.value)} helperText="Must reference a valid task in this branch and category." />}{action === 'REVIEW' && <TextField type="datetime-local" label="Follow-up date" InputLabelProps={{ shrink: true }} value={followUpAt} onChange={(event) => setFollowUpAt(event.target.value)} />}</Stack></DialogContent><DialogActions><Button onClick={closeReview}>Cancel</Button><Button variant="contained" onClick={submit}>Confirm</Button></DialogActions></Dialog>{conflict && <StateConflictDialog conflict={conflict} onClose={() => setConflict(null)} />}</DashboardContent>;
}
