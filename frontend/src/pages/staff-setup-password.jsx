import { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Box, Alert, Stack, Button, TextField, Typography, CircularProgress } from '@mui/material';

import { apiFetch } from '../services/apiClient';

export function StaffSetupPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const navigate = useNavigate();
  const [invitation, setInvitation] = useState(null);
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);

  useEffect(() => {
    if (!token) {
      setError('Invitation link is missing.');
      return undefined;
    }

    let active = true;
    apiFetch(`/api/v1/staff/invitations/validate?token=${encodeURIComponent(token)}`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!active) return;
        if (!response.ok || body.success === false || !body.data?.valid) {
          setError(body.error?.message || body.message || 'This staff invitation is invalid or expired.');
          return;
        }
        setInvitation(body.data);
      })
      .catch(() => {
        if (active) setError('Unable to load the staff invitation.');
      });

    return () => {
      active = false;
    };
  }, [token]);

  async function handleSubmit(event) {
    event.preventDefault();
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setLoading(true);
    setError('');
    try {
      const response = await apiFetch('/api/v1/staff/invitations/accept', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token, password }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok || body.success === false) {
        throw new Error(body.error?.message || body.message || 'Password setup failed.');
      }
      setSuccess(true);
    } catch (setupError) {
      setError(setupError.message || 'Password setup failed.');
    } finally {
      setLoading(false);
    }
  }

  if (success) {
    return (
      <Box sx={{ width: '100%', textAlign: 'center' }}>
        <Typography variant="h4" gutterBottom>Staff Account Activated</Typography>
        <Typography color="text.secondary" sx={{ mb: 3 }}>
          Your staff account is ready.
        </Typography>
        <Button variant="contained" size="large" fullWidth onClick={() => navigate('/login')}>
          Go to Hospital Login
        </Button>
      </Box>
    );
  }

  return (
    <Box component="form" onSubmit={handleSubmit} sx={{ width: '100%' }}>
      <Stack spacing={2.5}>
        <Box sx={{ textAlign: 'center', mb: 1 }}>
          <Typography variant="h4">Set Staff Password</Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Activate your account for {invitation?.organizationName || 'your hospital'}.
          </Typography>
        </Box>
        {error && <Alert severity="error">{error}</Alert>}
        {!invitation && !error && <CircularProgress sx={{ alignSelf: 'center' }} />}
        {invitation && (
          <>
            <TextField label="Hospital" value={invitation.organizationName || ''} fullWidth slotProps={{ input: { readOnly: true } }} />
            <TextField label="Email" value={invitation.email || ''} fullWidth slotProps={{ input: { readOnly: true } }} />
            <TextField label="Role" value={invitation.roleCode || ''} fullWidth slotProps={{ input: { readOnly: true } }} />
            <TextField
              label="Enter Password"
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
              inputProps={{ minLength: 8, maxLength: 200 }}
              fullWidth
              autoComplete="new-password"
            />
            <TextField
              label="Confirm Password"
              type="password"
              value={confirmPassword}
              onChange={(event) => setConfirmPassword(event.target.value)}
              required
              inputProps={{ minLength: 8, maxLength: 200 }}
              fullWidth
              autoComplete="new-password"
            />
            <Button type="submit" variant="contained" size="large" fullWidth disabled={loading}>
              {loading ? <CircularProgress size={20} color="inherit" /> : 'Set Password'}
            </Button>
          </>
        )}
      </Stack>
    </Box>
  );
}
