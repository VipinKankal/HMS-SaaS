import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { MailPlus, UserRound } from 'lucide-react';
import {
  getStaffRoleOptions,
  listDepartments,
  listShiftDefinitions,
  onboardStaff,
} from '../../../api/staff.api';
import { useSession } from '../../../shared/hooks/useSession';
import { Field, PageHead, Panel, inputClass } from '../../../shared/components/ui';

const EMPTY_FORM = {
  firstName: '',
  middleName: '',
  lastName: '',
  email: '',
  phone: '',
  employeeCode: '',
  roleCode: '',
  branchId: '',
  departmentId: '',
  doctorLevel: '',
  shiftDefinitionId: '',
};

export default function OnboardingPage() {
  const { branches: sessionBranches, selectedBranch } = useSession();
  const [form, setForm] = useState(EMPTY_FORM);
  const [created, setCreated] = useState(null);

  const roleOptions = useQuery({ queryKey: ['hospital-admin', 'role-options'], queryFn: getStaffRoleOptions });
  const departments = useQuery({
    queryKey: ['hospital-admin', 'departments', selectedBranch],
    queryFn: () => listDepartments({ branchId: selectedBranch, status: 'ACTIVE', page: 0, size: 100 }),
    enabled: form.roleCode === 'DOCTOR' && Boolean(selectedBranch),
  });

  const currentBranch = (sessionBranches || []).find((branch) => branch.id === selectedBranch);

  // A Hospital Admin may onboard staff only for the branch currently selected
  // in their workspace. Keep the submitted branch fixed to that scope.
  useEffect(() => {
    setForm((previous) => {
      if (previous.branchId === (selectedBranch || '')) return previous;
      return {
        ...previous,
        branchId: selectedBranch || '',
        departmentId: '',
        shiftDefinitionId: '',
      };
    });
  }, [selectedBranch]);

  const shifts = useQuery({
    queryKey: ['hospital-admin', 'shift-definitions', form.branchId],
    queryFn: () => listShiftDefinitions(form.branchId || undefined),
    enabled: Boolean(form.branchId),
  });

  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));
  const setRole = (event) => {
    const roleCode = event.target.value;
    setForm((previous) => ({
      ...previous,
      roleCode,
      // A department applies only to doctors; never retain a previous value
      // when the administrator switches to another staff role.
      departmentId: roleCode === 'DOCTOR' ? previous.departmentId : '',
      doctorLevel: roleCode === 'DOCTOR' ? previous.doctorLevel : '',
    }));
  };

  const mutation = useMutation({
    mutationFn: () =>
      onboardStaff({
        firstName: form.firstName.trim(),
        middleName: form.middleName.trim() || undefined,
        lastName: form.lastName.trim(),
        email: form.email.trim(),
        phone: form.phone.trim() || undefined,
        employeeCode: form.employeeCode.trim() || undefined,
        roleCode: form.roleCode,
        branchId: form.branchId || undefined,
        departmentId: form.roleCode === 'DOCTOR' ? form.departmentId || undefined : undefined,
        doctorLevel: form.roleCode === 'DOCTOR' ? form.doctorLevel || undefined : undefined,
        shiftDefinitionId: form.shiftDefinitionId || undefined,
      }),
    onSuccess: (staff) => setCreated(staff),
  });

  if (created) {
    return (
      <div className="space-y-5">
        <PageHead title="Invitation sent" subtitle="The staff member now has a single-use activation invitation." />
        <Panel>
          <div className="flex flex-col items-center px-4 py-10 text-center">
            <span className="flex h-12 w-12 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
              <UserRound size={22} />
            </span>
            <p className="mt-3 text-sm font-semibold text-slate-900">
              {created.email} has been invited as {created.roleCode?.replaceAll('_', ' ')}
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Invitation status: {(created.invitationStatus || '').replaceAll('_', ' ')}
              {created.invitationExpiresAt ? ` · expires ${new Date(created.invitationExpiresAt).toLocaleString()}` : ''}
            </p>
            <div className="mt-5 flex flex-wrap justify-center gap-2">
              <button
                type="button"
                onClick={() => { setCreated(null); setForm(EMPTY_FORM); }}
                className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
              >
                Add another staff member
              </button>
              <Link
                to="/hospital-admin/invitations"
                className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                View invitations
              </Link>
            </div>
          </div>
        </Panel>
      </div>
    );
  }

  return (
    <div className="space-y-5">
      <PageHead
        title={
          <span className="flex flex-wrap items-center gap-2">
            Add Staff
            <span className="rounded-full border border-blue-200 bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-700">
              {currentBranch ? `Branch: ${currentBranch.name}` : 'Loading branch…'}
            </span>
          </span>
        }
        subtitle="Create a pending staff profile and send a single-use invitation email."
        actions={
          <Link
            to="/hospital-admin/invitations"
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            View invitations
          </Link>
        }
      />

      <Panel>
        <form
          className="space-y-5 px-4 py-5"
          onSubmit={(event) => { event.preventDefault(); mutation.mutate(); }}
        >
          {mutation.isError && (
            <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">
              {mutation.error?.message || 'Unable to onboard this staff member.'}
            </p>
          )}

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Field label="First name" required>
              <input required value={form.firstName} onChange={set('firstName')} className={inputClass} />
            </Field>
            <Field label="Middle name">
              <input value={form.middleName} onChange={set('middleName')} className={inputClass} />
            </Field>
            <Field label="Last name" required>
              <input required value={form.lastName} onChange={set('lastName')} className={inputClass} />
            </Field>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Field label="Email" required hint="Invitation is delivered here">
              <input required type="email" value={form.email} onChange={set('email')} className={inputClass} />
            </Field>
            <Field label="Phone">
              <input value={form.phone} onChange={set('phone')} className={inputClass} />
            </Field>
            <Field label="Employee code">
              <input value={form.employeeCode} onChange={set('employeeCode')} className={inputClass} />
            </Field>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Field label="Role" required>
              <select required value={form.roleCode} onChange={setRole} className={inputClass}>
                <option value="">Select role</option>
                {(roleOptions.data || []).map((role) => (
                  <option key={role.code} value={role.code}>{role.name}</option>
                ))}
              </select>
            </Field>
            {form.roleCode === 'DOCTOR' && (
              <Field label="Doctor level">
                <select value={form.doctorLevel} onChange={set('doctorLevel')} className={inputClass}>
                  <option value="">Select doctor level</option>
                  {['Junior Assistant', 'Senior Assistant', 'Junior Resident', 'Senior Resident', 'Registrar', 'Junior Consultant', 'Consultant', 'Senior Consultant', 'Assistant Professor', 'Associate Professor', 'Professor', 'Head of Department'].map((level) => (
                    <option key={level} value={level}>{level}</option>
                  ))}
                </select>
              </Field>
            )}
            {form.roleCode === 'DOCTOR' && (
              <Field label="Department">
                <select value={form.departmentId} onChange={set('departmentId')} className={inputClass}>
                  <option value="">No department</option>
                  {(departments.data?.content || []).map((dept) => (
                    <option key={dept.id} value={dept.id}>{dept.name}</option>
                  ))}
                </select>
              </Field>
            )}
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Field label="Initial shift" hint="Optional first duty assignment">
              <select
                value={form.shiftDefinitionId}
                onChange={set('shiftDefinitionId')}
                className={inputClass}
                disabled={!form.branchId}
              >
                <option value="">{form.branchId ? 'No shift' : 'Select a branch first'}</option>
                {(shifts.data || []).filter((shift) => shift.status !== 'INACTIVE').map((shift) => (
                  <option key={shift.id} value={shift.id}>{shift.name} ({shift.startTime}–{shift.endTime})</option>
                ))}
              </select>
            </Field>
          </div>

          <div className="flex items-center justify-between gap-3 border-t border-slate-100 pt-4">
            <p className="flex items-center gap-1.5 text-xs text-slate-500">
              <MailPlus size={14} className="text-slate-400" />
              An activation email with a single-use link is sent on submit.
            </p>
            <button
              type="submit"
              disabled={mutation.isPending}
              className="rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {mutation.isPending ? 'Sending invitation…' : 'Send invitation'}
            </button>
          </div>
        </form>
      </Panel>
    </div>
  );
}
