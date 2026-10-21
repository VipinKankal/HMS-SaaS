import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, RefreshCw } from 'lucide-react';
import { createDepartment, listDepartments } from '../../../api/staff.api';
import { useSession } from '../../../shared/hooks/useSession';
import { EmptyState, ErrorState, LoadingState, PageHead, Panel, inputClass } from '../../../shared/components/ui';

const EMPTY_FORM = { name: '' };

function departmentCode(name) {
  return name.trim().toUpperCase().replace(/[^A-Z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 50);
}

export default function DepartmentsPage() {
  const queryClient = useQueryClient();
  const { branches, selectedBranch } = useSession();
  const [form, setForm] = useState(EMPTY_FORM);
  const currentBranch = (branches || []).find((branch) => branch.id === selectedBranch);
  const departments = useQuery({
    queryKey: ['hospital-admin', 'departments', selectedBranch],
    queryFn: () => listDepartments({ branchId: selectedBranch, page: 0, size: 100 }),
    enabled: Boolean(selectedBranch),
  });
  const create = useMutation({
    mutationFn: () => createDepartment({
      name: form.name.trim(),
      // The API requires a code, but Hospital Admins manage departments by name.
      // Generate a stable internal code instead of exposing another field.
      code: departmentCode(form.name),
      status: 'ACTIVE',
    }),
    onSuccess: () => {
      setForm(EMPTY_FORM);
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'departments', selectedBranch] });
    },
  });
  const set = (key) => (event) => setForm((previous) => ({ ...previous, [key]: event.target.value }));

  return <div className="space-y-5">
    <PageHead
      title="Departments"
      subtitle={currentBranch ? `Manage departments for ${currentBranch.name}.` : 'Select a branch to manage departments.'}
      actions={<button type="button" onClick={() => departments.refetch()} className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"><RefreshCw size={15} className={departments.isFetching ? 'animate-spin' : ''}/>Refresh</button>}
    />
    <Panel title="Add Department" description="New departments are available for Doctor onboarding in this branch.">
      <form className="p-4" onSubmit={(event) => { event.preventDefault(); create.mutate(); }}>
        <label className="block max-w-md text-sm font-medium text-slate-700">Department name<input required value={form.name} onChange={set('name')} placeholder="General Surgery" className={inputClass + ' mt-1'} /></label>
        <div className="mt-4"><button type="submit" disabled={!selectedBranch || create.isPending} className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"><Plus size={16}/>{create.isPending ? 'Adding…' : 'Add Department'}</button>{create.isError && <p role="alert" className="mt-2 text-sm text-red-700">{create.error?.message || 'Unable to add department.'}</p>}</div>
      </form>
    </Panel>
    <Panel title="Department list">
      {departments.isLoading && <LoadingState label="Loading departments…" />}
      {departments.isError && <ErrorState message={departments.error?.message || 'Unable to load departments.'} onRetry={() => departments.refetch()} />}
      {!departments.isLoading && !departments.isError && !(departments.data?.content || []).length && <EmptyState title="No departments yet" hint="Add General Surgery or another department for this branch." />}
      {!!departments.data?.content?.length && <div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead className="bg-slate-50 text-xs uppercase text-slate-500"><tr><th className="px-4 py-3">Department name</th><th className="px-4 py-3">Status</th></tr></thead><tbody>{departments.data.content.map((department) => <tr className="border-t border-slate-100" key={department.id}><td className="px-4 py-3 font-medium text-slate-900">{department.name}</td><td className="px-4 py-3 text-slate-600">{department.status}</td></tr>)}</tbody></table></div>}
    </Panel>
  </div>;
}
