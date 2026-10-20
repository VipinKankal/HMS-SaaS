import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ChevronLeft, ChevronRight, Plus, RefreshCw, Search, UserRound, X } from 'lucide-react';
import {
  getStaffDirectory,
  getStaffRoleOptions,
  listBranches,
  onboardStaff,
  setStaffAccessStatus,
} from '../../../../services/owner';

const ACCOUNT_STYLES = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  PENDING_ACTIVATION: 'bg-amber-50 text-amber-700 border-amber-200',
  SUSPENDED: 'bg-orange-50 text-orange-700 border-orange-200',
  DISABLED: 'bg-slate-100 text-slate-600 border-slate-200',
};

function AccountBadge({ status }) {
  const style = ACCOUNT_STYLES[status] || 'bg-slate-100 text-slate-600 border-slate-200';
  return (
    <span className={`inline-flex rounded-full border px-2 py-0.5 text-xs font-medium ${style}`}>
      {(status || 'UNKNOWN').replaceAll('_', ' ')}
    </span>
  );
}

function InviteStaffModal({ branches, roleOptions, onClose }) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState({ firstName: '', lastName: '', email: '', phone: '', employeeCode: '', roleCode: '', branchId: '' });
  const [error, setError] = useState('');
  const [created, setCreated] = useState(null);

  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const mutation = useMutation({
    mutationFn: () => onboardStaff({ ...form, branchId: form.branchId || undefined, phone: form.phone || undefined, employeeCode: form.employeeCode || undefined }),
    onSuccess: (staff) => {
      setCreated(staff);
      setError('');
      queryClient.invalidateQueries({ queryKey: ['owner', 'staff'] });
    },
    onError: (err) => setError(err?.message || 'Unable to invite staff member.'),
  });

  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/50 sm:items-center sm:p-6">
      <div className="max-h-[92vh] w-full max-w-lg overflow-y-auto rounded-t-2xl bg-white p-6 shadow-xl sm:rounded-2xl">
        <div className="flex items-start justify-between">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Invite staff member</h2>
            <p className="mt-1 text-sm text-slate-500">An invitation email will be sent to activate their account.</p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close" className="rounded-lg p-2 text-slate-400 hover:bg-slate-100">
            <X size={18} />
          </button>
        </div>

        {error && <p role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}

        {created ? (
          <div className="mt-5 space-y-4 text-center">
            <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
              <UserRound size={22} />
            </span>
            <p className="text-sm font-medium text-slate-900">Invitation sent to {created.email}</p>
            <p className="text-xs text-slate-500">Role: {created.roleCode} · Status: {(created.invitationStatus || '').replaceAll('_', ' ')}</p>
            {created.invitationExpiresAt && (
              <p className="text-xs text-slate-400">Expires: {new Date(created.invitationExpiresAt).toLocaleString()}</p>
            )}
            <button type="button" onClick={onClose} className="w-full rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50">
              Done
            </button>
          </div>
        ) : (
          <form
            className="mt-5 space-y-4"
            onSubmit={(event) => { event.preventDefault(); setError(''); mutation.mutate(); }}
          >
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <label className="block text-sm font-medium text-slate-700">
                First name *
                <input required value={form.firstName} onChange={set('firstName')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" />
              </label>
              <label className="block text-sm font-medium text-slate-700">
                Last name *
                <input required value={form.lastName} onChange={set('lastName')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" />
              </label>
            </div>
            <label className="block text-sm font-medium text-slate-700">
              Email *
              <input required type="email" value={form.email} onChange={set('email')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" />
            </label>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <label className="block text-sm font-medium text-slate-700">
                Phone
                <input value={form.phone} onChange={set('phone')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" />
              </label>
              <label className="block text-sm font-medium text-slate-700">
                Employee code
                <input value={form.employeeCode} onChange={set('employeeCode')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" />
              </label>
            </div>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <label className="block text-sm font-medium text-slate-700">
                Role *
                <select required value={form.roleCode} onChange={set('roleCode')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                  <option value="">Select role</option>
                  {roleOptions.map((role) => (
                    <option key={role.code} value={role.code}>{role.name}</option>
                  ))}
                </select>
              </label>
              <label className="block text-sm font-medium text-slate-700">
                Branch *
                <select required value={form.branchId} onChange={set('branchId')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                  <option value="">Select branch</option>
                  {branches.map((branch) => (
                    <option key={branch.id} value={branch.id}>{branch.name}</option>
                  ))}
                </select>
              </label>
            </div>
            <button
              type="submit"
              disabled={mutation.isPending}
              className="w-full rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {mutation.isPending ? 'Sending invitation…' : 'Send invitation'}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}

export default function OwnerStaff() {
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [inviteOpen, setInviteOpen] = useState(false);
  const [statusError, setStatusError] = useState('');

  const size = 10;
  const directory = useQuery({
    queryKey: ['owner', 'staff', page, search],
    queryFn: () => getStaffDirectory({ page, size, query: search || undefined }),
  });
  const roleOptions = useQuery({ queryKey: ['owner', 'staff-roles'], queryFn: getStaffRoleOptions });
  const branchesQuery = useQuery({ queryKey: ['owner', 'branches'], queryFn: () => listBranches({ page: 0, size: 100 }) });

  const statusMutation = useMutation({
    mutationFn: ({ staffId, status, reason }) => setStaffAccessStatus(staffId, status, reason),
    onSuccess: () => {
      setStatusError('');
      queryClient.invalidateQueries({ queryKey: ['owner', 'staff'] });
    },
    onError: (err) => setStatusError(err?.message || 'Unable to update status.'),
  });

  const data = directory.data;
  const rows = data?.content || [];
  const branchNames = new Map((branchesQuery.data?.content || []).map((branch) => [branch.id, branch.name]));
  const totalPages = Math.max(1, data?.totalPages || 1);

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Staff &amp; Roles</h1>
          <p className="mt-1 text-sm text-slate-500">
            {data ? `${data.totalElements} staff member${data.totalElements === 1 ? '' : 's'}` : 'Manage your hospital staff'}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setInviteOpen(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
        >
          <Plus size={16} />
          Invite staff
        </button>
      </div>

      {statusError && (
        <p role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{statusError}</p>
      )}

      <div className="mt-6 flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 shadow-sm sm:max-w-md">
        <Search size={16} className="shrink-0 text-slate-400" />
        <input
          value={search}
          onChange={(event) => { setSearch(event.target.value); setPage(0); }}
          placeholder="Search by name, email or employee code"
          className="w-full bg-transparent text-sm text-slate-700 placeholder:text-slate-400 focus:outline-none"
        />
        <button type="button" onClick={() => directory.refetch()} aria-label="Refresh" className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100">
          <RefreshCw size={15} className={directory.isFetching ? 'animate-spin' : ''} />
        </button>
      </div>

      <section className="mt-4 overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {directory.isLoading && <p className="p-5 text-sm text-slate-500">Loading staff…</p>}
        {directory.isError && <p className="p-5 text-sm text-red-600">Unable to load staff directory.</p>}
        {!directory.isLoading && !directory.isError && rows.length === 0 && (
          <p className="p-5 text-sm text-slate-500">No staff found.</p>
        )}
        {rows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Staff</th>
                  <th className="px-4 py-2.5">Role</th>
                  <th className="px-4 py-2.5">Branch</th>
                  <th className="px-4 py-2.5">Account</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((staff) => (
                  <tr key={staff.id} className="border-b border-slate-100 last:border-0">
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">{staff.firstName} {staff.lastName}</p>
                      <p className="text-xs text-slate-500">{staff.email}{staff.employeeCode ? ` · ${staff.employeeCode}` : ''}</p>
                    </td>
                    <td className="px-4 py-3 text-slate-700">{(staff.roleCodes || []).map((c) => c.replaceAll('_', ' ')).join(', ') || '—'}</td>
                    <td className="px-4 py-3 text-slate-700">{(staff.branchIds || []).map((id) => branchNames.get(id) || 'Unknown branch').join(', ') || '—'}</td>
                    <td className="px-4 py-3"><AccountBadge status={staff.accountStatus} /></td>
                    <td className="px-4 py-3 text-right">
<div className="inline-flex gap-1.5">
                        {staff.accountStatus === 'ACTIVE' && <button type="button" disabled={statusMutation.isPending} onClick={() => {
                          const reason = window.prompt(`Owner remark required to suspend ${staff.firstName} ${staff.lastName}:`);
                          if (reason?.trim()) statusMutation.mutate({ staffId: staff.id, status: 'SUSPENDED', reason: reason.trim() });
                        }} className="rounded border border-red-300 px-2.5 py-1 text-xs font-medium text-red-700 hover:bg-red-50 disabled:opacity-50">Suspend</button>}
                        {(staff.accountStatus === 'SUSPENDED' || staff.accountStatus === 'DISABLED') && (
                          <span className="px-2.5 py-1 text-xs font-medium rounded bg-orange-100 text-orange-700">
                            SUSPENDED
                          </span>
                        )}
                        {(staff.accountStatus === 'PENDING_ACTIVATION') && (
                          <span className="px-2.5 py-1 text-xs font-medium rounded bg-amber-100 text-amber-700">
                            PENDING ACTIVATION
                          </span>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        </section>

      {totalPages > 1 && (
        <div className="mt-4 flex items-center justify-between">
          <p className="text-xs text-slate-500">Page {page + 1} of {totalPages}</p>
          <div className="flex gap-2">
            <button type="button" onClick={() => setPage((p) => Math.max(0, p - 1))} disabled={page === 0}
              className="rounded-lg border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-50 disabled:opacity-40">
              <ChevronLeft size={16} />
            </button>
            <button type="button" onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))} disabled={page >= totalPages - 1}
              className="rounded-lg border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-50 disabled:opacity-40">
              <ChevronRight size={16} />
            </button>
          </div>
        </div>
      )}

      {inviteOpen && (
        <InviteStaffModal
          branches={branchesQuery.data?.content || []}
          roleOptions={roleOptions.data || []}
          onClose={() => setInviteOpen(false)}
        />
      )}
    </div>
  );
}
