import Box from '@mui/material/Box';
import Link from '@mui/material/Link';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import { Eye, EyeOff } from 'lucide-react';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import IconButton from '@mui/material/IconButton';
import { useRef, useState, useEffect } from 'react';
import InputAdornment from '@mui/material/InputAdornment';
import { useNavigate, Link as RouterLink } from 'react-router-dom';

import { apiFetch } from '../../../services/apiClient';
import { getTenantContext } from '../../../services/tenantContext';
import { replaceHospitalAuth, setHospitalRoleAuth } from '../../../services/sessionManager';

const ROLE_DASHBOARD_MAP = {
  HOSPITAL_OWNER: '/hospital-owner',
  HOSPITAL_ADMIN: '/hospital-admin',
  DOCTOR: '/doctor',
  RECEPTIONIST: '/receptionist',
  LABORATORY_STAFF: '/laboratory/worklist',
  RADIOLOGY_STAFF: '/radiology',
};

function HospitalLoginPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [hospitalName, setHospitalName] = useState('');
  const [roles, setRoles] = useState([]);
  const [pendingAuth, setPendingAuth] = useState(null);
  const [showRoleSelection, setShowRoleSelection] = useState(false);
  const loginAttempt = useRef(0);

  useEffect(() => {
    let cancelled = false;
    getTenantContext()
      .then(({ ok, body }) => {
        if (cancelled) return;
        if (ok && body.data && body.data.valid && body.data.hospitalName) {
          setHospitalName(body.data.hospitalName);
        }
      })
      .catch(() => {
        // Tenant context is optional.
      });
    return () => {
      cancelled = true;
    };
  }, []);

  async function submit(event) {
    event.preventDefault();
    const attempt = ++loginAttempt.current;
    setError('');
    setLoading(true);
    try {
      const response = await apiFetch('/api/v1/auth/login', {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          'X-HMS-Refresh-Protocol': 'session-v2',
        },
        body: JSON.stringify({ email, password }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) {
        const retryAfter = Number(response.headers.get('Retry-After'));
        if (response.status === 429 && Number.isFinite(retryAfter) && retryAfter > 0) {
          const minutes = Math.max(1, Math.ceil(retryAfter / 60));
          throw new Error(
            `Account temporarily locked. Try again in about ${minutes} minute${minutes === 1 ? '' : 's'}, or use Forgot Password.`
          );
        }
        throw new Error(
          response.status === 401
            ? 'Invalid email or password.'
            : body.message || 'Unable to sign in.'
        );
      }
      const sessionId = response.headers.get('X-HMS-Refresh-Session-Id');
      const auth = { ...body.data, sessionId, sessionProtocol: 'session-v2' };
      if (!auth.accessToken || !sessionId || !Array.isArray(auth.roles)) {
        throw new Error('Invalid sign-in response.');
      }
      const hospitalRoles = auth.roles.filter((r) =>
        [
          'HOSPITAL_OWNER',
          'HOSPITAL_ADMIN',
          'DOCTOR',
          'RECEPTIONIST',
          'LABORATORY_STAFF',
          'RADIOLOGY_STAFF',
        ].includes(r)
      );
      if (hospitalRoles.length === 0)
        throw new Error('This account is not authorized for hospital access.');
      if (attempt !== loginAttempt.current) return;
      await replaceHospitalAuth(auth.sessionId);
      if (attempt !== loginAttempt.current) return;
      setPendingAuth(auth);
      setRoles(hospitalRoles);
      if (hospitalRoles.length === 1) {
        activateRoleSession(hospitalRoles[0], auth);
        navigate(ROLE_DASHBOARD_MAP[hospitalRoles[0]], { replace: true });
      } else {
        setShowRoleSelection(true);
      }
    } catch (loginError) {
      if (attempt === loginAttempt.current) setError(loginError.message || 'Login failed.');
    } finally {
      if (attempt === loginAttempt.current) setLoading(false);
    }
  }

  function selectRole(role) {
    if (pendingAuth && pendingAuth.roles.includes(role)) {
      activateRoleSession(role, pendingAuth);
      setPendingAuth(null);
      navigate(ROLE_DASHBOARD_MAP[role], { replace: true });
    }
  }

  function activateRoleSession(role, auth) {
    setHospitalRoleAuth(role, auth);
  }

  if (showRoleSelection) {
    return (
      <Box component="form" onSubmit={submit}>
        <Stack spacing={3}>
          <Box>
            <Typography variant="h4">
              {hospitalName ? hospitalName + ' Hospital' : 'Hospital'} Login
            </Typography>
            <Typography color="text.secondary" sx={{ mt: 1 }}>
              Select your role to continue.
            </Typography>
          </Box>
          {error && <Alert severity="error">{error}</Alert>}
          <Stack spacing={2}>
            {roles.map((role) => (
              <Button key={role} variant="contained" fullWidth onClick={() => selectRole(role)}>
                {role}
              </Button>
            ))}
          </Stack>
        </Stack>
      </Box>
    );
  }

  return (
    <Box component="form" onSubmit={submit}>
      <Stack spacing={3}>
        <Box>
          <Typography variant="h4">
            {hospitalName ? hospitalName + ' Hospital' : 'Hospital'} Login
          </Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Sign in with your hospital account.
          </Typography>
        </Box>
        {error && <Alert severity="error">{error}</Alert>}
        <TextField
          label="Registered Email"
          type="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          required
          fullWidth
          autoComplete="username"
        />
        <TextField
          label="Password"
          type={showPassword ? 'text' : 'password'}
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          required
          fullWidth
          autoComplete="current-password"
          slotProps={{
            input: {
              endAdornment: (
                <InputAdornment position="end">
                  <IconButton
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    onClick={() => setShowPassword((current) => !current)}
                    edge="end"
                  >
                    {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                  </IconButton>
                </InputAdornment>
              ),
            },
          }}
        />
        <Link
          component={RouterLink}
          to="/forgot-password"
          underline="hover"
          sx={{ alignSelf: 'flex-end' }}
        >
          Forgot Password?
        </Link>
        <Button type="submit" variant="contained" size="large" disabled={loading}>
          {loading ? 'Signing in…' : 'Sign in'}
        </Button>
      </Stack>
    </Box>
  );
}

export { HospitalLoginPage };
