import { useState, useEffect, useCallback } from 'react';
import {
  Card, Alert, Stack, Button, Dialog, TextField, Typography,
  CardContent, DialogTitle, DialogActions, DialogContent,
} from '@mui/material';

import { apiFetch } from '../../../../../services/apiClient';
import { DashboardContent } from '../../../../../layouts/dashboard';

export function HospitalUrlControls({ hospitalId, showHistory = false }) {
  const [url, setUrl] = useState(null);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [dialog, setDialog] = useState(null);
  const [slug, setSlug] = useState('');
  const base = `/api/v1/super-admin/hospitals/${hospitalId}/url`;

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    setUrl(null);
    setHistory([]);
    try {
      const response = await apiFetch(base);
      const body = await response.json();
      if (!response.ok) throw new Error(body.error?.message || body.message || 'Unable to load hospital URL.');
      setUrl(body.data);
      if (showHistory) {
        const historyResponse = await apiFetch(`${base}/history`);
        const historyBody = await historyResponse.json();
        if (!historyResponse.ok) throw new Error(historyBody.error?.message || 'Unable to load URL history.');
        setHistory(historyBody.data || []);
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [base, showHistory]);

  useEffect(() => { load(); }, [load]);

  const changeLock = async () => {
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      const action = url.status === 'LOCKED' ? 'unlock' : 'lock';
      const response = await apiFetch(`${base}/${action}`, {
        method: 'POST', headers: { 'Idempotency-Key': crypto.randomUUID() },
      });
      const body = await response.json();
      if (!response.ok) throw new Error(body.error?.message || body.message || `Unable to ${action} URL.`);
      setDialog(null);
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const reserve = async (event) => {
    event.preventDefault();
    if (busy) return;
    setBusy(true); setError('');
    try {
      const response = await apiFetch(base, { method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ urlSlug: slug.trim() }) });
      const body = await response.json();
      if (!response.ok) throw new Error(body.error?.message || body.message || 'Unable to reserve URL.');
      setDialog(null); await load();
    } catch (err) { setError(err.message); }
    finally { setBusy(false); }
  };

  return (
    <Stack spacing={2}>
      <Typography variant="subtitle1">Hospital URL</Typography>
      {error && <Alert severity="error">{error}</Alert>}
      {loading ? <Typography>Loading hospital URL...</Typography> : (
        <>
          <Typography>{url?.fullUrl || 'No URL reserved.'}</Typography>
          {url && <Typography>Status: {url.status}</Typography>}
          <Stack direction="row" spacing={1}>
            <Button type="button" disabled={!url || busy} onClick={() => setDialog('edit')}>Edit URL</Button>
            <Button type="button" disabled={!url || busy} onClick={() => setDialog('lock')}>Lock URL</Button>
          </Stack>
          {showHistory && !url && <Button type="button" onClick={() => setDialog('reserve')}>Reserve URL</Button>}
        </>
      )}
      <Dialog open={dialog !== null} onClose={() => { if (!busy) setDialog(null); }}>
        <DialogTitle>{dialog === 'reserve' ? 'Reserve Hospital URL' : dialog === 'edit' ? 'Edit Hospital URL' : 'Hospital URL lock'}</DialogTitle>
        <DialogContent>
          {dialog === 'reserve' ? (
            <form id="hospital-url-reserve" onSubmit={reserve}>
              <TextField required label="Hospital slug" value={slug} onChange={(event) => setSlug(event.target.value)}
                helperText="Use the hospital's assigned slug. The server derives its URL." />
            </form>
          ) : dialog === 'edit' ? (
            <Alert severity="warning">URL editing is unavailable until retired slugs can be reserved reliably. No changes have been made.</Alert>
          ) : (
            <Typography>{url?.status === 'LOCKED'
              ? 'Unlock this URL? Main Branch setup must be complete before access can be restored.'
              : 'Lock this URL to prevent hospital portal access?'}</Typography>
          )}
          {error && <Alert severity="error">{error}</Alert>}
        </DialogContent>
        <DialogActions>
          <Button type="button" disabled={busy} onClick={() => setDialog(null)}>Close</Button>
          {dialog === 'reserve' && <Button type="submit" form="hospital-url-reserve" disabled={busy || !slug.trim()}>Reserve URL</Button>}
          {dialog === 'lock' && <Button type="button" disabled={busy} onClick={changeLock}>
            {url?.status === 'LOCKED' ? 'Unlock URL' : 'Confirm lock'}
          </Button>}
        </DialogActions>
      </Dialog>
      {showHistory && history.length > 0 && <Stack spacing={1}>
        <Typography variant="h6">URL History</Typography>
        {history.map((entry) => <Typography key={entry.id} variant="body2">
          {entry.action}: {entry.oldStatus || '-'} ? {entry.newStatus} · {entry.actorId || '-'} · {entry.createdAt || '-'}
        </Typography>)}
      </Stack>}
    </Stack>
  );
}

export function HospitalUrlPage({ params }) {
  return <DashboardContent>
    <Typography variant="h6" component="h1" sx={{ mb: 3 }}>Private Hospital URL</Typography>
    <Card><CardContent><HospitalUrlControls key={params.hospitalId} hospitalId={params.hospitalId} showHistory /></CardContent></Card>
  </DashboardContent>;
}
