import { useState, useEffect } from 'react';
import { DashboardContent } from 'src/layouts/dashboard';
import { apiUrl, apiFetch } from 'src/services/apiClient';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Box, Card, Alert, Stack, Button, TextField, Typography } from '@mui/material';
import { OWNER_AUTH_STORAGE_KEY } from 'src/roles/hospital-owner/services/ownerSession';

export function OwnerInvitationAcceptancePage() {
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const token = search.get('token') || '';
  const email = search.get('email') || '';
  const [hospital, setHospital] = useState(null);
  const [invitation, setInvitation] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [form, setForm] = useState({ firstName: '', lastName: '', password: '', email });

  useEffect(() => {
    let active = true;
    if (!token) {
      setError('This Owner invitation is invalid or unavailable.');
      return undefined;
    }
    setLoading(true);
    apiFetch(`/api/v1/invitations/validate?token=${encodeURIComponent(token)}`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!active) return;
        setLoading(false);
        if (!response.ok || !body.success || !body.data?.valid) {
          setError(body.data?.status === 'EXPIRED'
            ? 'This invitation has expired.'
            : body.message || 'This invitation is invalid or unavailable.');
          return;
        }
        const data = body.data;
        setInvitation({
          id: token,
          email: data.email,
          expiresAt: data.expiresAt,
          status: data.status,
          roleCode: data.roleCode,
          branchId: data.branchId,
        });
        setHospital({
          id: data.organizationId,
          hospitalName: data.organizationName,
          organizationId: data.organizationId,
        });
        setForm((current) => ({ ...current, email: data.email || email }));
      })
      .catch((failure) => {
        if (active) {
          setLoading(false);
          setError(failure.message || 'Unable to validate the invitation.');
        }
      });
    return () => { active = false; };
  }, [token, email]);

  const accept = async (event) => {
    event.preventDefault();
    setError('');
    setLoading(true);
    try {
      const acceptResponse = await apiFetch('/api/v1/invitations/accept', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          token, email: form.email, firstName: form.firstName, lastName: form.lastName, password: form.password,
        }),
      });
      const acceptBody = await acceptResponse.json().catch(() => ({}));
      if (!acceptResponse.ok) throw new Error(acceptBody.message || 'Unable to complete account setup.');
      const loginResponse = await apiFetch(apiUrl('/api/v1/auth/login'), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: form.email, password: form.password }),
      });
      const loginBody = await loginResponse.json().catch(() => ({}));
      if (!loginResponse.ok) throw new Error(loginBody.message || 'Unable to sign in after account setup.');
      if (!loginBody.data || !loginBody.data.roles?.includes('HOSPITAL_OWNER') || !loginBody.data.organization?.id) {
        throw new Error('This account is not authorized for Hospital Owner access.');
      }
      localStorage.setItem(OWNER_AUTH_STORAGE_KEY, JSON.stringify(loginBody.data));
      setLoading(false);
      navigate('/hospital-owner', { replace: true });
    } catch (setupError) {
      setLoading(false);
      setError(setupError.message || 'Account setup failed.');
    }
  };

  if (loading) {
    return <DashboardContent maxWidth="sm"><Card sx={{ p: 4 }}><Typography>Validating invitation…</Typography></Card></DashboardContent>;
  }
  if (!hospital || !invitation) {
    return <DashboardContent maxWidth="sm"><Card sx={{ p: 3 }}><Alert severity="error">{error || 'This Owner invitation is invalid or unavailable.'}</Alert></Card></DashboardContent>;
  }
  return (
    <DashboardContent maxWidth="sm"><Card sx={{ p: 3 }}><Stack spacing={2}>
      <Typography variant="h4">Hospital Owner Invitation</Typography>
      <Typography color="text.secondary">Set your password to activate your Hospital Owner account for {hospital.hospitalName}.</Typography>
      <Typography>{hospital.hospitalName} · {hospital.organizationId}</Typography>
      <Typography variant="body2">Invitation for {invitation.email} · Role: {invitation.roleCode} · Expires {new Date(invitation.expiresAt).toLocaleString('en-IN')}</Typography>
      <Typography variant="body2">Invitation status: {invitation.status}</Typography>
      {error && <Alert severity="error">{error}</Alert>}
      <Box component="form" onSubmit={accept} sx={{ display: 'flex', flexDirection: 'column', gap: 1.5 }}>
        <TextField
          fullWidth required label="Email address" type="email" value={form.email}
          onChange={(event) => setForm((current) => ({ ...current, email: event.target.value }))}
        />
        <TextField fullWidth required label="First name" value={form.firstName}
          onChange={(event) => setForm((current) => ({ ...current, firstName: event.target.value }))} />
        <TextField fullWidth required label="Last name" value={form.lastName}
          onChange={(event) => setForm((current) => ({ ...current, lastName: event.target.value }))} />
        <TextField fullWidth required label="Password" type="password" value={form.password}
          onChange={(event) => setForm((current) => ({ ...current, password: event.target.value }))} />
        <Button type="submit" variant="contained" size="large" disabled={loading}>
          {loading ? 'Setting up account…' : 'Complete Account Setup'}
        </Button>
      </Box>
    </Stack></Card></DashboardContent>
  );
}
