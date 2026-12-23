import { useState } from 'react';
import { useSearchParams, Link as RouterLink } from 'react-router-dom';
import { Box, Link, Alert, Stack, Button, TextField, Typography } from '@mui/material';

import { apiFetch } from '../services/apiClient';

export function PasswordResetPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [complete, setComplete] = useState(false);
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setBusy(true);
    setError('');
    try {
      const response = await apiFetch('/api/v1/auth/reset-password', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token, newPassword: password }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok || body.success === false) {
        setError(body.error?.message || body.message || 'Unable to reset your password. Request a new link.');
        return;
      }
      setPassword('');
      setConfirmPassword('');
      setComplete(true);
    } catch {
      setError('Unable to reset your password. Please try again.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <Box sx={{ width: '100%' }}>
      <Stack spacing={3}>
        <Box>
          <Typography variant="h4">{complete ? 'Password reset complete' : 'Create a new password'}</Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            {complete
              ? 'You can now sign in with your new password.'
              : 'Choose a new password for your platform account.'}
          </Typography>
        </Box>
        {error && <Alert severity="error">{error}</Alert>}
        {!token && !complete && (
          <Alert severity="error">This reset link is invalid or missing. Request a new reset link.</Alert>
        )}
        {!complete && Boolean(token) && (
          <Box component="form" onSubmit={submit}>
            <Stack spacing={2.5}>
              <TextField
                label="New password"
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
                inputProps={{ minLength: 8, maxLength: 200 }}
                autoComplete="new-password"
                fullWidth
              />
              <TextField
                label="Confirm new password"
                type="password"
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
                required
                autoComplete="new-password"
                fullWidth
              />
              <Button type="submit" variant="contained" size="large" disabled={busy}>
                {busy ? 'Resetting...' : 'Reset password'}
              </Button>
            </Stack>
          </Box>
        )}
        <Link component={RouterLink} to={complete ? '/super-admin/login' : '/super-admin/forgot-password'}>
          {complete ? 'Return to Super Admin login' : 'Request a new reset link'}
        </Link>
      </Stack>
    </Box>
  );
}
