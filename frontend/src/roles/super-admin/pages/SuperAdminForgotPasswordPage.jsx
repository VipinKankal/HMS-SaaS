import { useState } from 'react';
import Box from '@mui/material/Box';
import Link from '@mui/material/Link';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { Link as RouterLink } from 'react-router-dom';

import { apiFetch } from '../../../services/apiClient';

function SuperAdminForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState('');

  async function submit(event) {
    event.preventDefault();
    if (loading) return;
    setError('');
    setLoading(true);
    try {
      const response = await apiFetch('/api/v1/auth/forgot-password', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email.trim() }),
      });
      if (!response.ok) {
        setError(response.status === 429
          ? 'Too many requests. Please try again later.'
          : 'Unable to process the request. Please try again later.');
        return;
      }
      setSubmitted(true);
    } catch {
      setError('Unable to process the request. Please try again later.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <Box component="form" onSubmit={submit}>
      <Stack spacing={3}>
        <Box>
          <Typography variant="h4">Forgot password</Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Enter your email and we’ll send password reset instructions if an account exists.
          </Typography>
        </Box>
        {submitted && (
          <Alert severity="success">
            If an account exists for this email, password reset instructions have been sent.
          </Alert>
        )}
        {error && <Alert severity="error">{error}</Alert>}
        <TextField
          label="Email address"
          type="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          required
          fullWidth
          inputProps={{ maxLength: 200 }}
          disabled={loading || submitted}
        />
        <Button type="submit" variant="contained" size="large" disabled={loading || submitted}>
          {loading ? 'Sending…' : 'Send reset instructions'}
        </Button>
        <Link component={RouterLink} to="/super-admin/login" underline="hover" align="center">
          Back to Super Admin login
        </Link>
      </Stack>
    </Box>
  );
}

export { SuperAdminForgotPasswordPage };
