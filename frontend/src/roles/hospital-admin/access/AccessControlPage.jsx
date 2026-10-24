import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { KeyRound, Lock, LogOut, RefreshCw, Search, ShieldCheck } from 'lucide-react';
import {
  getStaffAccess,
  getStaffDirectory,
  sendStaffPasswordReset,
  setStaffAccessStatus,
  unlockStaffAccount,
  revokeStaffSessions,
} from '../../../api/staff.api';
import {
  Badge,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  LoadingState,
  PageHead,
  Pagination,
  Panel,
  inputClass,
} from '../../../shared/components/ui';

const SIZE = 10;

export default function AccessControlPage() {
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [accountStatus, setAccountStatus] = useState('');
  const [page, setPage] = useState(0);
  const [target, setTarget] = useState(null);
  const [error, setError] = useState('');

  const directory = useQuery({
    queryKey: ['hospital-admin', 'access-directory', page, search, accountStatus],
    queryFn: () =>
      getStaffDirectory({
        page,
        size: SIZE,
        query: search || undefined,
        accountStatus: accountStatus || undefined,
      }),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'access-directory'] });
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
  };

  const statusMutation = useMutation({
    mutationFn: ({ staffId, status }) => setStaffAccessStatus(staffId, status),
    onSuccess: () => { setTarget(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to change the account status.'),
  });
  const unlockMutation = useMutation({
    mutationFn: (staffId) => unlockStaffAccount(staffId),
    onSuccess: () => { setTarget(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to unlock the account.'),
  });
  const resetMutation = useMutation({
    mutationFn: (staffId) => sendStaffPasswordReset(staffId),
    onSuccess: () => { setTarget(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to send the password reset.'),
  });
  const revokeMutation = useMutation({
    mutationFn: (staffId) => revokeStaffSessions(staffId),
    onSuccess: () => { setTarget(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to revoke sessions.'),
  });

  const busy =
    statusMutation.isPending || unlockMutation.isPending || resetMutation.isPending || revokeMutation.isPending;

  const run = () => {
    if (!target) return;
    if (target.action === 'suspend') statusMutation.mutate({ staffId: target.staff.id, status: 'SUSPENDED' });
    if (target.action === 'activate') statusMutation.mutate({ staffId: target.staff.id, status: 'ACTIVE' });
    if (target.action === 'unlock') unlockMutation.mutate(target.staff.id);
    if (target.action === 'reset') resetMutation.mutate(target.staff.id);
    if (target.action === 'revoke') revokeMutation.mutate(target.staff.id);
  };

  const DIALOG = {
    suspend: {
      title: 'Suspend account',
      message: (staff) => `${staff.firstName} ${staff.lastName} will be blocked from signing in until reactivated.`,
      label: 'Suspend',
      danger: true,
    },
    activate: {
      title: 'Reactivate account',
      message: (staff) => `${staff.firstName} ${staff.lastName} will be able to sign in again.`,
      label: 'Reactivate',
      danger: false,
    },
    unlock: {
      title: 'Unlock account',
      message: (staff) => `Failed-login lockout for ${staff.firstName} ${staff.lastName} will be cleared.`,
      label: 'Unlock',
      danger: false,
    },
    reset: {
      title: 'Send password reset',
      message: (staff) => `A single-use reset link will be emailed to ${staff.email}.`,
      label: 'Send reset',
      danger: false,
    },
    revoke: {
      title: 'Revoke all sessions',
      message: (staff) => `Every active session and access token for ${staff.email} will be invalidated.`,
      label: 'Revoke sessions',
      danger: true,
    },
  };

  const dialog = target ? DIALOG[target.action] : null;

  const data = directory.data;
  const rows = data?.content || [];
  const totalPages = Math.max(1, data?.totalPages || 1);

  return (
    <div className="space-y-5">
      <PageHead
        title="Login Access"
        subtitle="Suspend, reactivate, unlock and recover staff login accounts."
        actions={
          <button
            type="button"
            onClick={() => directory.refetch()}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw size={15} className={directory.isFetching ? 'animate-spin' : ''} />
            Refresh
          </button>
        }
      />

      <div className="flex flex-wrap items-center gap-3">
        <div className="flex min-w-56 flex-1 items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 shadow-sm sm:max-w-sm">
          <Search size={16} className="shrink-0 text-slate-400" />
          <input
            value={search}
            onChange={(event) => { setSearch(event.target.value); setPage(0); }}
            placeholder="Search staff to manage"
            aria-label="Search staff"
            className="w-full bg-transparent text-sm text-slate-700 placeholder:text-slate-400 focus:outline-none"
          />
        </div>
        <select
          value={accountStatus}
          onChange={(event) => { setAccountStatus(event.target.value); setPage(0); }}
          aria-label="Filter by account status"
          className={inputClass + ' mt-0 w-auto min-w-44'}
        >
          <option value="">All accounts</option>
          <option value="ACTIVE">Active</option>
          <option value="PENDING_ACTIVATION">Pending activation</option>
          <option value="SUSPENDED">Suspended</option>
          <option value="DISABLED">Disabled</option>
        </select>
      </div>

      {error && !target && (
        <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
      )}

      <Panel description="Actions apply immediately and are recorded in the staff audit trail.">
        {directory.isLoading && <LoadingState label="Loading accounts…" />}
        {directory.isError && (
          <ErrorState
            message={directory.error?.message || 'Unable to load accounts.'}
            onRetry={() => directory.refetch()}
          />
        )}
        {!directory.isLoading && !directory.isError && rows.length === 0 && (
          <EmptyState title="No staff accounts found" hint="Adjust your search or filters." />
        )}
        {rows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Staff</th>
                  <th className="px-4 py-2.5">Account</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((staff) => (
                  <tr key={staff.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50/60">
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">{staff.firstName} {staff.lastName}</p>
                      <p className="text-xs text-slate-500">{staff.email}</p>
                    </td>
                    <td className="px-4 py-3"><Badge status={staff.accountStatus} /></td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex flex-wrap justify-end gap-1.5">
                        <Link
                          to="/hospital-admin/directory/profile"
                          state={{ staffId: staff.id }}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <ShieldCheck size={13} />
                          Details
                        </Link>
                        {staff.accountStatus === 'ACTIVE' && (
                          <button
                            type="button"
                            onClick={() => { setError(''); setTarget({ staff, action: 'suspend' }); }}
                            className="rounded-lg border border-orange-300 px-2.5 py-1 text-xs font-semibold text-orange-700 hover:bg-orange-50"
                          >
                            Suspend
                          </button>
                        )}
                        {(staff.accountStatus === 'SUSPENDED' || staff.accountStatus === 'DISABLED') && (
                          <button
                            type="button"
                            onClick={() => { setError(''); setTarget({ staff, action: 'activate' }); }}
                            className="rounded-lg border border-emerald-300 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
                          >
                            Activate
                          </button>
                        )}
                        <button
                          type="button"
                          onClick={() => { setError(''); setTarget({ staff, action: 'unlock' }); }}
                          title="Unlock account"
                          aria-label={`Unlock ${staff.firstName}`}
                          className="rounded-lg border border-amber-300 px-2 py-1 text-xs font-semibold text-amber-700 hover:bg-amber-50"
                        >
                          <Lock size={13} />
                        </button>
                        <button
                          type="button"
                          onClick={() => { setError(''); setTarget({ staff, action: 'reset' }); }}
                          title="Send password reset"
                          aria-label={`Reset password for ${staff.firstName}`}
                          className="rounded-lg border border-slate-300 px-2 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <KeyRound size={13} />
                        </button>
                        <button
                          type="button"
                          onClick={() => { setError(''); setTarget({ staff, action: 'revoke' }); }}
                          title="Revoke all sessions"
                          aria-label={`Revoke sessions for ${staff.firstName}`}
                          className="rounded-lg border border-red-300 px-2 py-1 text-xs font-semibold text-red-700 hover:bg-red-50"
                        >
                          <LogOut size={13} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} totalPages={totalPages} totalElements={data?.totalElements} onPage={setPage} />
      </Panel>

      <ConfirmDialog
        open={Boolean(target && dialog)}
        danger={dialog?.danger}
        title={dialog?.title || ''}
        message={target && dialog ? dialog.message(target.staff) : ''}
        confirmLabel={dialog?.label || 'Confirm'}
        busy={busy}
        error={error}
        onConfirm={run}
        onCancel={() => { if (!busy) { setTarget(null); setError(''); } }}
      />
    </div>
  );
}
