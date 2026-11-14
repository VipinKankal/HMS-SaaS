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

import { ownerIdentity, readOwnerAuth, OWNER_AUTH_STORAGE_KEY } from '../services/ownerSession';

function HospitalOwnerLoginPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [hospitalName, setHospitalName] = useState('');

  useEffect(() => {
    if (ownerIdentity(readOwnerAuth())) navigate('/hospital-owner', { replace: true });
  }, [navigate]);

  useEffect(() => {
    let cancelled = false;
    apiFetch('/api/v1/auth/tenant-context')
      .then(async (response) => {
        if (cancelled) return;
        const body = await response.json().catch(() => ({}));
        if (response.ok && body.data && body.data.valid && body.data.hospitalName) {
          setHospitalName(body.data.hospitalName);
        }
      })
      .catch(() => {
        // Tenant context is optional; login page works without it.
      });
    return () => { cancelled = true; };
  }, []);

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
      if (!response.ok) throw new Error(response.status === 401 ? 'Invalid email or password.' : body.message || 'Unable to sign in.');
      if (!ownerIdentity(body.data)) throw new Error('This account is not authorized for Hospital Owner access.');
      localStorage.setItem(OWNER_AUTH_STORAGE_KEY, JSON.stringify(body.data));
      navigate('/hospital-owner', { replace: true });
    } catch (loginError) {
      setError(loginError.message || 'Login failed.');
    } finally {
      setLoading(false);
    }
  }

  return <Box component="form" onSubmit={submit}><Stack spacing={3}>
    <Box>
      <Typography variant="h4">{hospitalName ? hospitalName + ' Hospital' : 'Hospital'} Owner Login</Typography>
      <Typography color="text.secondary" sx={{ mt: 1 }}>Sign in to manage your hospital organization.</Typography>
    </Box>
    {error && <Alert severity="error">{error}</Alert>}
    <TextField label="Email address" type="email" value={email} onChange={(event) => setEmail(event.target.value)} required fullWidth />
    <TextField label="Password" type="password" value={password} onChange={(event) => setPassword(event.target.value)} required fullWidth />
    <Button type="submit" variant="contained" size="large" disabled={loading}>{loading ? 'Signing in…' : 'Sign in'}</Button>
    <Link component="a" href={getPlatformLoginUrl()} underline="hover" align="center">Super Admin login</Link>
  </Stack></Box>;
}

export { HospitalOwnerLoginPage };
