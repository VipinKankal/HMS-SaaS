import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { radiologyService } from '../../../api/radiology.api';
import { useRoomScope } from '../rooms/roomQueries';

const base = '/hospital-admin/radiology-catalog';
const statuses = ['ACTIVE', 'INACTIVE'];
const empty = { code: '', name: '', categoryId: '', modalityId: '', bodyPart: '', imagingProtocol: '', contrastRequirement: '', patientPreparation: '', durationMinutes: '', reportingTurnaround: '', equipmentRequirements: '', reportingDepartment: '', safetyFlags: '', eligibilityNotes: '', description: '', internalNotes: '', status: 'ACTIVE' };

function ErrorBox({ error, retry }) { return <div role="alert" className="rounded border border-red-300 bg-red-50 p-4">{error?.message || 'Unable to load radiology services.'} <button className="underline" onClick={retry}>Retry</button></div>; }

// Searchable select for master data (category or modality).
function MasterSelect({ value, onChange, items, label, required }) {
  const [filter, setFilter] = useState('');
  const [open, setOpen] = useState(false);
  const filtered = useMemo(() => items.filter((c) => `${c.code || ''} ${c.name || ''}`.toLowerCase().includes(filter.toLowerCase())), [items, filter]);
  const selected = items.find((c) => c.id === value);
  return (
    <div className="grid gap-1" role="group" aria-label={label}>
      <label className={`text-sm font-medium text-slate-700 ${required ? '' : 'text-slate-500'}`}>{label}{required ? ' *' : ''}</label>
      <div className="relative">
        <input
          role="combobox"
          aria-expanded={open}
          disabled={false}
          value={selected ? `${selected.code || ''} — ${selected.name || ''}` : filter}
          onChange={(e) => { setFilter(e.target.value); setOpen(true); }}
          onBlur={() => setTimeout(() => setOpen(false), 120)}
          className="mt-1 block w-full rounded border p-2 cursor-pointer"
          readOnly
        />
        {open && (
          <ul role="listbox" className="absolute z-10 mt-1 w-full rounded border bg-white max-h-48 overflow-auto shadow">
            {filtered.length === 0 ? <li role="none" className="p-2 text-xs text-slate-500">No matching options</li> : filtered.map((c) => (
              <li key={c.id} role="option" className="cursor-pointer select-none p-2 text-sm hover:bg-blue-50 hover:text-blue-700" onClick={() => { onChange(c.id); setOpen(false); }}>
                <div className="font-medium">{c.code || ''}</div>
                <div className="text-xs text-slate-500">{c.name || ''}</div>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}

export function RadiologyCatalogPage() {
  const { key, branch } = useRoomScope();
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [form, setForm] = useState(null);
  const [editId, setEditId] = useState(null);
  const [page, setPage] = useState(0);
  const client = useQueryClient();
  const categoriesQuery = useQuery({ queryKey: [...key, 'radiology-categories'], queryFn: () => radiologyService.listProcedureCategories({ size: 100 }), enabled: Boolean(branch?.id) });
  const modalitiesQuery = useQuery({ queryKey: [...key, 'radiology-modalities'], queryFn: () => radiologyService.listModalities({ size: 100 }), enabled: Boolean(branch?.id) });
  const categoryNameById = useMemo(() => {
    const categories = (categoriesQuery.data?.content || categoriesQuery.data?.items || []);
    return new Map(categories.map((c) => [c.id, c.name]));
  }, [categoriesQuery.data]);
  const modalityNameById = useMemo(() => {
    const modalities = (modalitiesQuery.data?.content || modalitiesQuery.data?.items || []);
    return new Map(modalities.map((m) => [m.id, `${m.code || ''} — ${m.name || ''}`]));
  }, [modalitiesQuery.data]);
  const query = useQuery({ queryKey: [...key, 'radiology-catalog', status, page], enabled: Boolean(branch?.id), queryFn: () => radiologyService.listProcedures({ page, size: 20, status: status || undefined }) });
  const save = useMutation({ mutationFn: (body) => editId ? radiologyService.updateProcedure(editId, body) : radiologyService.createProcedure(body), onSuccess: () => { setForm(null); setEditId(null); client.invalidateQueries({ queryKey: key }); toast.success(editId ? 'Service updated' : 'Service created'); }, onError: (e) => toast.error(e.message || 'Unable to save service.') });
  const toggle = useMutation({ mutationFn: ({ id, state }) => radiologyService.setProcedureStatus(id, state), onSuccess: () => { client.invalidateQueries({ queryKey: key }); } });
  const [selectedIds, setSelectedIds] = useState(new Set());
  const [bulkEditOpen, setBulkEditOpen] = useState(false);
  const [bulkEditFields, setBulkEditFields] = useState({});
  const [bulkEditValues, setBulkEditValues] = useState({});
  const [bulkEditError, setBulkEditError] = useState(null);
  const bulkEditMutation = useMutation({
    mutationFn: () => {
      const updates = Array.from(selectedIds).map((id) => {
        const t = (query.data?.content || []).find((c) => c.id === id);
        const item = { id, version: t ? t.version : 1 };
        Object.keys(bulkEditFields).forEach((field) => {
          if (bulkEditFields[field]) item[field] = bulkEditValues[field] || null;
        });
        return item;
      });
      return radiologyService.updateProceduresBulk(updates);
    },
    onSuccess: () => {
      setSelectedIds(new Set());
      setBulkEditOpen(false);
      setBulkEditFields({});
      setBulkEditValues({});
      client.invalidateQueries({ queryKey: key });
    },
    onError: (e) => setBulkEditError(e.message || 'Bulk update failed.'),
  });
  const toggleSelect = (id) => {
    const next = new Set(selectedIds);
    if (next.has(id)) next.delete(id); else next.add(id);
    setSelectedIds(next);
  };
  const selectAllPage = () => {
    const pageIds = new Set((query.data?.content || []).filter((t) => `${t.code} ${t.name}`.toLowerCase().includes(search.toLowerCase())).map((t) => t.id));
    if ([...pageIds].every((id) => selectedIds.has(id))) {
      pageIds.forEach((id) => selectedIds.delete(id));
    } else {
      pageIds.forEach((id) => selectedIds.add(id));
    }
    setSelectedIds(new Set(selectedIds));
  };
  const error = query.error || categoriesQuery.error || modalitiesQuery.error || save.error || toggle.error || bulkEditMutation.error;
  return <main className="mx-auto max-w-7xl space-y-5 p-4"><header className="flex flex-wrap items-center justify-between gap-3"><h1 className="text-2xl font-bold">Radiology Service Catalog</h1><p className="text-sm text-slate-600">Manage imaging service metadata. The Hospital Owner publishes radiology prices.</p><Link className="rounded bg-blue-700 px-4 py-2 text-white" to={`${base}/new`}>Create Service</Link></header>
    {!branch?.id && <p role="alert">An authenticated assigned branch is required.</p>}
    {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
    <section className="flex flex-wrap gap-3">
      {selectedIds.size > 0 && <span className="text-sm text-slate-600">{selectedIds.size} selected</span>}
      {selectedIds.size > 0 && <button className="rounded bg-purple-700 px-4 py-2 text-white" onClick={() => setBulkEditOpen(true)}>Bulk edit {selectedIds.size}</button>}
      <input aria-label="Search radiology service" placeholder="Search name or code" value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} className="rounded border p-2" />
      <select aria-label="Status" value={status} onChange={e => { setStatus(e.target.value); setPage(0); }} className="rounded border p-2"><option value="">All statuses</option>{statuses.map(s => <option key={s}>{s}</option>)}</select>
      <label>Search this page <input className="rounded border p-2 ml-1" value={search} onChange={e => setSearch(e.target.value)} /></label>
    </section>
    {categoriesQuery.isLoading || modalitiesQuery.isLoading ? <p role="status">Loading master data…</p> : categoriesQuery.isError || modalitiesQuery.isError ? <ErrorBox error={categoriesQuery.error || modalitiesQuery.error} retry={() => {}} /> : <><div className="overflow-x-auto rounded border"><table className="w-full text-left text-sm"><thead><tr><th className="p-3"><input type="checkbox" checked={selectedIds.size > 0 && (query.data?.content || []).filter((t) => `${t.code} ${t.name}`.toLowerCase().includes(search.toLowerCase())).every((t) => selectedIds.has(t.id))} onChange={selectAllPage} /></th>{['Code', 'Name', 'Category', 'Modality', 'Duration (min)', 'Pricing', 'Status', 'Actions'].map(x => <th key={x} className="p-3">{x}</th>)}</tr></thead><tbody>{(query.data?.content || []).filter((t) => `${t.code} ${t.name}`.toLowerCase().includes(search.toLowerCase())).map((t) => <tr key={t.id} className="border-t"><td className="p-3"><input type="checkbox" checked={selectedIds.has(t.id)} onChange={() => toggleSelect(t.id)} /></td><td className="p-3">{t.code}</td><td>{t.name}</td><td className="p-3">{categoryNameById.get(t.categoryId) || (t.categoryId ? 'Unknown category' : '—')}</td><td className="p-3">{modalityNameById.get(t.modalityId) || (t.modalityId ? 'Unknown modality' : '—')}</td><td>{t.durationMinutes ?? '—'}</td><td>{t.pricingStatus ?? 'PRICING_REQUIRED'}</td><td>{t.status}</td><td className="space-x-2 p-3"><Link className="text-blue-700 underline" to={`${base}/${t.id}`}>View</Link><Link className="text-blue-700 underline" to={`${base}/${t.id}/edit`}>Edit</Link><button onClick={() => toggle.mutate({ id: t.id, state: t.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' })} disabled={toggle.isPending}>{t.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}</button></td></tr>)}</tbody></table>{!(query.data?.content || []).length && <p className="p-4">No radiology services found. Create a catalog entry to begin.</p>}</div><div className="flex items-center gap-3"><button disabled={!page} onClick={() => setPage(page - 1)}>Previous</button><span>Page {page + 1} of {Math.max(1, query.data?.totalPages || 0)}</span><button disabled={page + 1 >= (query.data?.totalPages || 0)} onClick={() => setPage(page + 1)}>Next</button></div></>}

{bulkEditOpen && (
        <section className="rounded-xl border bg-white p-5 mt-4">
          <h2 className="text-lg font-semibold mb-3">Bulk edit {selectedIds.size} radiology services</h2>
          {bulkEditError && <p role="alert" className="text-red-700 mb-3">{bulkEditError}</p>}
          <p className="text-sm text-slate-600 mb-3">Select fields to update. All selected records will receive the same values.</p>
          <div className="grid gap-3 md:grid-cols-2">
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.name} onChange={(e) => setBulkEditFields({ ...bulkEditFields, name: e.target.checked })} /> <span>Service name</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.name || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, name: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.code} onChange={(e) => setBulkEditFields({ ...bulkEditFields, code: e.target.checked })} /> <span>Service code</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.code || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, code: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.bodyPart} onChange={(e) => setBulkEditFields({ ...bulkEditFields, bodyPart: e.target.checked })} /> <span>Body part</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.bodyPart || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, bodyPart: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.contrastRequirement} onChange={(e) => setBulkEditFields({ ...bulkEditFields, contrastRequirement: e.target.checked })} /> <span>Contrast requirement</span><select className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.contrastRequirement || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, contrastRequirement: e.target.value })}><option value="">—</option><option>Required</option><option>Not required</option><option>Optional</option></select></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.reportingDepartment} onChange={(e) => setBulkEditFields({ ...bulkEditFields, reportingDepartment: e.target.checked })} /> <span>Reporting department</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.reportingDepartment || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, reportingDepartment: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.status} onChange={(e) => setBulkEditFields({ ...bulkEditFields, status: e.target.checked })} /> <span>Status</span><select className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.status || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, status: e.target.value })}><option value="">—</option><option>ACTIVE</option><option>INACTIVE</option></select></label>
          </div>
          <div className="mt-4 p-3 rounded border bg-slate-50">
            <p className="text-sm font-medium mb-2">Preview ({selectedIds.size} records):</p>
            <ul className="text-xs text-slate-600 max-h-40 overflow-auto">
              {Array.from(selectedIds).slice(0, 10).map((id) => {
                const t = (query.data?.content || []).find((c) => c.id === id);
                const changed = Object.keys(bulkEditFields).filter((f) => bulkEditFields[f] && bulkEditValues[f] !== undefined);
                return <li key={id}>{t?.code || id} — {changed.length > 0 ? changed.join(', ') : 'no changes selected'}</li>;
              })}
              {selectedIds.size > 10 && <li className="text-slate-400">…and {selectedIds.size - 10} more</li>}
            </ul>
          </div>
          <div className="flex gap-3 mt-4">
            <button disabled={bulkEditMutation.isPending} className="rounded bg-purple-700 px-4 py-2 text-white" onClick={() => bulkEditMutation.mutate()}>Apply bulk update</button>
            <button className="rounded border p-2" onClick={() => setBulkEditOpen(false)}>Cancel</button>
          </div>
          {bulkEditMutation.isPending && <p className="text-sm text-slate-500 mt-2">Updating services…</p>}
        </section>
      )}
  </main>;
}

export function RadiologyEditorPage() {
  const { id } = useParams();
  const { key, branch } = useRoomScope();
  const existing = useQuery({ queryKey: [...key, 'radiology', id], queryFn: () => radiologyService.getProcedure(id), enabled: Boolean(id) && Boolean(branch?.id) });
  const categoriesQuery = useQuery({ queryKey: [...key, 'radiology-categories'], queryFn: () => radiologyService.listProcedureCategories({ size: 100 }), enabled: Boolean(branch?.id) });
  const modalitiesQuery = useQuery({ queryKey: [...key, 'radiology-modalities'], queryFn: () => radiologyService.listModalities({ size: 100 }), enabled: Boolean(branch?.id) });
  const categories = (categoriesQuery.data?.content || categoriesQuery.data?.items || []);
  const modalities = (modalitiesQuery.data?.content || modalitiesQuery.data?.items || []);
  const [form, setForm] = useState(empty);
  const [initialized, setInitialized] = useState(false);
  const [error, setError] = useState('');
  if (existing.data && !initialized) {
    setForm({ ...empty, ...existing.data, categoryId: existing.data.categoryId || '', modalityId: existing.data.modalityId || '', durationMinutes: existing.data.durationMinutes == null ? '' : String(existing.data.durationMinutes) });
    setInitialized(true);
  }
  if (form.categoryId && !categories.some((c) => c.id === form.categoryId)) setForm({ ...form, categoryId: '' });
  if (form.modalityId && !modalities.some((m) => m.id === form.modalityId)) setForm({ ...form, modalityId: '' });
  const client = useQueryClient();
  const navigate = useNavigate();
  const mutation = useMutation({
    mutationFn: (body) => (id ? radiologyService.updateProcedure(id, body) : radiologyService.createProcedure(body)),
    onSuccess: async (w) => {
      await client.invalidateQueries({ queryKey: key });
      toast.success(id ? 'Service updated' : 'Service created');
      navigate(`${base}/${w.id}`);
    },
    onError: (e) => setError(e.message || 'Unable to save service.'),
  });
  function submit(e) {
    e.preventDefault(); setError('');
    if (!form.name.trim() || form.name.trim().length < 3) { setError('Enter a service name (at least 3 characters).'); return; }
    if (!/^[A-Z0-9][A-Z0-9_-]{1,49}$/.test(form.code.trim().toUpperCase())) { setError('Service code must be 2–50 letters, numbers, underscores, or hyphens.'); return; }
    const body = { ...form, name: form.name.trim(), code: form.code.trim().toUpperCase(), categoryId: form.categoryId || null, modalityId: form.modalityId || null, durationMinutes: form.durationMinutes === '' ? null : Number(form.durationMinutes) };
    mutation.mutate(body);
  }
  if (!branch?.id) return <p>An authenticated assigned branch is required.</p>;
  if (existing.isError) return <ErrorBox error={existing.error} retry={existing.refetch} />;
  if (id && existing.isLoading) return <p role="status">Loading service…</p>;
  if (categoriesQuery.isLoading || modalitiesQuery.isLoading) return <p role="status">Loading master data…</p>;
  return <main className="mx-auto max-w-3xl space-y-4 p-4"><Link className="text-blue-700 underline" to={id ? `${base}/${id}` : base}>Back</Link><h1 className="text-2xl font-bold">{id ? 'Edit Radiology Service' : 'Create Radiology Service'}</h1><label className="block">Assigned Branch<input readOnly value={branch?.name || branch?.id} className="mt-1 block w-full rounded border bg-slate-100 p-2" /></label>{error && <p role="alert" className="text-red-700">{error}</p>}<form onSubmit={submit} className="grid gap-4 md:grid-cols-3">{[['name', 'Service Name'], ['code', 'Service Code']].map(([name, label]) => <label key={name}>{label} *<input required disabled={name === 'code' && !!id} value={form[name] ?? ''} onChange={e => setForm({ ...form, [name]: name === 'code' ? e.target.value.toUpperCase() : e.target.value })} className="mt-1 block w-full rounded border p-2" /></label>)}<MasterSelect value={form.categoryId} onChange={(v) => setForm({ ...form, categoryId: v })} items={categories} label="Category" required /><MasterSelect value={form.modalityId} onChange={(v) => setForm({ ...form, modalityId: v })} items={modalities} label="Modality" /><label>Body part / anatomy <input className="mt-1 block w-full rounded border p-2" maxLength={100} value={form.bodyPart} onChange={e => setForm({ ...form, bodyPart: e.target.value })} /></label><label>Imaging protocol <textarea className="mt-1 block w-full rounded border p-2" maxLength={2000} value={form.imagingProtocol} onChange={e => setForm({ ...form, imagingProtocol: e.target.value })} /></label><label>Contrast requirement <select className="mt-1 block w-full rounded border p-2" value={form.contrastRequirement} onChange={e => setForm({ ...form, contrastRequirement: e.target.value })}><option value="">None specified</option><option>Required</option><option>Not required</option><option>Optional</option></select></label><label>Patient preparation <textarea className="mt-1 block w-full rounded border p-2" maxLength={4000} value={form.patientPreparation} onChange={e => setForm({ ...form, patientPreparation: e.target.value })} /></label><label>Duration (minutes) <input type="number" min="0" value={form.durationMinutes} onChange={e => setForm({ ...form, durationMinutes: e.target.value })} className="mt-1 block w-full rounded border p-2" /></label><label>Reporting turnaround <input className="mt-1 block w-full rounded border p-2" maxLength={100} value={form.reportingTurnaround} onChange={e => setForm({ ...form, reportingTurnaround: e.target.value })} /></label><label>Equipment / facility requirements <textarea className="mt-1 block w-full rounded border p-2" maxLength={2000} value={form.equipmentRequirements} onChange={e => setForm({ ...form, equipmentRequirements: e.target.value })} /></label><label>Reporting department <input className="mt-1 block w-full rounded border p-2" maxLength={100} value={form.reportingDepartment} onChange={e => setForm({ ...form, reportingDepartment: e.target.value })} /></label><label>Safety flags <textarea className="mt-1 block w-full rounded border p-2" maxLength={2000} value={form.safetyFlags} onChange={e => setForm({ ...form, safetyFlags: e.target.value })} /></label><label>Eligibility notes <textarea className="mt-1 block w-full rounded border p-2" maxLength={2000} value={form.eligibilityNotes} onChange={e => setForm({ ...form, eligibilityNotes: e.target.value })} /></label><label className="md:col-span-3">Description <textarea className="mt-1 block w-full rounded border p-2" maxLength={2000} value={form.description} onChange={e => setForm({ ...form, description: e.target.value })} /></label><label className="md:col-span-3">Internal notes <textarea className="mt-1 block w-full rounded border p-2" maxLength={4000} value={form.internalNotes} onChange={e => setForm({ ...form, internalNotes: e.target.value })} /></label><label>Status *<select disabled={!!id} value={form.status} onChange={e => setForm({ ...form, status: e.target.value })} className="mt-1 block w-full rounded border p-2"><option>ACTIVE</option><option>INACTIVE</option></select>{id && <small>Status transitions are managed through the guarded operational workflow.</small>}</label><div className="md:col-span-3"><p className="text-sm text-slate-500">Price, discount and tax are managed by the Hospital Owner through pricing management. This catalog stores clinical metadata only.</p></div><div className="flex items-end gap-4"><button disabled={save.isPending} className="rounded bg-blue-700 px-4 py-2 text-white">Save service metadata</button><button type="button" onClick={() => setForm(null)}>Cancel</button></div></form></main>;
}

export function RadiologyDetailsPage() {
  const { id } = useParams();
  const { key, branch } = useRoomScope();
  const procedure = useQuery({ queryKey: [...key, 'radiology', id], queryFn: () => radiologyService.getProcedure(id), enabled: Boolean(branch?.id) });
  const categoriesQuery = useQuery({ queryKey: [...key, 'radiology-categories'], queryFn: () => radiologyService.listProcedureCategories({ size: 100 }), enabled: Boolean(branch?.id) });
  const modalitiesQuery = useQuery({ queryKey: [...key, 'radiology-modalities'], queryFn: () => radiologyService.listModalities({ size: 100 }), enabled: Boolean(branch?.id) });
  const categoryNameById = useMemo(() => {
    const categories = (categoriesQuery.data?.content || categoriesQuery.data?.items || []);
    return new Map(categories.map((c) => [c.id, c.name]));
  }, [categoriesQuery.data]);
  const modalityNameById = useMemo(() => {
    const modalities = (modalitiesQuery.data?.content || modalitiesQuery.data?.items || []);
    return new Map(modalities.map((m) => [m.id, `${m.code || ''} — ${m.name || ''}`]));
  }, [modalitiesQuery.data]);
  const pricing = useQuery({ queryKey: [...key, 'radiology-pricing', id], queryFn: () => radiologyService.procedurePricingStatus(id), enabled: Boolean(branch?.id) && Boolean(id) });
  const audit = useQuery({ queryKey: [...key, 'radiology-audit', id], queryFn: () => radiologyService.auditLogs({ page: 0, size: 50 }), enabled: Boolean(branch?.id) });
  const radiologyAudit = useMemo(() => {
    const all = (audit.data?.content || audit.data?.items || []);
    return all.filter((a) => a.entityType === 'RadiologyProcedure' && a.entityId && a.entityId.toString() === id);
  }, [audit.data, id]);
  if (categoriesQuery.isLoading || modalitiesQuery.isLoading || procedure.isLoading || audit.isLoading) return <p role="status">Loading service…</p>;
  if (procedure.isError) return <ErrorBox error={procedure.error} retry={procedure.refetch} />;
  const p = procedure.data;
  return <main className="mx-auto max-w-5xl space-y-5 p-4"><Link className="text-blue-700 underline" to={base}>Back to Radiology Catalog</Link><header className="flex justify-between"><div><h1 className="text-2xl font-bold">{p.name}</h1><p>{p.code} · {p.status}</p></div><Link className="text-blue-700 underline" to={`${base}/${id}/edit`}>Edit Service</Link></header><section className="grid gap-3 rounded border p-4 md:grid-cols-3">{[['Code', p.code], ['Category', categoryNameById.get(p.categoryId) || (p.categoryId ? 'Unknown category' : '—')], ['Modality', modalityNameById.get(p.modalityId) || (p.modalityId ? 'Unknown modality' : '—')], ['Body part', p.bodyPart || '—'], ['Duration (minutes)', p.durationMinutes ?? '—'], ['Reporting turnaround', p.reportingTurnaround || '—'], ['Status', p.status], ['Created', p.createdAt], ['Updated', p.updatedAt]].map(([label, value]) => <p key={label}><strong>{label}: </strong>{value}</p>)}</section>{p.contrastRequirement && <p><strong>Contrast requirement:</strong> {p.contrastRequirement}</p>}{p.patientPreparation && <p><strong>Patient preparation:</strong> {p.patientPreparation}</p>}{p.equipmentRequirements && <p><strong>Equipment / facility:</strong> {p.equipmentRequirements}</p>}{p.reportingDepartment && <p><strong>Reporting department:</strong> {p.reportingDepartment}</p>}{p.safetyFlags && <p><strong>Safety flags:</strong> {p.safetyFlags}</p>}{p.eligibilityNotes && <p><strong>Eligibility notes:</strong> {p.eligibilityNotes}</p>}{p.description && <p><strong>Description:</strong> {p.description}</p>}{p.internalNotes && <p><strong>Internal notes:</strong> {p.internalNotes}</p>}<section><h2 className="mb-2 text-xl font-semibold">Pricing status</h2>{pricing.isLoading ? <p>Loading pricing…</p> : pricing.isError ? <ErrorBox error={pricing.error} retry={pricing.refetch} /> : <div className="rounded border p-3"><p><strong>Status: </strong>{pricing.data?.pricingStatus ?? 'PRICING_REQUIRED'}</p><p className="text-sm text-slate-500">Price versions are published by the Hospital Owner.</p></div>}</section><section><h2 className="mb-2 text-xl font-semibold">Audit history</h2>{radiologyAudit.length === 0 ? <p className="text-sm text-slate-500">No audit history available.</p> : <div className="rounded border p-3"><table className="w-full text-left text-sm"><thead><tr><th className="p-2">Action</th><th className="p-2">Changed By</th><th className="p-2">Changed At</th><th className="p-2">Changes</th></tr></thead><tbody>{radiologyAudit.map((a) => <tr key={a.id} className="border-t"><td className="p-2">{a.action}</td><td className="p-2 text-xs">{a.userId || '—'}</td><td className="p-2 text-xs">{a.timestamp}</td><td className="p-2 text-xs">{a.newValues ? 'Updated metadata' : a.action}</td></tr>)}</tbody></table></div>}</section></main>;
}
