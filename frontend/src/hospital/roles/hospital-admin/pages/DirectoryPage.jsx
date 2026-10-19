import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Eye, Plus, RefreshCw, Search } from 'lucide-react';
import {
  getStaffDirectory,
  getStaffRoleOptions,
  listDepartments,
  setStaffAccessStatus,
} from '../../../../services/staff';
import {
  Badge,
  EmptyState,
  ErrorState,
  LoadingState,
  Pagination,
  PageHead,
  ConfirmDialog,
  inputClass,
} from '../components/ui';

const SIZE = 10;

export default function DirectoryPage() {
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [roleCode, setRoleCode] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [accountStatus, setAccountStatus] = useState('');
  const [page, setPage] = useState(0);
  const [confirmTarget, setConfirmTarget] = useState(null);
  const [confirmError, setConfirmError] = useState('');

  const roleOptions = useQuery({ queryKey: ['hospital-admin', 'role-options'], queryFn: getStaffRoleOptions });
  const departments = useQuery({
    queryKey: ['hospital-admin', 'departments'],
    queryFn: () => listDepartments({ page: 0, size: 100 }),
  });

  const directory = useQuery({
    queryKey: ['hospital-admin', 'directory', page, search, roleCode, departmentId, accountStatus],
    queryFn: () =>
      getStaffDirectory({
        page,
        size: SIZE,
        query: search || undefined,
        roleCode: roleCode || undefined,
        departmentId: departmentId || undefined,
        accountStatus: accountStatus || undefined,
      }),
  });

  const statusMutation = useMutation({
    mutationFn: ({ staffId, status }) => setStaffAccessStatus(staffId, status),
    onSuccess: () => {
      setConfirmTarget(null);
      setConfirmError('');
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'directory'] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
    },
    onError: (err) => setConfirmError(err?.message || 'Unable to update the account status.'),
  });

  const data = directory.data;
  const rows = data?.content || [];
  const totalPages = Math.max(1, data?.totalPages || 1);

  const resetFilters = () => {
    setSearch('');
    setRoleCode('');
    setDepartmentId('');
    setAccountStatus('');
    setPage(0);
  };

  return (
    <div className="space-y-5">
      <PageHead
        title="Staff Directory"
        subtitle={data ? `${data.totalElements} staff member${data.totalElements === 1 ? '' : 's'} in your branches` : 'Staff assigned to your branches'}
        actions={
          <Link
            to="/hospital-admin/onboarding"
            className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
          >
            <Plus size={16} />
            Add staff
          </Link>
        }
      />

      <div className="flex flex-wrap items-center gap-3">
        <div className="flex min-w-56 flex-1 items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 shadow-sm sm:max-w-sm">
          <Search size={16} className="shrink-0 text-slate-400" />
          <input
            value={search}
            onChange={(event) => { setSearch(event.target.value); setPage(0); }}
            placeholder="Search name, email or code"
            aria-label="Search staff"
            className="w-full bg-transparent text-sm text-slate-700 placeholder:text-slate-400 focus:outline-none"
          />
        </div>
        <select
          value={roleCode}
          onChange={(event) => { setRoleCode(event.target.value); setPage(0); }}
          aria-label="Filter by role"
          className={inputClass + ' mt-0 w-auto min-w-40'}
        >
          <option value="">All roles</option>
          {(roleOptions.data || []).map((role) => (
            <option key={role.code} value={role.code}>{role.name}</option>
          ))}
        </select>
        <select
          value={departmentId}
          onChange={(event) => { setDepartmentId(event.target.value); setPage(0); }}
          aria-label="Filter by department"
          className={inputClass + ' mt-0 w-auto min-w-40'}
        >
          <option value="">All departments</option>
          {(departments.data?.content || []).map((dept) => (
            <option key={dept.id} value={dept.id}>
              {dept.name}
            </option>
          ))}
        </select>
        <select
          value={accountStatus}
          onChange={(event) => { setAccountStatus(event.target.value); setPage(0); }}
          aria-label="Filter by account status"
          className={inputClass + ' mt-0 w-auto min-w-40'}
        >
          <option value="">All accounts</option>
          <option value="ACTIVE">Active</option>
          <option value="PENDING_ACTIVATION">Pending activation</option>
          <option value="SUSPENDED">Suspended</option>
          <option value="DISABLED">Disabled</option>
        </select>
        <button
          type="button"
          onClick={() => directory.refetch()}
          aria-label="Refresh"
          className="rounded-lg border border-slate-300 p-2 text-slate-600 hover:bg-slate-50"
        >
          <RefreshCw size={15} className={directory.isFetching ? 'animate-spin' : ''} />
        </button>
        {(search || roleCode || departmentId || accountStatus) && (
          <button
            type="button"
            onClick={resetFilters}
            className="rounded-lg px-2 py-1.5 text-xs font-semibold text-slate-500 hover:bg-slate-100"
          >
            Clear filters
          </button>
        )}
      </div>

      <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {directory.isLoading && <LoadingState label="Loading staff…" />}
        {directory.isError && (
          <ErrorState message={directory.error?.message || 'Unable to load the staff directory.'} onRetry={() => directory.refetch()} />
        )}
        {!directory.isLoading && !directory.isError && rows.length === 0 && (
          <EmptyState
            title="No staff found"
            hint="Adjust your filters or add your first staff member."
            action={
              <Link to="/hospital-admin/onboarding" className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700">
                Add staff
              </Link>
            }
          />
        )}
        {rows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Staff</th>
                  <th className="px-4 py-2.5">Role</th>
                  <th className="px-4 py-2.5">Employment</th>
                  <th className="px-4 py-2.5">Account</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((staff) => (
                  <tr key={staff.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50/60">
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">{staff.firstName} {staff.lastName}</p>
                      <p className="text-xs text-slate-500">
                        {staff.email}
                        {staff.employeeCode ? ` · ${staff.employeeCode}` : ''}
                      </p>
                    </td>
                    <td className="px-4 py-3 text-slate-700">
                      {(staff.roleCodes || []).map((code) => code.replaceAll('_', ' ')).join(', ') || '—'}
                    </td>
                    <td className="px-4 py-3">
                      <Badge status={staff.employmentStatus}>{(staff.employmentStatus || '—').replaceAll('_', ' ')}</Badge>
                    </td>
                    <td className="px-4 py-3">
                      <Badge status={staff.accountStatus} />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex items-center justify-end gap-1.5">
                        <Link
                          to={`/hospital-admin/directory/${staff.id}`}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <Eye size={13} />
                          Profile
                        </Link>
                        {staff.accountStatus === 'ACTIVE' && (
                          <button
                            type="button"
                            onClick={() => { setConfirmError(''); setConfirmTarget({ staff, nextStatus: 'SUSPENDED' }); }}
                            className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-600 hover:bg-slate-50"
                          >
                            Suspend
                          </button>
                        )}
                        {(staff.accountStatus === 'SUSPENDED' || staff.accountStatus === 'DISABLED') && (
                          <button
                            type="button"
                            onClick={() => { setConfirmError(''); setConfirmTarget({ staff, nextStatus: 'ACTIVE' }); }}
                            className="rounded-lg border border-emerald-300 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
                          >
                            Activate
                          </button>
                        )}
                        {staff.accountStatus === 'PENDING_ACTIVATION' && (
                          <span className="px-2 py-1 text-xs text-slate-400">Awaiting acceptance</span>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} totalPages={totalPages} totalElements={data?.totalElements} onPage={setPage} />
      </section>

      <ConfirmDialog
        open={Boolean(confirmTarget)}
        danger={confirmTarget?.nextStatus !== 'ACTIVE'}
        title={confirmTarget?.nextStatus === 'ACTIVE' ? 'Reactivate account' : 'Suspend account'}
        message={
          confirmTarget
            ? `${confirmTarget.staff.firstName} ${confirmTarget.staff.lastName} (${confirmTarget.staff.email}) will be ${
                confirmTarget.nextStatus === 'ACTIVE' ? 'restored and able to sign in again' : 'blocked from signing in'
              }.`
            : ''
        }
        confirmLabel={confirmTarget?.nextStatus === 'ACTIVE' ? 'Reactivate' : 'Suspend'}
        busy={statusMutation.isPending}
        error={confirmError}
        onConfirm={() =>
          statusMutation.mutate({ staffId: confirmTarget.staff.id, status: confirmTarget.nextStatus })
        }
        onCancel={() => { setConfirmTarget(null); setConfirmError(''); }}
      />
    </div>
  );
}
