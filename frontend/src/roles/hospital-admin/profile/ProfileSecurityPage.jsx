import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { KeyRound, Laptop, LogOut, ShieldCheck, Smartphone, Trash2, UserRound } from 'lucide-react';
import {
  changeMyPassword,
  disableMfa,
  enableMfa,
  getMe,
  listMySessions,
  logoutAllSessions,
  revokeMySession,
  setupMfa,
} from '../../../api/staff.api';
import { useSession } from '../../../shared/hooks/useSession';
import { formatDateTime } from '../../../shared/utils/utils';
import {
  Badge,
  ConfirmDialog,
  ErrorState,
  Field,
  LoadingState,
  PageHead,
  Panel,
  inputClass,
} from '../../../shared/components/ui';

function ProfileSummary() {
  const me = useQuery({ queryKey: ['hospital-admin', 'me'], queryFn: getMe });
  const { user, roles } = useSession();

  if (me.isLoading) return <LoadingState label="Loading profile…" />;
  if (me.isError) return <ErrorState message={me.error?.message || 'Unable to load your profile.'} onRetry={() => me.refetch()} />;

  const data = me.data || {};
  const displayName = [data.firstName, data.middleName, data.lastName].filter(Boolean).join(' ') || user?.email || 'Administrator';

  return (
    <Panel title="Profile" description="Your account identity on this platform">
      <div className="flex items-center gap-4 px-4 py-4">
        <span className="flex h-14 w-14 shrink-0 items-center justify-center rounded-full bg-blue-600 text-lg font-bold text-white">
          {displayName.charAt(0).toUpperCase()}
        </span>
        <div className="min-w-0">
          <p className="truncate text-base font-bold text-slate-900">{displayName}</p>
          <p className="truncate text-sm text-slate-500">{data.email}</p>
          <div className="mt-1.5 flex flex-wrap gap-1.5">
            {(data.roles || roles || []).map((role) => (
              <Badge key={role} status="SENT">{String(role).replaceAll('_', ' ')}</Badge>
            ))}
          </div>
        </div>
      </div>
      <dl className="grid grid-cols-1 gap-x-6 gap-y-3 border-t border-slate-100 px-4 py-4 sm:grid-cols-2">
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Employee code</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{data.employeeCode || '—'}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Phone</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{data.phone || '—'}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Account status</dt>
          <dd className="mt-0.5"><Badge status={data.status} /></dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Permissions</dt>
          <dd className="mt-0.5 text-sm tabular-nums text-slate-800">{(data.permissions || []).length} granted</dd>
        </div>
      </dl>
    </Panel>
  );
}

function ChangePasswordPanel() {
  const [form, setForm] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);
  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const mutation = useMutation({
    mutationFn: () => changeMyPassword(form.currentPassword, form.newPassword),
    onSuccess: () => {
      setError('');
      setDone(true);
      setForm({ currentPassword: '', newPassword: '', confirm: '' });
    },
    onError: (err) => setError(err?.message || 'Unable to change the password.'),
  });

  const submit = (event) => {
    event.preventDefault();
    setError('');
    setDone(false);
    if (form.newPassword !== form.confirm) {
      setError('The new passwords do not match.');
      return;
    }
    if (form.newPassword.length < 8) {
      setError('The new password must be at least 8 characters.');
      return;
    }
    mutation.mutate();
  };

  return (
    <Panel title="Change password" description="Changing your password revokes all other sessions.">
      <form className="space-y-4 px-4 py-4" onSubmit={submit}>
        {done && (
          <p className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">
            Password changed successfully.
          </p>
        )}
        {error && (
          <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
        )}
        <Field label="Current password" required>
          <input
            required
            type="password"
            autoComplete="current-password"
            value={form.currentPassword}
            onChange={set('currentPassword')}
            className={inputClass}
          />
        </Field>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Field label="New password" required hint="Minimum 8 characters">
            <input
              required
              type="password"
              autoComplete="new-password"
              value={form.newPassword}
              onChange={set('newPassword')}
              className={inputClass}
            />
          </Field>
          <Field label="Confirm new password" required>
            <input
              required
              type="password"
              autoComplete="new-password"
              value={form.confirm}
              onChange={set('confirm')}
              className={inputClass}
            />
          </Field>
        </div>
        <div className="flex justify-end">
          <button
            type="submit"
            disabled={mutation.isPending}
            className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            <KeyRound size={15} />
            {mutation.isPending ? 'Updating…' : 'Update password'}
          </button>
        </div>
      </form>
    </Panel>
  );
}

function MfaPanel() {
  const queryClient = useQueryClient();
  const [setup, setSetup] = useState(null);
  const [code, setCode] = useState('');
  const [error, setError] = useState('');
  const [confirmDisable, setConfirmDisable] = useState(false);

  const setupMutation = useMutation({
    mutationFn: setupMfa,
    onSuccess: (data) => { setError(''); setSetup(data); setCode(''); },
    onError: (err) => setError(err?.message || 'Unable to start MFA setup.'),
  });
  const enableMutation = useMutation({
    mutationFn: () => enableMfa(code),
    onSuccess: () => { setSetup(null); setCode(''); setError(''); queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'me'] }); },
    onError: (err) => setError(err?.message || 'Invalid verification code.'),
  });
  const disableMutation = useMutation({
    mutationFn: () => disableMfa(code),
    onSuccess: () => { setConfirmDisable(false); setCode(''); setError(''); queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'me'] }); },
    onError: (err) => setError(err?.message || 'Unable to disable MFA.'),
  });

  return (
    <Panel title="Multi-factor authentication" description="TOTP-based second factor for your login.">
      <div className="space-y-4 px-4 py-4">
        {error && (
          <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
        )}

        {!setup && (
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="flex items-center gap-2 text-sm text-slate-600">
              <Smartphone size={16} className="text-slate-400" />
              Add a time-based one-time password from your authenticator app.
            </p>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => { setError(''); setupMutation.mutate(); }}
                disabled={setupMutation.isPending}
                className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
              >
                {setupMutation.isPending ? 'Preparing…' : 'Set up MFA'}
              </button>
              <button
                type="button"
                onClick={() => { setError(''); setCode(''); setConfirmDisable(true); }}
                className="rounded-lg border border-red-300 px-4 py-2 text-sm font-semibold text-red-700 hover:bg-red-50"
              >
                Disable MFA
              </button>
            </div>
          </div>
        )}

        {setup && (
          <div className="space-y-3">
            <p className="text-sm text-slate-600">
              Scan this secret in your authenticator app, then enter the 6-digit code to confirm.
            </p>
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
              <p className="break-all font-mono text-xs text-slate-700">{setup.secret}</p>
              {setup.otpauthUri && (
                <p className="mt-1 break-all text-[11px] text-slate-400">{setup.otpauthUri}</p>
              )}
            </div>
            <div className="flex flex-wrap items-end gap-2">
              <Field label="Verification code">
                <input
                  value={code}
                  onChange={(event) => setCode(event.target.value)}
                  inputMode="numeric"
                  maxLength={6}
                  placeholder="123456"
                  className={inputClass + ' w-40'}
                />
              </Field>
              <button
                type="button"
                onClick={() => enableMutation.mutate()}
                disabled={enableMutation.isPending || code.length < 6}
                className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
              >
                {enableMutation.isPending ? 'Verifying…' : 'Enable MFA'}
              </button>
              <button
                type="button"
                onClick={() => { setSetup(null); setCode(''); setError(''); }}
                className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
            </div>
          </div>
        )}
      </div>

      <ConfirmDialog
        open={confirmDisable}
        danger
        title="Disable MFA"
        message="Your account will no longer require a second factor at sign-in. Enter your current TOTP code to confirm."
        confirmLabel="Disable MFA"
        busy={disableMutation.isPending}
        error={error}
        onConfirm={() => disableMutation.mutate()}
        onCancel={() => { if (!disableMutation.isPending) { setConfirmDisable(false); setError(''); } }}
      >
        <Field label="Current TOTP code">
          <input
            value={code}
            onChange={(event) => setCode(event.target.value)}
            inputMode="numeric"
            maxLength={6}
            placeholder="123456"
            className={inputClass}
          />
        </Field>
      </ConfirmDialog>
    </Panel>
  );
}

function SessionsPanel() {
  const queryClient = useQueryClient();
  const [revokeTarget, setRevokeTarget] = useState(null);
  const [confirmAll, setConfirmAll] = useState(false);
  const [error, setError] = useState('');

  const sessions = useQuery({ queryKey: ['hospital-admin', 'sessions'], queryFn: listMySessions });

  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'sessions'] });

  const revokeMutation = useMutation({
    mutationFn: (sessionId) => revokeMySession(sessionId),
    onSuccess: () => { setRevokeTarget(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to revoke the session.'),
  });
  const logoutAllMutation = useMutation({
    mutationFn: logoutAllSessions,
    onSuccess: () => { setConfirmAll(false); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to revoke all sessions.'),
  });

  const rows = sessions.data || [];

  return (
    <Panel
      title="Active sessions"
      description="Server-backed refresh-token sessions for your account"
      actions={
        <button
          type="button"
          onClick={() => { setError(''); setConfirmAll(true); }}
          className="inline-flex items-center gap-1.5 rounded-lg border border-red-300 px-3 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-50"
        >
          <LogOut size={13} />
          Sign out everywhere
        </button>
      }
    >
      {error && !revokeTarget && !confirmAll && (
        <p role="alert" className="mx-4 mt-3 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
      )}
      {sessions.isLoading && <LoadingState label="Loading sessions…" />}
      {sessions.isError && (
        <ErrorState message={sessions.error?.message || 'Unable to load sessions.'} onRetry={() => sessions.refetch()} />
      )}
      {!sessions.isLoading && !sessions.isError && rows.length === 0 && (
        <p className="px-4 py-6 text-center text-sm text-slate-500">No active sessions found.</p>
      )}
      {rows.length > 0 && (
        <ul className="divide-y divide-slate-100">
          {rows.map((session) => (
            <li key={session.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
              <div className="flex min-w-0 items-center gap-3">
                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-500">
                  {/mobile|android|iphone/i.test(session.userAgent || '') ? <Smartphone size={16} /> : <Laptop size={16} />}
                </span>
                <div className="min-w-0">
                  <p className="truncate text-sm font-medium text-slate-800">
                    {session.ipAddress || 'Unknown device'}
                  </p>
                  <p className="truncate text-xs text-slate-500">
                    {(session.userAgent || 'Unknown agent').slice(0, 90)}
                  </p>
                  <p className="text-[11px] text-slate-400">
                    Created {formatDateTime(session.createdAt)} · last used {formatDateTime(session.lastUsedAt)} · expires{' '}
                    {formatDateTime(session.expiresAt)}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => { setError(''); setRevokeTarget(session); }}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                <Trash2 size={12} />
                Revoke
              </button>
            </li>
          ))}
        </ul>
      )}

      <ConfirmDialog
        open={Boolean(revokeTarget)}
        danger
        title="Revoke session"
        message={revokeTarget ? `The session on ${revokeTarget.ipAddress || 'this device'} will be terminated immediately.` : ''}
        confirmLabel="Revoke"
        busy={revokeMutation.isPending}
        error={error}
        onConfirm={() => revokeMutation.mutate(revokeTarget.id)}
        onCancel={() => { if (!revokeMutation.isPending) { setRevokeTarget(null); setError(''); } }}
      />
      <ConfirmDialog
        open={confirmAll}
        danger
        title="Sign out everywhere"
        message="Every session for your account, including this one, will be revoked. You will need to sign in again."
        confirmLabel="Sign out everywhere"
        busy={logoutAllMutation.isPending}
        error={error}
        onConfirm={() => logoutAllMutation.mutate()}
        onCancel={() => { if (!logoutAllMutation.isPending) { setConfirmAll(false); setError(''); } }}
      />
    </Panel>
  );
}

export default function ProfileSecurityPage() {
  return (
    <div className="space-y-5">
      <PageHead
        title="Profile & Security"
        subtitle="Your identity, password, MFA and active sessions."
        actions={
          <span className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-700">
            <ShieldCheck size={14} />
            Session managed
          </span>
        }
      />
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <ProfileSummary />
        <ChangePasswordPanel />
      </div>
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <MfaPanel />
        <SessionsPanel />
      </div>
      <div className="flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-600 shadow-sm">
        <UserRound size={16} className="shrink-0 text-blue-600" />
        Administrative staff management for other accounts lives in the Staff workspace pages.
      </div>
    </div>
  );
}
