import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, KeyRound, Lock, LogOut, Save, ShieldCheck, UserCog } from 'lucide-react';
import {
  changeStaffRole,
  getStaffAccess,
  getStaffProfile,
  getStaffProfessionalDetails,
  getStaffRoleOptions,
  sendStaffPasswordReset,
  setStaffAccessStatus,
  unlockStaffAccount,
  revokeStaffSessions,
  updateStaffProfile,
} from '../../../api/staff.api';
import { formatDateTime } from '../../../shared/utils/utils';
import {
  Badge,
  ConfirmDialog,
  ErrorState,
  Field,
  LoadingState,
  PageHead,
  Panel,
  ProgressBar,
  inputClass,
} from '../../../shared/components/ui';

function SummaryCard({ profile }) {
  return (
    <Panel title="Profile" description="Core employment identity">
      <dl className="grid grid-cols-1 gap-x-6 gap-y-3 px-4 py-4 sm:grid-cols-2">
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Employee code</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{profile.employeeCode || '—'}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Email</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{profile.email}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Phone</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{profile.phone || '—'}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Last login</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{formatDateTime(profile.lastLoginAt)}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Branches</dt>
          <dd className="mt-0.5 text-sm text-slate-800">
            {(profile.branches || []).map((branch) => branch.name).join(', ') || '—'}
          </dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Departments</dt>
          <dd className="mt-0.5 text-sm text-slate-800">
            {(profile.departments || []).map((dept) => dept.name).join(', ') || '—'}
          </dd>
        </div>
        {profile.doctorLevel && (
          <div>
            <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Doctor level</dt>
            <dd className="mt-0.5 text-sm font-medium text-slate-800">{profile.doctorLevel}</dd>
          </div>
        )}
      </dl>
    </Panel>
  );
}

function EditProfileForm({ profile, onSaved }) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState({
    firstName: '',
    middleName: '',
    lastName: '',
    email: '',
    phone: '',
    employeeCode: '',
    employmentStatus: '',
  });
  const [error, setError] = useState('');

  useEffect(() => {
    setForm({
      firstName: profile.firstName || '',
      middleName: profile.middleName || '',
      lastName: profile.lastName || '',
      email: profile.email || '',
      phone: profile.phone || '',
      employeeCode: profile.employeeCode || '',
      employmentStatus: profile.employmentStatus || '',
    });
  }, [profile]);

  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const mutation = useMutation({
    mutationFn: () => updateStaffProfile(profile.id, form),
    onSuccess: (updated) => {
      setError('');
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'profile', profile.id] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'directory'] });
      onSaved?.(updated, form.email.trim().toLowerCase() !== (profile.email || '').toLowerCase());
    },
    onError: (err) => setError(err?.message || 'Unable to update the profile.'),
  });

  return (
    <Panel title="Edit profile" description="Employment-relevant fields only; login identity changes are separate.">
      <form
        className="space-y-4 px-4 py-4"
        onSubmit={(event) => { event.preventDefault(); setError(''); mutation.mutate(); }}
      >
        {error && (
          <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
        )}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Field label="First name" required>
            <input required value={form.firstName} onChange={set('firstName')} className={inputClass} />
          </Field>
          <Field label="Middle name">
            <input value={form.middleName} onChange={set('middleName')} className={inputClass} />
          </Field>
          <Field label="Last name" required>
            <input required value={form.lastName} onChange={set('lastName')} className={inputClass} />
          </Field>
          <Field label="Email" required>
            <input required type="email" value={form.email} onChange={set('email')} className={inputClass} />
          </Field>
          <Field label="Phone">
            <input value={form.phone} onChange={set('phone')} className={inputClass} />
          </Field>
          <Field label="Employee code">
            <input value={form.employeeCode} onChange={set('employeeCode')} className={inputClass} />
          </Field>
          <Field label="Employment status">
            <select value={form.employmentStatus} onChange={set('employmentStatus')} className={inputClass}>
              <option value="">Unchanged</option>
              <option value="ACTIVE">Active</option>
              <option value="ON_LEAVE">On leave</option>
              <option value="TERMINATED">Terminated</option>
              <option value="RESIGNED">Resigned</option>
            </select>
          </Field>
        </div>
        <div className="flex justify-end">
          <button
            type="submit"
            disabled={mutation.isPending}
            className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            <Save size={15} />
            {mutation.isPending ? 'Saving…' : 'Save changes'}
          </button>
        </div>
      </form>
    </Panel>
  );
}

function AccessPanel({ profile, access }) {
  const queryClient = useQueryClient();
  const [dialog, setDialog] = useState(null);
  const [error, setError] = useState('');

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'access', profile.id] });
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'profile', profile.id] });
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'directory'] });
  };

  const statusMutation = useMutation({
    mutationFn: ({ status }) => setStaffAccessStatus(profile.id, status),
    onSuccess: () => { setDialog(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to change the account status.'),
  });
  const unlockMutation = useMutation({
    mutationFn: () => unlockStaffAccount(profile.id),
    onSuccess: () => { setDialog(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to unlock the account.'),
  });
  const resetMutation = useMutation({
    mutationFn: () => sendStaffPasswordReset(profile.id),
    onSuccess: () => { setDialog(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to send the password reset.'),
  });
  const revokeMutation = useMutation({
    mutationFn: () => revokeStaffSessions(profile.id),
    onSuccess: () => { setDialog(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to revoke sessions.'),
  });

  const busy =
    statusMutation.isPending || unlockMutation.isPending || resetMutation.isPending || revokeMutation.isPending;

  const run = () => {
    if (dialog?.action === 'status') statusMutation.mutate({ status: dialog.status });
    if (dialog?.action === 'unlock') unlockMutation.mutate();
    if (dialog?.action === 'reset') resetMutation.mutate();
    if (dialog?.action === 'revoke') revokeMutation.mutate();
  };

  const danger = dialog?.action === 'status' && dialog.status !== 'ACTIVE';

  return (
      <Panel title="Login access" description="Account security state and recovery actions">
      <dl className="grid grid-cols-1 gap-x-6 gap-y-3 px-4 py-4 sm:grid-cols-2">
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Locked</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{access.locked ? 'Yes — unlock required' : 'No'}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">MFA</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{access.mfaEnabled ? 'Enabled' : 'Not enabled'}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Active sessions</dt>
          <dd className="mt-0.5 text-sm tabular-nums text-slate-800">{access.activeSessions}</dd>
        </div>
        <div>
          <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Last login</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{formatDateTime(access.lastLoginAt)}</dd>
        </div>
      </dl>

      {error && (
        <p role="alert" className="mx-4 mb-3 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
      )}

      <div className="flex flex-wrap gap-2 border-t border-slate-100 px-4 py-3">
        {access.accountStatus === 'ACTIVE' && (
          <button
            type="button"
            onClick={() => { setError(''); setDialog({ action: 'status', status: 'SUSPENDED', title: 'Suspend account', message: `${profile.firstName} ${profile.lastName} will be blocked from signing in.` }); }}
            className="rounded-lg border border-orange-300 px-3 py-1.5 text-xs font-semibold text-orange-700 hover:bg-orange-50"
          >
            Suspend
          </button>
        )}
        {(access.accountStatus === 'SUSPENDED' || access.accountStatus === 'DISABLED') && (
          <button
            type="button"
            onClick={() => { setError(''); setDialog({ action: 'status', status: 'ACTIVE', title: 'Reactivate account', message: `${profile.firstName} ${profile.lastName} will be able to sign in again.` }); }}
            className="rounded-lg border border-emerald-300 px-3 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
          >
            Reactivate
          </button>
        )}
        {access.locked && (
          <button
            type="button"
            onClick={() => { setError(''); setDialog({ action: 'unlock', title: 'Unlock account', message: 'Failed-login lockout will be cleared immediately.' }); }}
            className="rounded-lg border border-amber-300 px-3 py-1.5 text-xs font-semibold text-amber-700 hover:bg-amber-50"
          >
            <Lock size={12} className="mr-1 inline" />
            Unlock
          </button>
        )}
        <button
          type="button"
          onClick={() => { setError(''); setDialog({ action: 'reset', title: access.accountStatus === 'PENDING_ACTIVATION' ? 'Resend invitation' : 'Send password reset', message: access.accountStatus === 'PENDING_ACTIVATION' ? 'A fresh account-activation invitation will be emailed to this staff member.' : 'A single-use password reset link will be emailed to this staff member.' }); }}
          className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          <KeyRound size={12} className="mr-1 inline" />
          {access.accountStatus === 'PENDING_ACTIVATION' ? 'Resend invitation' : 'Password reset'}
        </button>
        <button
          type="button"
          onClick={() => { setError(''); setDialog({ action: 'revoke', title: 'Revoke all sessions', message: 'Every active session and access token for this account will be invalidated.', danger: true }); }}
          className="rounded-lg border border-red-300 px-3 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-50"
        >
          <LogOut size={12} className="mr-1 inline" />
          Revoke sessions
        </button>
      </div>

      <ConfirmDialog
        open={Boolean(dialog)}
        title={dialog?.title || ''}
        message={dialog?.message || ''}
        danger={danger || dialog?.danger}
        confirmLabel="Confirm"
        busy={busy}
        error={error}
        onConfirm={run}
        onCancel={() => { if (!busy) { setDialog(null); setError(''); } }}
      />
    </Panel>
  );
}

function RolePanel({ profile }) {
  const queryClient = useQueryClient();
  const [roleCode, setRoleCode] = useState('');
  const [error, setError] = useState('');
  const [confirmOpen, setConfirmOpen] = useState(false);

  const roleOptions = useQuery({ queryKey: ['hospital-admin', 'role-options'], queryFn: getStaffRoleOptions });

  useEffect(() => {
    setRoleCode(profile.roles?.[0]?.code || '');
  }, [profile]);

  const mutation = useMutation({
    mutationFn: () => changeStaffRole(profile.id, roleCode),
    onSuccess: () => {
      setConfirmOpen(false);
      setError('');
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'profile', profile.id] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'directory'] });
    },
    onError: (err) => setError(err?.message || 'Unable to change the role.'),
  });

  const currentRole = profile.roles?.[0]?.code || '';
  const unchanged = !roleCode || roleCode === currentRole;

  return (
    <Panel title="Role" description="Primary role assignment for this staff member">
      <div className="space-y-3 px-4 py-4">
        <Field label="Role">
          <select value={roleCode} onChange={(event) => { setRoleCode(event.target.value); setError(''); }} className={inputClass}>
            <option value="">Select role</option>
            {(roleOptions.data || []).map((role) => (
              <option key={role.code} value={role.code}>{role.name}</option>
            ))}
          </select>
        </Field>
        {error && <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
        <div className="flex justify-end">
          <button
            type="button"
            disabled={unchanged || mutation.isPending}
            onClick={() => { setError(''); setConfirmOpen(true); }}
            className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            <UserCog size={15} />
            Change role
          </button>
        </div>
      </div>
      <ConfirmDialog
        open={confirmOpen}
        title="Change role"
        message={`${profile.firstName} ${profile.lastName} will move from ${
          currentRole ? currentRole.replaceAll('_', ' ') : 'no role'
        } to ${roleCode.replaceAll('_', ' ')}. Effective permissions update on next request.`}
        confirmLabel="Change role"
        busy={mutation.isPending}
        error={error}
        onConfirm={() => mutation.mutate()}
        onCancel={() => { if (!mutation.isPending) { setConfirmOpen(false); setError(''); } }}
      />
    </Panel>
  );
}

function OnboardingProgress({ profile }) {
  const onboarding = profile.onboarding;
  if (!onboarding) return null;
  return (
    <Panel title="Onboarding progress" description="Derived checkpoints from authoritative records">
      <div className="space-y-3 px-4 py-4">
        <ProgressBar percent={onboarding.completionPercent} />
        <ul className="space-y-1.5">
          {(onboarding.checkpoints || []).map((checkpoint) => (
            <li key={checkpoint.key} className="flex items-center justify-between text-sm">
              <span className={checkpoint.completed ? 'text-slate-700' : 'text-slate-500'}>{checkpoint.label}</span>
              <Badge status={checkpoint.completed ? 'COMPLETED' : 'PENDING'}>
                {checkpoint.completed ? 'Done' : 'Pending'}
              </Badge>
            </li>
          ))}
        </ul>
      </div>
    </Panel>
  );
}

function DocumentsSummary({ profile }) {
  const docs = profile.documents;
  if (!docs) return null;
  const items = [
    { label: 'Total documents', value: docs.total },
    { label: 'Verified', value: docs.verified },
    { label: 'Pending verification', value: docs.pendingVerification },
    { label: 'Expired', value: docs.expired },
  ];
  return (
    <Panel title="Documents" description="Staff document metadata summary"
      actions={<Link to="/hospital-admin/documents" className="text-xs font-semibold text-blue-600 hover:underline">Manage</Link>}>
      <dl className="grid grid-cols-2 gap-3 px-4 py-4 sm:grid-cols-4">
        {items.map((item) => (
          <div key={item.label} className="rounded-lg bg-slate-50 p-3">
            <dt className="text-xs font-medium text-slate-500">{item.label}</dt>
            <dd className="mt-0.5 text-lg font-bold tabular-nums text-slate-900">{item.value}</dd>
          </div>
        ))}
      </dl>
    </Panel>
  );
}

export default function StaffProfilePage() {
  const { state } = useLocation();
  const staffId = state?.staffId;
  const [saved, setSaved] = useState('');
  const professional = useQuery({
    queryKey: ['hospital-admin', 'professional-details', staffId],
    queryFn: () => getStaffProfessionalDetails(staffId),
    enabled: Boolean(staffId),
  });

  const profile = useQuery({
    queryKey: ['hospital-admin', 'profile', staffId],
    queryFn: () => getStaffProfile(staffId),
    enabled: Boolean(staffId),
  });
  const access = useQuery({
    queryKey: ['hospital-admin', 'access', staffId],
    queryFn: () => getStaffAccess(staffId),
    enabled: Boolean(staffId),
  });

  if (!staffId) return <ErrorState message="Select a staff member from the directory to view their profile." />;
  if (profile.isLoading) return <LoadingState label="Loading staff profile…" />;
  if (profile.isError) {
    return (
      <ErrorState
        message={profile.error?.message || 'Unable to load this staff profile.'}
        onRetry={() => profile.refetch()}
      />
    );
  }

  const data = profile.data;
  const isDoctor = data.roles?.some((role) => String(role.code).toUpperCase() === 'DOCTOR');
  const staffName = [data.firstName, data.lastName].filter(Boolean).join(' ');

  return (
    <div className="space-y-5">
      <Link
        to="/hospital-admin/directory"
        className="inline-flex items-center gap-1.5 text-sm font-semibold text-slate-500 hover:text-slate-800"
      >
        <ArrowLeft size={15} />
        Back to directory
      </Link>

      <PageHead
        title={<span className="inline-flex items-center gap-2">{`${isDoctor ? 'Dr. ' : ''}${staffName}`}<Badge status={data.accountStatus} /></span>}
        subtitle={`${data.email}${data.employeeCode ? ` · ${data.employeeCode}` : ''}`}
      />

      {saved && (
        <p className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">{saved}</p>
      )}

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <SummaryCard profile={data} />
        <div className="space-y-5">
          {access.isLoading && <LoadingState label="Loading access state…" />}
          {access.isError && <ErrorState message={access.error?.message || 'Unable to load account access.'} onRetry={() => access.refetch()} />}
          {access.data && <AccessPanel profile={data} access={access.data} />}
          <RolePanel profile={data} />
        </div>
      </div>

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <OnboardingProgress profile={data} />
        <DocumentsSummary profile={data} />
      </div>

      {professional.isError && <ErrorState message="Unable to load professional details." onRetry={() => professional.refetch()} />}
      {professional.data?.details && <Panel title="Professional and employment details" description={`Credential status: ${professional.data.credentialStatus}`}>
        <dl className="grid gap-4 p-4 sm:grid-cols-2 lg:grid-cols-3">
          {Object.entries(professional.data.details).filter(([, value]) => value != null && value !== '').map(([key, value]) =>
            <div key={key}><dt className="text-xs text-slate-500">{key.replace(/([A-Z])/g, ' $1')}</dt><dd className="break-words text-sm">{String(value)}</dd></div>)}
        </dl>
      </Panel>}
      <EditProfileForm profile={data} onSaved={(_, emailChanged) => { setSaved(emailChanged ? 'Email updated. A fresh invitation was sent to the new email address.' : 'Profile updated.'); window.setTimeout(() => setSaved(''), 5000); }} />

      <div className="flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-600 shadow-sm">
        <ShieldCheck size={16} className="shrink-0 text-emerald-600" />
        Branch isolation is enforced server-side on every action for this profile.
      </div>
    </div>
  );
}
