import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Eye, Plus, RefreshCw, Search } from 'lucide-react';
import { useSession } from '../../../shared/hooks/useSession';
import {
  getStaffDirectory,
  getStaffRoleOptions,
  listDepartments,
  setStaffAccessStatus,
} from '../../../api/staff.api';
import {
  Badge,
  EmptyState,
  ErrorState,
  LoadingState,
  Pagination,
  PageHead,
} from '../../../shared/components/ui';

const SIZE = 10;

export default function DirectoryPage() {
  const queryClient = useQueryClient();
  const { selectedBranch, branches } = useSession();
  const branchId = selectedBranch?.id || selectedBranch || branches[0]?.id;
  const [search, setSearch] = useState('');
  const [roleCode, setRoleCode] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [accountStatus, setAccountStatus] = useState('');
  const [page, setPage] = useState(0);
  const [statusError, setStatusError] = useState('');

  const roleOptions = useQuery({ queryKey: ['hospital-admin', 'role-options'], queryFn: getStaffRoleOptions });
  const departments = useQuery({
    queryKey: ['hospital-admin', 'departments', branchId],
    queryFn: () => listDepartments({ branchId, status: 'ACTIVE', page: 0, size: 100 }),
    enabled: Boolean(branchId),
  });

  const directory = useQuery({
    queryKey: ['hospital-admin', 'directory', branchId, page, search, roleCode, departmentId, accountStatus],
    queryFn: () =>
      getStaffDirectory({
        branchId,
        page,
        size: SIZE,
        query: search || undefined,
        roleCode: roleCode || undefined,
        departmentId: departmentId || undefined,
        accountStatus: accountStatus || undefined,
      }),
  });
  const suspend = useMutation({
    mutationFn: ({ staffId, reason }) => setStaffAccessStatus(staffId, 'SUSPENDED', reason),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'directory'] }),
    onError: (error) => setStatusError(error?.message || 'Unable to suspend this account.'),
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

      <section className="rounded-xl border border-slate-200 bg-white p-3 shadow-sm">
        <div
          className={`grid gap-3 ${
            String(roleCode).toUpperCase() === 'DOCTOR'
              ? 'lg:grid-cols-[minmax(16rem,1.5fr)_minmax(9rem,1fr)_minmax(10rem,1fr)_minmax(10rem,1fr)_auto]'
              : 'lg:grid-cols-[minmax(16rem,1.5fr)_minmax(9rem,1fr)_minmax(10rem,1fr)_auto]'
          }`}
        >
        <div className="flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3 py-2 focus-within:border-blue-500 focus-within:ring-1 focus-within:ring-blue-500">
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
          onChange={(event) => {
            const nextRole = event.target.value;
            setRoleCode(nextRole);
            if (String(nextRole).toUpperCase() !== 'DOCTOR') setDepartmentId('');
            setPage(0);
          }}
          aria-label="Filter by role"
          className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500"
        >
          <option value="">All roles</option>
          {(roleOptions.data || []).map((role) => (
            <option key={role.code} value={role.code}>{role.name}</option>
          ))}
        </select>
        {String(roleCode).toUpperCase() === 'DOCTOR' && (
          <select
            value={departmentId}
            onChange={(event) => { setDepartmentId(event.target.value); setPage(0); }}
            aria-label="Filter doctors by department"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500"
          >
            <option value="">All departments</option>
            {(departments.data?.content || []).map((dept) => (
              <option key={dept.id} value={dept.id}>
                {dept.name}
              </option>
            ))}
          </select>
        )}
        <select
          value={accountStatus}
          onChange={(event) => { setAccountStatus(event.target.value); setPage(0); }}
          aria-label="Filter by account status"
          className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500"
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
          className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-slate-300 text-slate-600 hover:bg-slate-50"
        >
          <RefreshCw size={15} className={directory.isFetching ? 'animate-spin' : ''} />
        </button>
        </div>
        {(search || roleCode || departmentId || accountStatus) && (
          <button
            type="button"
            onClick={resetFilters}
            className="mt-2 rounded-lg px-2 py-1 text-xs font-semibold text-slate-500 hover:bg-slate-100"
          >
            Clear filters
          </button>
        )}
      </section>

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
                  <th className="px-4 py-2.5">Department / Branch</th>
                  <th className="px-4 py-2.5">Invitation / Credentials</th>
                  <th className="px-4 py-2.5">Joining Date</th>
                  <th className="px-4 py-2.5">Status</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((staff) => (
                  <tr key={staff.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50/60">
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">
                        {(staff.roleCodes || []).some((code) => String(code).toUpperCase() === 'DOCTOR') && 'Dr. '}
                        {staff.firstName} {staff.lastName}
                      </p>
                      <p className="text-xs text-slate-500">
                        {staff.email}
                        {staff.employeeCode ? ` · ${staff.employeeCode}` : ''}
                      </p>
                    </td>
                    <td className="px-4 py-3 text-slate-700">
                      {(staff.roleCodes || [])
                        .map((code) => code.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase()))
                        .join(', ') || '—'}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-600">
                      <p>{staff.departmentNames || 'Unassigned'}</p>
                      <p>{(staff.branchIds || []).map((id) => branches.find((branch) => branch.id === id)?.name || 'Assigned branch').join(', ')}</p>
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-600"><p>{staff.invitationStatus || 'NOT_ISSUED'}</p><p>{staff.credentialStatus || 'NOT_RECORDED'}</p></td>
                    <td className="px-4 py-3 text-xs text-slate-600">{staff.joiningDate || '—'}</td>
                    <td className="px-4 py-3">
                      <Badge status={staff.accountStatus} />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex items-center justify-end gap-1.5"><Link
                          to="/hospital-admin/directory/profile"
                          state={{ staffId: staff.id }}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <Eye size={13} />
                          Profile
                        </Link>
                        {staff.accountStatus === 'ACTIVE' && <button type="button" disabled={suspend.isPending} onClick={() => {
                          const reason = window.prompt(`Remark required to suspend ${staff.firstName} ${staff.lastName}:`);
                          if (reason?.trim()) { setStatusError(''); suspend.mutate({ staffId: staff.id, reason: reason.trim() }); }
                        }} className="rounded-lg border border-red-300 px-2.5 py-1 text-xs font-semibold text-red-700 hover:bg-red-50 disabled:opacity-50">Suspend</button>}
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
      {statusError && <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{statusError}</p>}
    </div>
  );
}
