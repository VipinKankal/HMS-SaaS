import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { branchService } from '../services/branch';
import { userService } from '../services/user';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useSession } from '../hooks/useSession';
import { useToast } from '../hooks/useToast';

const STAFF_ROLES = [
  { value: 'DOCTOR', label: 'Doctor' },
  { value: 'RECEPTIONIST', label: 'Receptionist' },
  { value: 'LAB_TECHNICIAN', label: 'Lab Technician' },
  { value: 'RADIOLOGIST', label: 'Radiologist' },
  { value: 'ACCOUNTANT', label: 'Accountant' },
];

const emptyForm = () => ({
  firstName: '',
  middleName: '',
  lastName: '',
  email: '',
  phone: '',
  password: '',
  roleCode: '',
  branchId: '',
});

export default function UserManagement() {
  const { roles, organization, branches: sessionBranches, selectedBranch } = useSession();
  const { showToast } = useToast();
  const queryClient = useQueryClient();

  const isOwner = roles.includes('HOSPITAL_OWNER');
  const isAdmin = roles.includes('HOSPITAL_ADMIN') && !isOwner;

  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState('');
  const [branchFilter, setBranchFilter] = useState('');
  const [creating, setCreating] = useState(false);
  const [form, setForm] = useState(emptyForm());
  const [formError, setFormError] = useState(null);

  const usersQuery = useQuery({
    queryKey: ['users', { page, statusFilter, branchFilter, organizationId: organization?.id }],
    queryFn: () => {
      const params = { page, size: 20 };
      if (organization?.id) params.organizationId = organization.id;
      if (statusFilter) params.status = statusFilter;
      // Admins are already branch-scoped on the server; owners may additionally filter.
      if (!isAdmin && branchFilter) params.branchId = branchFilter;
      return userService.list(params);
    },
  });

  const branchesQuery = useQuery({
    queryKey: ['branches', organization?.id],
    queryFn: () => branchService.list({ organizationId: organization?.id, status: 'ACTIVE', size: 100 }),
    enabled: Boolean(organization?.id) && (isOwner || creating),
  });

  const branchOptions = (branchesQuery.data?.content ?? (isOwner ? [] : sessionBranches))
    .map((b) => ({ value: b.id, label: b.name }));

  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['users'] });

  const createMutation = useMutation({
    mutationFn: (payload) => userService.create(payload),
    onSuccess: () => {
      showToast({ title: 'Staff account created', type: 'success' });
      setForm(emptyForm());
      setCreating(false);
      invalidate();
    },
    onError: (err) => {
      setFormError(err.message || 'Could not create the account.');
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }) => userService.changeStatus(id, status),
    onSuccess: () => {
      showToast({ title: 'Status updated', type: 'success' });
      invalidate();
    },
    onError: (err) => showToast({ title: 'Status change failed', description: err.message, type: 'destructive' }),
  });

  const resetPasswordMutation = useMutation({
    mutationFn: ({ id, password }) => userService.resetPassword(id, password, true),
    onSuccess: () => {
      showToast({ title: 'Password reset', type: 'success' });
    },
    onError: (err) => showToast({ title: 'Password reset failed', description: err.message, type: 'destructive' }),
  });

  const assignBranchMutation = useMutation({
    mutationFn: ({ id, branchId }) => userService.assignBranch(id, branchId),
    onSuccess: () => {
      showToast({ title: 'Branch assigned', type: 'success' });
      invalidate();
    },
    onError: (err) => showToast({ title: 'Branch assignment failed', description: err.message, type: 'destructive' }),
  });

  const users = usersQuery.data?.content ?? [];
  const total = usersQuery.data?.totalElements ?? 0;
  const pageSize = usersQuery.data?.size ?? 20;

  const set = (field) => (e) => setForm((prev) => ({ ...prev, [field]: e.target.value }));

  const submitCreate = (event) => {
    event.preventDefault();
    setFormError(null);
    if (!form.firstName.trim() || !form.lastName.trim() || !form.email.trim()) {
      setFormError('First name, last name and email are required.');
      return;
    }
    if (form.password.length < 8) {
      setFormError('Password must be at least 8 characters.');
      return;
    }
    if (!form.roleCode) {
      setFormError('Please choose a staff role.');
      return;
    }

    createMutation.mutate({
      organizationId: organization?.id,
      firstName: form.firstName.trim(),
      middleName: form.middleName.trim() || null,
      lastName: form.lastName.trim(),
      email: form.email.trim(),
      phone: form.phone.trim() || null,
      password: form.password,
      mustChangePassword: true,
      roleCode: form.roleCode,
      // Admins create staff in their own branch; owners choose explicitly.
      branchId: isAdmin ? (selectedBranch?.id ?? null) : (form.branchId || null),
    });
  };

  const handleResetPassword = (user) => {
    const password = window.prompt(`Set a new password for ${user.email}`);
    if (!password) return;
    resetPasswordMutation.mutate({ id: user.id, password });
  };

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Staff Accounts</h1>
          <p className="text-slate-600 text-sm mt-1">
            {isAdmin
              ? `You manage staff for ${selectedBranch?.name || 'your branch'}.`
              : `Manage staff accounts for ${organization?.name || 'this hospital'}.`}
          </p>
        </div>
        <Button variant="primary" onClick={() => setCreating((v) => !v)}>
          {creating ? 'Close' : 'Add Staff'}
        </Button>
      </div>

      {creating && (
        <form onSubmit={submitCreate} className="mb-8 rounded-xl border border-slate-200 bg-white p-6 space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">New staff account</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Input label="First name" required value={form.firstName} onChange={set('firstName')} />
            <Input label="Middle name" value={form.middleName} onChange={set('middleName')} />
            <Input label="Last name" required value={form.lastName} onChange={set('lastName')} />
            <Input label="Email" type="email" required value={form.email} onChange={set('email')} />
            <Input label="Phone" value={form.phone} onChange={set('phone')} />
            <Input
              label="Initial password"
              type="password"
              required
              value={form.password}
              onChange={set('password')}
            />
            <Select
              label="Staff role"
              value={form.roleCode}
              onChange={(v) => setForm((prev) => ({ ...prev, roleCode: v }))}
              options={STAFF_ROLES}
            />
            {!isAdmin && (
              <Select
                label="Branch"
                value={form.branchId}
                onChange={(v) => setForm((prev) => ({ ...prev, branchId: v }))}
                options={branchOptions}
              />
            )}
            {isAdmin && (
              <div className="space-y-1.5">
                <span className="block text-sm font-medium text-slate-900 mb-1">Branch</span>
                <p className="rounded-md bg-slate-50 border border-slate-200 px-3 py-2 text-sm text-slate-700">
                  {selectedBranch?.name || 'Your assigned branch'}
                </p>
              </div>
            )}
          </div>

          {formError && (
            <p role="alert" className="text-sm text-red-600">
              {formError}
            </p>
          )}

          <div className="flex justify-end">
            <Button type="submit" variant="primary" disabled={createMutation.isPending}>
              {createMutation.isPending ? 'Creating…' : 'Create Account'}
            </Button>
          </div>
        </form>
      )}

      <div className="mb-4 flex flex-wrap items-center gap-3">
        <Select
          label="Status"
          value={statusFilter}
          onChange={(v) => {
            setStatusFilter(v);
            setPage(0);
          }}
          options={[
            { value: '', label: 'All' },
            { value: 'ACTIVE', label: 'Active' },
            { value: 'INACTIVE', label: 'Inactive' },
          ]}
        />
        {!isAdmin && branchOptions.length > 0 && (
          <Select
            label="Branch"
            value={branchFilter}
            onChange={(v) => {
              setBranchFilter(v);
              setPage(0);
            }}
            options={[{ value: '', label: 'All branches' }, ...branchOptions]}
          />
        )}
      </div>

      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Name</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Email</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Roles</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Branches</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Status</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Actions</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {usersQuery.isLoading ? (
              <tr>
                <td colSpan="6" className="px-6 py-6 text-center text-slate-500">
                  Loading staff…
                </td>
              </tr>
            ) : usersQuery.isError ? (
              <tr>
                <td colSpan="6" className="px-6 py-6 text-center text-red-600">
                  {usersQuery.error.message || 'Failed to load staff accounts.'}
                </td>
              </tr>
            ) : users.length === 0 ? (
              <tr>
                <td colSpan="6" className="px-6 py-6 text-center text-slate-500">
                  No staff accounts found.
                </td>
              </tr>
            ) : (
              users.map((user) => (
                <tr key={user.id}>
                  <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">
                    {[user.firstName, user.middleName, user.lastName].filter(Boolean).join(' ') || '—'}
                  </td>
                  <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">{user.email}</td>
                  <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">
                    {(user.roles || []).map((r) => r.name || r.code).join(', ') || '—'}
                  </td>
                  <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                    {(user.branches || []).map((b) => b.name).join(', ') || '—'}
                  </td>
                  <td className="px-6 py-4 whitespace-nowrap">
                    <span
                      className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                        user.status === 'ACTIVE' ? 'bg-green-100 text-green-800' : 'bg-slate-100 text-slate-800'
                      }`}
                    >
                      {user.status}
                    </span>
                  </td>
                  <td className="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
                    <div className="flex items-center justify-end gap-2">
                      <Button
                        variant="link"
                        size="sm"
                        onClick={() =>
                          statusMutation.mutate({
                            id: user.id,
                            status: user.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
                          })
                        }
                      >
                        {user.status === 'ACTIVE' ? 'Disable' : 'Enable'}
                      </Button>
                      <Button variant="link" size="sm" onClick={() => handleResetPassword(user)}>
                        Reset password
                      </Button>
                      {isOwner && branchOptions.length > 0 && (
                        <select
                          className="rounded-md border border-slate-300 px-2 py-1 text-xs"
                          defaultValue=""
                          onChange={(e) => {
                            if (!e.target.value) return;
                            assignBranchMutation.mutate({ id: user.id, branchId: e.target.value });
                            e.target.value = '';
                          }}
                        >
                          <option value="" disabled>
                            Assign branch…
                          </option>
                          {branchOptions.map((b) => (
                            <option key={b.value} value={b.value}>
                              {b.label}
                            </option>
                          ))}
                        </select>
                      )}
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      <div className="mt-4 flex items-center justify-between text-sm text-slate-600">
        <span>
          Showing {users.length} of {total}
        </span>
        <div className="flex gap-2">
          <Button variant="secondary" size="sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
            Previous
          </Button>
          <Button
            variant="secondary"
            size="sm"
            disabled={users.length < pageSize || (page + 1) * pageSize >= total}
            onClick={() => setPage((p) => p + 1)}
          >
            Next
          </Button>
        </div>
      </div>
    </div>
  );
}
