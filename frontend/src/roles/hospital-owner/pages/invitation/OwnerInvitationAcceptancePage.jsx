import { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Box, Alert, Stack, Button, TextField, Typography } from '@mui/material';

import { AuthLayout } from '../../../../layouts/auth';
import { setAuth } from '../../../../services/sessionManager';
import { apiUrl, apiFetch } from '../../../../services/apiClient';
import { OWNER_AUTH_STORAGE_KEY } from '../../services/ownerSession';

export function OwnerInvitationAcceptancePage() {
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const token = search.get('token') || '';
  const invitationType = search.get('type') || '';
  const [invitation, setInvitation] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [validating, setValidating] = useState(true);
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  useEffect(() => {
    if (!token) {
      setError('This Owner invitation is invalid or unavailable.');
      setValidating(false);
      return undefined;
    }
    let active = true;
    apiFetch(`/api/v1/invitations/validate?token=${encodeURIComponent(token)}`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!active) return;
        setValidating(false);
        const expectedRole = invitationType === 'admin' ? 'HOSPITAL_ADMIN' : 'HOSPITAL_OWNER';
        if (!response.ok || !body.data?.valid || body.data.roleCode !== expectedRole) {
          setError(body.data?.status === 'EXPIRED' ? 'This invitation has expired.' : body.message || 'This invitation is invalid or unavailable.');
          return;
        }
        setInvitation(body.data);
      })
      .catch((failure) => { if (active) { setValidating(false); setError(failure.message || 'Unable to validate the invitation.'); } });
    return () => { active = false; };
  }, [token, invitationType]);

  async function accept(event) {
    event.preventDefault();
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }
    const [firstName, ...remainingName] = (invitation?.ownerName || '').trim().split(/\s+/);
    if (!firstName) {
      setError('Owner name is missing from the invitation.');
      return;
    }
    setError('');
    setLoading(true);
    try {
      const acceptResponse = await apiFetch('/api/v1/invitations/accept', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token, email: invitation.email, firstName, lastName: remainingName.join(' '), password }),
      });
      const acceptBody = await acceptResponse.json().catch(() => ({}));
      if (!acceptResponse.ok) throw new Error(acceptBody.message || 'Unable to complete account setup.');
      const loginResponse = await apiFetch(apiUrl('/api/v1/auth/login'), {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: invitation.email, password }),
      });
      const loginBody = await loginResponse.json().catch(() => ({}));
      if (!loginResponse.ok) throw new Error(loginBody.message || 'Unable to sign in after account setup.');
      const expectedRole = invitationType === 'admin' ? 'HOSPITAL_ADMIN' : 'HOSPITAL_OWNER';
      if (!loginBody.data?.roles?.includes(expectedRole) || !loginBody.data.organization?.id) {
        throw new Error(`This account is not authorized for ${expectedRole === 'HOSPITAL_ADMIN' ? 'Hospital Admin' : 'Hospital Owner'} access.`);
      }
      setAuth(expectedRole === 'HOSPITAL_ADMIN' ? 'hms-hospital-admin-auth' : OWNER_AUTH_STORAGE_KEY, loginBody.data);
      navigate(expectedRole === 'HOSPITAL_ADMIN' ? '/hospital-admin' : '/hospital-owner', { replace: true });
    } catch (setupError) {
      setError(setupError.message || 'Account setup failed.');
    } finally {
      setLoading(false);
    }
  }

  return <AuthLayout>
    {validating ? <Typography>Validating invitation...</Typography> : !invitation ?
      <Alert severity="error">{error || 'This Owner invitation is invalid or unavailable.'}</Alert> :
      <Box component="form" onSubmit={accept} sx={{ width: '100%' }}>
        <Stack spacing={2.5}>
          <Box sx={{ textAlign: 'center', mb: 1 }}>
            <Typography variant="h4">Set Owner Password</Typography>
            <Typography color="text.secondary" sx={{ mt: 1 }}>Secure your account for {invitation.organizationName}.</Typography>
          </Box>
          {error && <Alert severity="error">{error}</Alert>}
          <TextField fullWidth label="Full Name" value={invitation.ownerName || ''} slotProps={{ input: { readOnly: true } }} />
          <TextField fullWidth label="Default Email" type="email" value={invitation.email || ''} slotProps={{ input: { readOnly: true } }} />
          <TextField fullWidth required label="Enter Password" type="password" value={password}
            onChange={(event) => setPassword(event.target.value)} autoComplete="new-password" />
          <TextField fullWidth required label="Confirm Password" type="password" value={confirmPassword}
            onChange={(event) => setConfirmPassword(event.target.value)} autoComplete="new-password" />
          <Button type="submit" variant="contained" size="large" disabled={loading || !invitation.ownerName} fullWidth>
            {loading ? 'Setting password...' : 'Set Password'}
          </Button>
        </Stack>
      </Box>}
  </AuthLayout>;
}
