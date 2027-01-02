import { useState } from 'react';
import { Box, Alert, Stack, Button, TextField, Typography } from '@mui/material';

import { apiFetch } from '../../../services/apiClient';
import { getSessionManager } from '../../../services/sessionManager';

const SESSION_ID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function HospitalSessionRecoveryEnrollmentPage({ role }) {
  const sessionRole = {
    LABORATORY_STAFF: 'LABORATORY',
    RADIOLOGY_STAFF: 'RADIOLOGY',
  }[role] || role;
  const auth = getSessionManager(sessionRole).getAuth();
  const sessionId = auth?.sessionId;
  const email = auth?.user?.email?.trim();
  const eligible = auth?.sessionProtocol === 'session-v2'
    && SESSION_ID_PATTERN.test(sessionId || '')
    && Boolean(email)
    && role !== 'SUPER_ADMIN';
  const [step, setStep] = useState('request');
  const [otp, setOtp] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function requestOtp(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const response = await apiFetch('/api/v1/auth/forgot-password', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email }),
      });
      if (!response.ok) throw new Error('request-failed');
      setOtp('');
      setStep('verify');
    } catch {
      setError('Unable to send a verification code. Please try again.');
    } finally {
      setBusy(false);
    }
  }

  async function verifyOtp(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const response = await apiFetch('/api/v1/auth/verify-reset-otp', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-HMS-Refresh-Session-Id': sessionId,
        },
        body: JSON.stringify({ email, otp }),
      });
      if (!response.ok) throw new Error('verification-failed');
      setOtp('');
      setStep('complete');
    } catch {
      setError('The code could not be verified. Please request a new code or try again.');
    } finally {
      setBusy(false);
    }
  }

  if (!eligible) {
    return <Alert severity="error">Browser recovery enrollment requires an authenticated Hospital V2 session.</Alert>;
  }

  return (
    <Box sx={{ maxWidth: 520, mx: 'auto', p: 3 }}>
      <Stack spacing={2.5}>
        <Box>
          <Typography variant="h4">Browser session recovery</Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Verify your hospital account to enable recovery for this browser session.
          </Typography>
        </Box>
        {error && <Alert severity="error">{error}</Alert>}
        {step === 'request' && (
          <Box component="form" onSubmit={requestOtp}>
            <Stack spacing={2}>
              <Typography>A verification code will be sent to {email}.</Typography>
              <Button type="submit" variant="contained" disabled={busy}>
                {busy ? 'Sending...' : 'Send verification code'}
              </Button>
            </Stack>
          </Box>
        )}
        {step === 'verify' && (
          <Box component="form" onSubmit={verifyOtp}>
            <Stack spacing={2}>
              <TextField
                label="6-digit verification code"
                value={otp}
                onChange={(event) => setOtp(event.target.value.replace(/\D/g, '').slice(0, 6))}
                inputProps={{ inputMode: 'numeric', pattern: '[0-9]{6}', maxLength: 6, autoComplete: 'one-time-code' }}
                required
                fullWidth
              />
              <Button type="submit" variant="contained" disabled={busy || otp.length !== 6}>
                {busy ? 'Verifying...' : 'Verify and enable recovery'}
              </Button>
              <Button type="button" onClick={requestOtp} disabled={busy}>
                Send a new verification code
              </Button>
            </Stack>
          </Box>
        )}
        {step === 'complete' && (
          <Alert severity="success">
            Browser recovery is enabled for this session. The recovery credential is managed securely by your browser.
          </Alert>
        )}
      </Stack>
    </Box>
  );
}
