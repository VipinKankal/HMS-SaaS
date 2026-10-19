import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { RefreshCw, Search, ShieldCheck, UserCog } from 'lucide-react';
import {
  changeStaffRole,
  getStaffDirectory,
  getStaffRoleOptions,
} from '../../../../services/staff';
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
} from '../components/ui';

const SIZE = 10;

export default function RoleManagementPage() {
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [roleCode, setRoleCode] = useState('');
  const [page, setPage] = useState(0);
  const [target, setTarget] = useState(null);
  const [nextRole, setNextRole] = useState('');
  const [error, setError] = useState('');

  const roleOptions = useQuery({ queryKey: ['hospital-admin', 'role-options'], queryFn: getStaffRoleOptions });

  const directory = useQuery({
    queryKey: ['hospital-admin', 'role-directory', page, search, roleCode],
    queryFn: () =>
      getStaffDirectory({
        page,
        size: SIZE,
        query: search || undefined,
        roleCode: roleCode || undefined,
      }),
  });

  const changeMutation = useMutation({
    mutationFn: ({ staffId, role }) => changeStaffRole(staffId, role),
    onSuccess: () => {
      setTarget(null);
      setError('');
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'role-directory'] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
    },
    onError: (err) => setError(err?.message || 'Unable to change the role.'),
  });

  const data = directory.data;
  const rows = data?.content || [];
  const totalPages = Math.max(1, data?.totalPages || 1);

  return (
    <div className="space-y-5">
      <PageHead
        title="Role Management"
        subtitle="Review role assignments and move staff between roles."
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

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {(roleOptions.data || []).map((role) => (
          <div key={role.code} className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                <p className="text-sm font-bold text-slate-900">{role.name}</p>
                <p className="mt-0.5 text-xs text-slate-500">{role.description || 'No description'}</p>
              </div>
              <ShieldCheck size={16} className="shrink-0 text-slate-400" />
            </div>
            <p className="mt-2 text-[11px] font-semibold uppercase tracking-wide text-slate-400">{role.code}</p>
          </div>
        ))}
        {!roleOptions.isLoading && (roleOptions.data || []).length === 0 && (
          <EmptyState title="No assignable roles" />
        )}
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <div className="flex min-w-56 flex-1 items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 shadow-sm sm:max-w-sm">
          <Search size={16} className="shrink-0 text-slate-400" />
          <input
            value={search}
            onChange={(event) => { setSearch(event.target.value); setPage(0); }}
            placeholder="Search staff"
            aria-label="Search staff"
            className="w-full bg-transparent text-sm text-slate-700 placeholder:text-slate-400 focus:outline-none"
          />
        </div>
        <select
          value={roleCode}
          onChange={(event) => { setRoleCode(event.target.value); setPage(0); }}
          aria-label="Filter by role"
          className={inputClass + ' mt-0 w-auto min-w-44'}
        >
          <option value="">All roles</option>
          {(roleOptions.data || []).map((role) => (
            <option key={role.code} value={role.code}>{role.name}</option>
          ))}
        </select>
      </div>

      <Panel description="Role changes take effect on the staff member's next request.">
        {directory.isLoading && <LoadingState label="Loading staff…" />}
        {directory.isError && (
          <ErrorState
            message={directory.error?.message || 'Unable to load staff.'}
            onRetry={() => directory.refetch()}
          />
        )}
        {!directory.isLoading && !directory.isError && rows.length === 0 && (
          <EmptyState title="No staff found" hint="Adjust your search or role filter." />
        )}
        {rows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Staff</th>
                  <th className="px-4 py-2.5">Current roles</th>
                  <th className="px-4 py-2.5 text-right">Action</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((staff) => (
                  <tr key={staff.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50/60">
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">{staff.firstName} {staff.lastName}</p>
                      <p className="text-xs text-slate-500">{staff.email}</p>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap gap-1.5">
                        {(staff.roleCodes || []).length === 0 && <span className="text-slate-400">—</span>}
                        {(staff.roleCodes || []).map((code) => (
                          <Badge key={code} status="SENT">{code.replaceAll('_', ' ')}</Badge>
                        ))}
                      </div>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => {
                          setError('');
                          setNextRole(staff.roleCodes?.[0] || '');
                          setTarget(staff);
                        }}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <UserCog size={13} />
                        Change role
                      </button>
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
        open={Boolean(target)}
        title="Change role"
        message={
          target
            ? `${target.firstName} ${target.lastName} will move to ${
                nextRole ? nextRole.replaceAll('_', ' ') : 'the selected role'
              }.`
            : ''
        }
        confirmLabel="Change role"
        busy={changeMutation.isPending}
        error={error}
        onConfirm={() => changeMutation.mutate({ staffId: target.id, role: nextRole })}
        onCancel={() => { if (!changeMutation.isPending) { setTarget(null); setError(''); } }}
      >
        <select
          value={nextRole}
          onChange={(event) => setNextRole(event.target.value)}
          aria-label="New role"
          className={inputClass}
        >
          <option value="">Select new role</option>
          {(roleOptions.data || []).map((role) => (
            <option key={role.code} value={role.code}>{role.name}</option>
          ))}
        </select>
      </ConfirmDialog>
    </div>
  );
}
