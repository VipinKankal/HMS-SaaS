import Box from '@mui/material/Box';
import Link from '@mui/material/Link';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { apiFetch } from 'src/services/apiClient';
import { getPlatformLoginUrl } from 'src/services/hostnameResolver';

function HospitalAdminLoginPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  function clearError() {
    if (error) setError('');
  }

  useEffect(() => {
    try {
      const auth = JSON.parse(localStorage.getItem('hms-hospital-admin-auth') || 'null');
      if (auth?.accessToken && auth.roles?.includes('HOSPITAL_ADMIN')) {
        navigate('/hospital-admin', { replace: true });
      }
    } catch {
      // Keep the public login route available when stored auth is invalid.
    }
  }, [navigate]);

  async function submit(event) {
    event.preventDefault();
    setError('');
    setLoading(true);
    try {
      const response = await apiFetch('/api/v1/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password }),
      });
      const body = await response.json().catch(() => ({}));
      const auth = body.data;
      if (!response.ok) {
        if (response.status === 429) throw new Error('Too many login attempts. Please try again later.');
        if (response.status === 401) throw new Error('Invalid email or password.');
        throw new Error(response.status >= 500
          ? 'The service is temporarily unavailable. Please try again later.'
          : 'Unable to sign in. Please check your details and try again.');
      }
      if (!auth || !Array.isArray(auth.roles)) {
        throw new Error('The sign-in response was invalid. Please try again later.');
      }
      if (!auth.roles.includes('HOSPITAL_ADMIN')) throw new Error('This account is not authorized for Hospital Admin access.');
      localStorage.setItem('hms-hospital-admin-auth', JSON.stringify(auth));
      navigate('/hospital-admin', { replace: true });
    } catch (loginError) {
      setError(loginError.message || 'Login failed');
    } finally {
      setLoading(false);
    }
  }

  return (
    <Box component="form" onSubmit={submit}>
      <Stack spacing={3}>
        <Box>
          <Typography variant="h4">Hospital Admin Login</Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Sign in to manage your hospital administration.
          </Typography>
        </Box>
        {error && <Alert severity="error">{error}</Alert>}
        <TextField label="Email address" type="email" value={email} onChange={(event) => { clearError(); setEmail(event.target.value); }} required fullWidth />
        <TextField label="Password" type="password" value={password} onChange={(event) => { clearError(); setPassword(event.target.value); }} required fullWidth />
        <Button type="submit" variant="contained" size="large" disabled={loading}>
          {loading ? 'Signing in…' : 'Sign in'}
        </Button>
        <Link component="a" href={getPlatformLoginUrl()} underline="hover" align="center">
          Super Admin login
        </Link>
      </Stack>
    </Box>
  );
}

export { HospitalAdminLoginPage };
