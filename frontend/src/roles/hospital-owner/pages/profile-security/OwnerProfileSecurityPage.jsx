import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router-dom';

import { Card, Alert, Stack, Button, TextField, Typography, Breadcrumbs, LinearProgress } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

import { clearOwnerAuth } from '../../services/ownerSession';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { ownerErrorMessage, unwrapOwnerResponse } from '../../services/ownerPortalClient';

export function OwnerProfileSecurityPage() {
  const { api, identity } = useOwnerRuntime();
  const navigate = useNavigate();
  const [draft, setDraft] = useState(null);
  const [password, setPassword] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState(null);
  const request = async (method, path, data) => unwrapOwnerResponse(await api[method](path, data));
  const profileQuery = useQuery({ queryKey: ['owner-profile', identity?.organizationId], queryFn: () => request('get', '/api/v1/me'), enabled: Boolean(api) });
  const sessions = useQuery({ queryKey: ['owner-sessions', identity?.organizationId], queryFn: () => request('get', '/api/v1/auth/sessions'), enabled: Boolean(api) });
  const profile = draft || profileQuery.data;
  const valid = profile?.firstName?.trim() && profile?.lastName?.trim() && /^\S+@\S+\.\S+$/.test(profile?.email || '') && /^\d{10}$/.test(profile?.phone || '');
  const act = async (operation) => {
    setBusy(true); setMessage(null);
    try { await operation(); } catch (error) { setMessage({ severity: 'error', text: ownerErrorMessage(error) }); }
    finally { setBusy(false); }
  };
  const signOut = () => { clearOwnerAuth(); navigate('/hospital-owner/login', { replace: true }); };
  return <DashboardContent>
    <Breadcrumbs sx={{ mb: 2 }}><Typography component={Link} to="/hospital-owner" variant="body2">Hospital Owner</Typography><Typography variant="body2">Profile & Security</Typography></Breadcrumbs>
    <Typography variant="h4">Profile & Security</Typography>
    {message && <Alert severity={message.severity} sx={{ my: 2 }}>{message.text}</Alert>}
    {!api && <Alert severity="warning">Sign in to manage your account.</Alert>}
    {api && profileQuery.isPending && <LinearProgress aria-label="Loading profile" />}
    {profileQuery.isError && <Alert severity="error" action={<Button onClick={() => profileQuery.refetch()}>Retry</Button>}>{ownerErrorMessage(profileQuery.error)}</Alert>}
    <Stack direction={{ xs: 'column', md: 'row' }} gap={2} sx={{ mt: 3 }}>
      <Card component="form" sx={{ p: 3, flex: 1 }} onSubmit={(event) => {
        event.preventDefault(); if (!valid) return;
        act(async () => {
          await request('put', '/api/v1/owner/profile', Object.fromEntries(['firstName', 'middleName', 'lastName', 'email', 'phone'].map((field) => [field, profile[field] ?? ''])));
          await profileQuery.refetch(); setDraft(null); setMessage({ severity: 'success', text: 'Personal information saved.' });
        });
      }}>
        <Typography variant="h6">My Profile</Typography>
        {profile && <>
          {['firstName', 'middleName', 'lastName', 'email', 'phone'].map((field, index) => <TextField key={field} label={['First name', 'Middle name', 'Last name', 'Email', 'Mobile number'][index]} type={field === 'email' ? 'email' : 'text'} required={field !== 'middleName'} disabled={busy} value={profile[field] ?? ''} onChange={(event) => setDraft({ ...profile, [field]: field === 'phone' ? event.target.value.replace(/\D/g, '') : event.target.value })} inputProps={{ maxLength: field === 'phone' ? 10 : field === 'email' ? 255 : 100 }} fullWidth sx={{ mt: 2 }} />)}
          <Typography variant="body2" sx={{ mt: 2 }}>Email is your sign-in address. Contact changes do not perform OTP verification.</Typography>
          <Button type="submit" variant="contained" disabled={busy || !valid || !draft} sx={{ mt: 2 }}>Save Personal Information</Button>
          <Typography sx={{ mt: 2 }}>Roles: {profile.roles?.join(', ')}</Typography>
          <Typography>Organization assignment: {profile.organizationId}</Typography>
          <Typography variant="body2">Roles, organization assignment and access permissions are controlled and read-only.</Typography>
        </>}
      </Card>
      <Card sx={{ p: 3, flex: 1 }}>
        <Typography variant="h6">Account Security</Typography>
        <Stack component="form" gap={2} sx={{ mt: 2 }} onSubmit={(event) => {
          event.preventDefault(); if (!password.currentPassword || password.newPassword.length < 8 || password.newPassword !== password.confirm) return;
          act(async () => { await request('post', '/api/v1/auth/change-password', { currentPassword: password.currentPassword, newPassword: password.newPassword }); signOut(); });
        }}>
          {['currentPassword', 'newPassword', 'confirm'].map((field, index) => <TextField key={field} required type="password" autoComplete={index === 0 ? 'current-password' : 'new-password'} label={['Current password', 'New password', 'Confirm new password'][index]} value={password[field]} disabled={busy || !api} inputProps={{ minLength: index === 0 ? 1 : 8, maxLength: 200 }} onChange={(event) => setPassword({ ...password, [field]: event.target.value })} />)}
          <Typography variant="body2">Use at least 8 characters. Changing your password ends refresh sessions and returns you to sign-in.</Typography>
          <Button type="submit" disabled={busy || !api || !password.currentPassword || password.newPassword.length < 8 || password.newPassword !== password.confirm}>Change password</Button>
        </Stack>
        <Typography variant="h6" sx={{ mt: 3 }}>Active sessions</Typography>
        <Button disabled={busy || !api || sessions.isFetching} onClick={() => sessions.refetch()}>Refresh sessions</Button>
        {api && sessions.isPending && <LinearProgress aria-label="Loading sessions" />}
        {sessions.isError && <Alert severity="error">{ownerErrorMessage(sessions.error)}</Alert>}
        {sessions.data?.length === 0 && <Typography>No active sessions.</Typography>}
        {sessions.data?.map((session) => <Stack key={session.id} sx={{ mt: 2 }} gap={1}>
          <Typography>{session.current ? 'Current session' : 'Session'} - {session.ipAddress || 'Unknown IP'}</Typography>
          <Typography variant="body2">{session.userAgent || 'Unknown device'} - Expires {new Date(session.expiresAt).toLocaleString()}</Typography>
          <Button disabled={busy} onClick={() => act(async () => { await request('delete', `/api/v1/auth/sessions/${session.id}`); if (session.current) signOut(); else await sessions.refetch(); })}>Revoke {session.current ? 'current session (sign out)' : 'session'}</Button>
        </Stack>)}
      </Card>
    </Stack>
  </DashboardContent>;
}
