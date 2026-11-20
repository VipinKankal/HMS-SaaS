import { useState, useEffect } from 'react';
import { Card, Alert, Stack, Button, Typography } from '@mui/material';

import { apiFetch } from '../../services/apiClient';

export function BranchSetupResume({ branchId, request = apiFetch }) {
  const [setup, setSetup] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [retry, setRetry] = useState(0);
  const path = `/api/v1/branches/${encodeURIComponent(branchId)}/setup`;
  useEffect(() => {
    let live = true;
    setSetup(null); setError('');
    request(path).then(async (response) => {
      const body = await response.json();
      if (!response.ok || !body.data) throw new Error(body.error?.message || body.message || 'Setup access unavailable.');
      if (!['SETUP_PENDING', 'SETUP_COMPLETED'].includes(body.data.setupStatus)) throw new Error('Invalid setup status data.');
      if (live) setSetup(body.data);
    }).catch((failure) => { if (live) setError(failure.message); });
    return () => { live = false; };
  }, [path, request, retry]);
  const complete = async () => {
    setBusy(true); setError('');
    try {
      const response = await request(`${path}/complete`, { method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() },
        body: JSON.stringify({ expectedRevision: setup.expectedRevision }) });
      const body = await response.json();
      if (body.data) setSetup(body.data);
      if (!response.ok) throw new Error(body.error?.message || body.message || 'Setup remains pending.');
    } catch (failure) { setError(failure.message); }
    finally { setBusy(false); }
  };
  return <Card sx={{ p: 3 }}><Stack spacing={2}>
    <Typography variant="h5">Continue Branch Setup</Typography>
    {error && <Alert severity="error">{error}</Alert>}
    {!setup && !error && <Typography>Loading existing branch setup...</Typography>}
    <Button type="button" disabled={busy} onClick={() => setRetry((n) => n + 1)}>Reload setup</Button>
    {setup && <>
      <Typography>Setup: {setup.setupStatus}</Typography>
      <Typography>Invitation recipient role: {setup.recipientRole || 'Not verified'}</Typography>
      {setup.steps.map((step) => <Typography key={step.number}>{step.number}. {step.label}: {step.state}
        {step.requirement ? ` — ${step.requirement}` : ''}</Typography>)}
      <Alert severity="info">Invitation delivery: {setup.deliveryState}. A queued email is not proof of provider acceptance.</Alert>
      <Button type="button" disabled={busy || setup.setupStatus === 'SETUP_COMPLETED'} onClick={complete}>Validate completion</Button>
    </>}
  </Stack></Card>;
}
