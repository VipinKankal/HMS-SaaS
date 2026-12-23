import { useState } from 'react';
import { Mail, LockKeyhole } from 'lucide-react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Box, Card, Stack, Alert, Button, TextField, CardHeader,
  Typography, CardContent, CircularProgress,
} from '@mui/material';

import { AuthLayout } from '../layouts/auth';
import { apiFetch } from '../services/apiClient';

export function AdminSetupPasswordPage() {
  const [searchParams] = useSearchParams();
  const [token] = useState(searchParams.get('token') || '');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(false);
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await apiFetch('/api/v1/invitations/accept', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          token,
          email,
          password,
          firstName,
          lastName,
          middleName: null,
          phone: null,
        }),
      });
      const data = await res.json();
      if (!res.ok || data.success === false) {
        setError(data.error?.message || data.message || 'Setup failed');
        return;
      }
      setSuccess(true);
    } catch (err) {
      setError(err.message || 'Setup failed');
    } finally {
      setLoading(false);
    }
  };

  if (success) {
    return (
      <AuthLayout>
        <Card sx={{ maxWidth: 400, mx: 'auto', mt: 8 }}>
          <CardContent>
            <CardHeader title="Hospital Admin Account Activated" startIcon={<LockKeyhole />} />
            <Stack spacing={2} sx={{ mt: 2 }}>
              <Typography variant="body2">
                Your Hospital Admin account has been activated successfully.
              </Typography>
              <Button
                variant="contained"
                onClick={() => navigate('/login')}
                fullWidth
                startIcon={<Mail />}
              >
                Go to Admin Login
              </Button>
            </Stack>
          </CardContent>
        </Card>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout>
      <Card sx={{ maxWidth: 400, mx: 'auto', mt: 8 }}>
        <CardContent>
          <CardHeader title="Set Admin Password" startIcon={<LockKeyhole />} />
          {error && <Alert severity="error">{error}</Alert>}
          <form onSubmit={handleSubmit}>
            <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2, mt: 2 }}>
            <TextField
              label="Email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              fullWidth
              autoFocus
            />
            <TextField
              label="First Name"
              value={firstName}
              onChange={(e) => setFirstName(e.target.value)}
              required
              fullWidth
            />
            <TextField
              label="Last Name"
              value={lastName}
              onChange={(e) => setLastName(e.target.value)}
              required
              fullWidth
            />
            <TextField
              label="Password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              fullWidth
            />
            <Button type="submit" variant="contained" fullWidth disabled={loading}>
              {loading ? <CircularProgress size={20} /> : 'Set Password'}
            </Button>
          </Box>
          </form>
        </CardContent>
      </Card>
    </AuthLayout>
  );
}
