import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';
import { useNavigate, useParams } from 'react-router-dom';

export default function LaboratoryPackageFormPage() {
  const client = useQueryClient();
  const navigate = useNavigate();
  const { id } = useParams();
  const [form, setForm] = useState({ code: '', name: '', description: '', catalogStatus: 'ACTIVE', testIds: [] });
  const [tests, setTests] = useState([]);
  const [selectedTestIds, setSelectedTestIds] = useState([]);
  const catalog = useQuery({ queryKey: ['laboratory', 'catalog-all'], queryFn: () => laboratoryApi.tests({ size: 200 }) });
  const editMutation = useMutation({
    mutationFn: ({ body }) => laboratoryApi.updatePackage(id, body),
    onSuccess: () => { client.invalidateQueries({ queryKey: ['laboratory'] }); navigate('/hospital-admin/laboratory-packages'); },
  });
  const create = useMutation({
    mutationFn: (body) => laboratoryApi.createPackage({ packageRequest: { code: body.code, name: body.name, description: body.description, catalogStatus: body.catalogStatus }, composition: { testIds: body.testIds } }),
    onSuccess: () => { client.invalidateQueries({ queryKey: ['laboratory'] }); navigate('/hospital-admin/laboratory-packages'); },
  });
  const error = catalog.error || editMutation.error || create.error;
  const isEdit = !!id;
  const save = () => {
    const payload = { ...form, testIds: selectedTestIds };
    if (isEdit) editMutation.mutate({ body: payload }); else create.mutate(payload);
  };
  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">{isEdit ? 'Edit Package' : 'Create Laboratory Package'}</h1>
        <p>Define package metadata and select included tests (at least one).</p>
      </header>
      {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
      <form className="grid gap-4 rounded-xl border bg-white p-5 md:grid-cols-2" onSubmit={(e) => { e.preventDefault(); save(); }}>
        <label className="grid gap-1">Package code <input className="rounded border p-2" required maxLength={50} value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} /></label>
        <label className="grid gap-1">Package name <input className="rounded border p-2" required maxLength={200} value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} /></label>
        <label className="grid gap-1 col-span-2">Description <textarea className="rounded border p-2" maxLength={2000} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} /></label>
        <label className="grid gap-1">Catalog status <select className="rounded border p-2" value={form.catalogStatus} onChange={(e) => setForm({ ...form, catalogStatus: e.target.value })}>
          <option>ACTIVE</option><option>INACTIVE</option>
        </select></label>
        <label className="grid gap-1 col-span-2">Included tests <p className="text-xs text-slate-500">Select at least one active test.</p>
          <div className="overflow-auto max-h-48 rounded border border-slate-300 p-2">
            {(catalog.data?.items || catalog.data?.content || []).map((t) => (
              <label key={t.id} className="flex items-center gap-2 p-1 hover:bg-slate-50 rounded">
                <input type="checkbox" checked={selectedTestIds.includes(t.id)} onChange={(e) => {
                  setSelectedTestIds(e.target.checked ? [...selectedTestIds, t.id] : selectedTestIds.filter((x) => x !== t.id));
                }} />
                <span>{t.code} — {t.name}</span>
              </label>
            ))}
          </div>
        </label>
        <div className="col-span-2 flex gap-4">
          <button disabled={create.isPending || (edit ? edit.isPending : false)} className="rounded bg-blue-700 px-4 py-2 text-white">Save package</button>
          <button type="button" onClick={() => navigate('/hospital-admin/laboratory-packages')} className="rounded border p-2">Cancel</button>
        </div>
        <p className="col-span-2 text-xs text-red-600">{selectedTestIds.length === 0 ? 'Select at least one test.' : selectedTestIds.length + ' test(s) selected'}</p>
      </form>
    </div>
  );
}
