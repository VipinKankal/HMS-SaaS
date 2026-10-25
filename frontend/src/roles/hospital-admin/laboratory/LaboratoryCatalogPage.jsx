import { useState, useMemo } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';

const blank = {
  code: '', name: '', description: '', sampleTypeId: '', categoryId: '', billingUnitId: '',
  turnaroundMinutes: '', turnaroundHours: '', preparationInstructions: '', status: 'ACTIVE',
  sampleContainer: '', collectionMethod: '', patientPreparation: '', fastingInstructions: '',
  methodology: '', testParameters: '', measurementUnits: '', referenceRangeConfig: '',
  criticalValuePolicy: '', reportingDepartment: '', internalNotes: '',
};

function bulkValidation(row, samples, categories, units, seenCodes, index) {
  const errors = [];
  if (!row.name || !row.name.trim()) errors.push('Test name is required');
  else if (row.name.trim().length < 2) errors.push('Test name too short');
  if (!row.code || !row.code.trim()) errors.push('Test code is required');
  else if (!/^[A-Z0-9][A-Z0-9_-]{1,49}$/.test(row.code.trim().toUpperCase())) errors.push('Invalid test code');
  else if (seenCodes.has(row.code.trim().toUpperCase())) errors.push('Duplicate test code in this batch');
  if (!row.categoryId) errors.push('Category is required');
  else if (!categories.some((c) => c.id === row.categoryId)) errors.push('Invalid category');
  if (row.sampleTypeId && !samples.some((s) => s.id === row.sampleTypeId)) errors.push('Invalid sample type');
  if (!row.billingUnitId) errors.push('Billing unit is required');
  else if (!units.some((u) => u.id === row.billingUnitId)) errors.push('Invalid billing unit');
  return errors;
}

export default function LaboratoryCatalogPage() {
  const client = useQueryClient();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState('');
  const [form, setForm] = useState(null);
  const [editId, setEditId] = useState(null);
  const [search, setSearch] = useState('');
  const tests = useQuery({ queryKey: ['laboratory', 'catalog', status, page], queryFn: () => laboratoryApi.tests({ status: status || undefined, page, size: 20 }) });
  const samples = useQuery({ queryKey: ['laboratory', 'samples'], queryFn: laboratoryApi.samples });
  const categories = useQuery({ queryKey: ['laboratory', 'categories'], queryFn: laboratoryApi.categories });
  const units = useQuery({ queryKey: ['laboratory', 'billing-units'], queryFn: laboratoryApi.billingUnits });
  const save = useMutation({
    mutationFn: (body) => editId ? laboratoryApi.updateTest(editId, body) : laboratoryApi.createTest(body),
    onSuccess: () => { setForm(null); client.invalidateQueries({ queryKey: ['laboratory'] }); },
  });
  const toggle = useMutation({
    mutationFn: ({ id, state }) => laboratoryApi.status(id, state),
    onSuccess: () => client.invalidateQueries({ queryKey: ['laboratory'] }),
  });
  const [auditId, setAuditId] = useState(null);
  const [auditOpen, setAuditOpen] = useState(false);
  const [auditLogs, setAuditLogs] = useState([]);
  const auditQuery = useQuery({ queryKey: ['laboratory-audit', auditId], queryFn: () => laboratoryApi.auditLogs({ page: 0, size: 100 }), enabled: Boolean(auditId) });
  const labAudit = useMemo(() => {
    return (auditQuery.data?.content || auditQuery.data?.items || []).filter((a) => a.entityType === 'LabTestMaster' && a.entityId && a.entityId.toString() === auditId);
  }, [auditQuery.data, auditId]);
  const bulkSave = useMutation({
    mutationFn: (rows) => laboratoryApi.createTestsBulk(rows.map((r) => ({
      name: r.name.trim(), code: r.code.trim().toUpperCase(), description: r.description || null,
      sampleTypeId: r.sampleTypeId || null, categoryId: r.categoryId, billingUnitId: r.billingUnitId,
      turnaroundMinutes: r.turnaroundMinutes === '' ? null : Number(r.turnaroundMinutes),
      turnaroundHours: r.turnaroundHours === '' ? null : Number(r.turnaroundHours),
      preparationInstructions: r.preparationInstructions || null, status: r.status,
    }))),
    onSuccess: () => { setBulkRows([]); setBulkErrors({}); client.invalidateQueries({ queryKey: ['laboratory'] }); },
    onError: (e) => setBulkSubmitError(e.message || 'Bulk create failed.'),
  });
  const error = tests.error || samples.error || categories.error || units.error || save.error || toggle.error || bulkSave.error;
  const [bulkRows, setBulkRows] = useState([{ ...blank }]);
  const [bulkErrors, setBulkErrors] = useState({});
  const [bulkOpen, setBulkOpen] = useState(false);
  const [bulkSubmitError, setBulkSubmitError] = useState(null);
  const [selectedIds, setSelectedIds] = useState(new Set());
  const [bulkEditOpen, setBulkEditOpen] = useState(false);
  const [bulkEditFields, setBulkEditFields] = useState({});
  const [bulkEditValues, setBulkEditValues] = useState({});
  const [bulkEditError, setBulkEditError] = useState(null);
  const bulkEditMutation = useMutation({
    mutationFn: () => {
      const updates = Array.from(selectedIds).map((id) => {
        const t = content.find((c) => c.id === id);
        const item = { id, version: t ? t.version : 1 };
        Object.keys(bulkEditFields).forEach((field) => {
          if (bulkEditFields[field]) item[field] = bulkEditValues[field] || null;
        });
        return item;
      });
      return laboratoryApi.updateTestsBulk(updates);
    },
    onSuccess: () => {
      setSelectedIds(new Set());
      setBulkEditOpen(false);
      setBulkEditFields({});
      setBulkEditValues({});
      client.invalidateQueries({ queryKey: ['laboratory'] });
    },
    onError: (e) => setBulkEditError(e.message || 'Bulk update failed.'),
  });

  const sampleList = (samples.data?.items || samples.data?.content || []);
  const categoryList = (categories.data?.items || categories.data?.content || []);
  const unitList = (units.data?.items || units.data?.content || []);
  const content = tests.data?.items || tests.data?.content || [];

  const change = (field, value) => setForm({ ...form, [field]: value });
  const bulkChange = (idx, field, value) => setBulkRows(bulkRows.map((r, i) => i === idx ? { ...r, [field]: value } : r));
  const bulkValidateAll = () => {
    const next = {};
    const seen = new Set();
    let valid = true;
    bulkRows.forEach((r, i) => {
      const errs = bulkValidation(r, sampleList, categoryList, unitList, seen, i);
      if (r.code) seen.add(r.code.trim().toUpperCase());
      if (errs.length) { next[i] = errs; valid = false; }
    });
    setBulkErrors(next);
    return valid && bulkRows.length > 0;
  };
  const addBulkRow = () => setBulkRows([...bulkRows, { ...blank }]);
  const removeBulkRow = (idx) => {
    const next = bulkRows.filter((_, i) => i !== idx);
    setBulkRows(next.length ? next : [{ ...blank }]);
    const errors = { ...bulkErrors }; delete errors[idx]; setBulkErrors(errors);
  };
  const toggleSelect = (id) => {
    const next = new Set(selectedIds);
    if (next.has(id)) next.delete(id); else next.add(id);
    setSelectedIds(next);
  };
  const selectAllPage = () => {
    const pageIds = new Set(content.filter((t) => `${t.code} ${t.name}`.toLowerCase().includes(search.toLowerCase())).map((t) => t.id));
    if ([...pageIds].every((id) => selectedIds.has(id))) {
      pageIds.forEach((id) => selectedIds.delete(id));
    } else {
      pageIds.forEach((id) => selectedIds.add(id));
    }
    setSelectedIds(new Set(selectedIds));
  };

  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">Laboratory Test Catalog</h1>
        <p>Manage clinical metadata. The Hospital Owner publishes laboratory prices.</p>
      </header>
      {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
      <div className="flex flex-wrap gap-3">
        {selectedIds.size > 0 && (
          <span className="text-sm text-slate-600">{selectedIds.size} selected</span>
        )}
        <button className="rounded bg-blue-700 px-4 py-2 text-white" onClick={() => { setForm(blank); setEditId(null); }}>Create test</button>
        <button className="rounded bg-indigo-700 px-4 py-2 text-white" onClick={() => setBulkOpen(!bulkOpen)}>Bulk create</button>
        {selectedIds.size > 0 && (
          <button className="rounded bg-purple-700 px-4 py-2 text-white" onClick={() => setBulkEditOpen(true)}>Bulk edit {selectedIds.size}</button>
        )}
        <label>Status <select className="rounded border p-2" value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
          <option value="">All</option><option>ACTIVE</option><option>INACTIVE</option>
        </select></label>
        <label>Search <input className="rounded border p-2" value={search} onChange={(e) => setSearch(e.target.value)} /></label>
      </div>

      {bulkOpen && (
        <section className="rounded-xl border bg-white p-5">
          <h2 className="text-lg font-semibold mb-3">Bulk create laboratory tests</h2>
          {bulkSubmitError && <p role="alert" className="text-red-700 mb-3">{bulkSubmitError}</p>}
          <div className="overflow-auto rounded border mb-3">
            <table className="w-full text-left text-sm">
              <thead><tr><th className="p-2">#</th><th className="p-2">Code</th><th className="p-2">Test name</th><th className="p-2">Category</th><th className="p-2">Sample type</th><th className="p-2">Billing unit</th><th className="p-2">Status</th><th className="p-2">Errors</th><th className="p-2"></th></tr></thead>
              <tbody>
                {bulkRows.map((r, i) => (
                  <tr key={i} className={`border-t ${bulkErrors[i] ? 'bg-red-50' : ''}`}>
                    <td className="p-2">{i + 1}</td>
                    <td className="p-2"><input className="rounded border p-1 w-full" value={r.code} onChange={(e) => bulkChange(i, 'code', e.target.value)} /></td>
                    <td className="p-2"><input className="rounded border p-1 w-full" value={r.name} onChange={(e) => bulkChange(i, 'name', e.target.value)} /></td>
                    <td className="p-2"><select className="rounded border p-1 w-full" value={r.categoryId} onChange={(e) => bulkChange(i, 'categoryId', e.target.value)}>
                      <option value="">Choose category</option>{categoryList.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                    </select></td>
                    <td className="p-2"><select className="rounded border p-1 w-full" value={r.sampleTypeId} onChange={(e) => bulkChange(i, 'sampleTypeId', e.target.value)}>
                      <option value="">None</option>{sampleList.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
                    </select></td>
                    <td className="p-2"><select className="rounded border p-1 w-full" value={r.billingUnitId} onChange={(e) => bulkChange(i, 'billingUnitId', e.target.value)}>
                      <option value="">Choose billing unit</option>{unitList.map((u) => <option key={u.id} value={u.id}>{u.label || u.name}</option>)}
                    </select></td>
                    <td className="p-2"><select className="rounded border p-1 w-full" value={r.status} onChange={(e) => bulkChange(i, 'status', e.target.value)}>
                      <option>ACTIVE</option><option>INACTIVE</option>
                    </select></td>
                    <td className="p-2">{bulkErrors[i] ? bulkErrors[i].join('; ') : '—'}</td>
                    <td className="p-2"><button className="text-red-600 underline text-xs" onClick={() => removeBulkRow(i)}>Remove</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex gap-3">
            <button className="rounded border p-2" onClick={addBulkRow}>+ Add row</button>
            <button disabled={bulkSave.isPending} className="rounded bg-indigo-700 px-4 py-2 text-white" onClick={() => { if (bulkValidateAll()) bulkSave.mutate(bulkRows); }}>Create all tests</button>
            <button className="rounded border p-2" onClick={() => setBulkOpen(false)}>Cancel</button>
          </div>
          {bulkSave.isPending && <p className="text-sm text-slate-500 mt-2">Creating tests…</p>}
        </section>
      )}

      {bulkEditOpen && (
        <section className="rounded-xl border bg-white p-5">
          <h2 className="text-lg font-semibold mb-3">Bulk edit {selectedIds.size} laboratory tests</h2>
          {bulkEditError && <p role="alert" className="text-red-700 mb-3">{bulkEditError}</p>}
          <p className="text-sm text-slate-600 mb-3">Select fields to update. All selected records will receive the same values.</p>
          <div className="grid gap-3 md:grid-cols-2">
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.name} onChange={(e) => setBulkEditFields({ ...bulkEditFields, name: e.target.checked })} /> <span>Test name</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.name || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, name: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.code} onChange={(e) => setBulkEditFields({ ...bulkEditFields, code: e.target.checked })} /> <span>Test code</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.code || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, code: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.description} onChange={(e) => setBulkEditFields({ ...bulkEditFields, description: e.target.checked })} /> <span>Description</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.description || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, description: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.status} onChange={(e) => setBulkEditFields({ ...bulkEditFields, status: e.target.checked })} /> <span>Status</span><select className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.status || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, status: e.target.value })}><option value="">—</option><option>ACTIVE</option><option>INACTIVE</option></select></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.sampleContainer} onChange={(e) => setBulkEditFields({ ...bulkEditFields, sampleContainer: e.target.checked })} /> <span>Sample container</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.sampleContainer || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, sampleContainer: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.methodology} onChange={(e) => setBulkEditFields({ ...bulkEditFields, methodology: e.target.checked })} /> <span>Methodology</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.methodology || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, methodology: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.measurementUnits} onChange={(e) => setBulkEditFields({ ...bulkEditFields, measurementUnits: e.target.checked })} /> <span>Measurement units</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.measurementUnits || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, measurementUnits: e.target.value })} /></label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={!!bulkEditFields.reportingDepartment} onChange={(e) => setBulkEditFields({ ...bulkEditFields, reportingDepartment: e.target.checked })} /> <span>Reporting department</span><input className="ml-2 rounded border p-1 flex-1" value={bulkEditValues.reportingDepartment || ''} onChange={(e) => setBulkEditValues({ ...bulkEditValues, reportingDepartment: e.target.value })} /></label>
          </div>
          <div className="mt-4 p-3 rounded border bg-slate-50">
            <p className="text-sm font-medium mb-2">Preview ({selectedIds.size} records):</p>
            <ul className="text-xs text-slate-600 max-h-40 overflow-auto">
              {Array.from(selectedIds).slice(0, 10).map((id) => {
                const t = content.find((c) => c.id === id);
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
          {bulkEditMutation.isPending && <p className="text-sm text-slate-500 mt-2">Updating tests…</p>}
        </section>
      )}

      {form && (
        <form className="grid gap-4 rounded-xl border bg-white p-5 md:grid-cols-3" onSubmit={(e) => {
          e.preventDefault();
          save.mutate({
            ...form,
            sampleTypeId: form.sampleTypeId || null,
            categoryId: form.categoryId || null,
            billingUnitId: form.billingUnitId || null,
            turnaroundMinutes: form.turnaroundMinutes === '' ? null : Number(form.turnaroundMinutes),
            turnaroundHours: form.turnaroundHours === '' ? null : Number(form.turnaroundHours),
            preparationInstructions: form.preparationInstructions || null,
            sampleContainer: form.sampleContainer || null,
            collectionMethod: form.collectionMethod || null,
            patientPreparation: form.patientPreparation || null,
            fastingInstructions: form.fastingInstructions || null,
            methodology: form.methodology || null,
            testParameters: form.testParameters || null,
            measurementUnits: form.measurementUnits || null,
            referenceRangeConfig: form.referenceRangeConfig || null,
            criticalValuePolicy: form.criticalValuePolicy || null,
            reportingDepartment: form.reportingDepartment || null,
            internalNotes: form.internalNotes || null,
          });
        }}>
          <label className="grid gap-1">Test code <input className="rounded border p-2" required maxLength={100} value={form.code} onChange={(e) => change('code', e.target.value)} /></label>
          <label className="grid gap-1">Test name <input className="rounded border p-2" required maxLength={200} value={form.name} onChange={(e) => change('name', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Description / preparation <textarea className="rounded border p-2" maxLength={4000} value={form.description} onChange={(e) => change('description', e.target.value)} /></label>
          <label className="grid gap-1">Sample type <select className="rounded border p-2" required value={form.sampleTypeId} onChange={(e) => change('sampleTypeId', e.target.value)}>
            <option value="">Choose a sample type</option>
            {(samples.data?.items || samples.data?.content || []).map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </select></label>
          <label className="grid gap-1">Category <select className="rounded border p-2" required value={form.categoryId} onChange={(e) => change('categoryId', e.target.value)}>
            <option value="">Choose a category</option>
            {(categories.data?.items || categories.data?.content || []).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select></label>
          <label className="grid gap-1">Billing unit <select className="rounded border p-2" required value={form.billingUnitId} onChange={(e) => change('billingUnitId', e.target.value)}>
            <option value="">Choose a billing unit</option>
            {(units.data?.items || units.data?.content || []).map((u) => <option key={u.id} value={u.id}>{u.label}</option>)}
          </select></label>
          <label className="grid gap-1">Turnaround (minutes) <input className="rounded border p-2" type="number" min="0" value={form.turnaroundMinutes} onChange={(e) => change('turnaroundMinutes', e.target.value)} /></label>
          <label className="grid gap-1">Turnaround (hours) <input className="rounded border p-2" type="number" step="0.01" min="0" value={form.turnaroundHours} onChange={(e) => change('turnaroundHours', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Preparation instructions <textarea className="rounded border p-2" value={form.preparationInstructions} onChange={(e) => change('preparationInstructions', e.target.value)} /></label>
          <label className="grid gap-1">Sample container <input className="rounded border p-2" maxLength={100} value={form.sampleContainer} onChange={(e) => change('sampleContainer', e.target.value)} /></label>
          <label className="grid gap-1">Collection method <input className="rounded border p-2" maxLength={100} value={form.collectionMethod} onChange={(e) => change('collectionMethod', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Patient preparation <textarea className="rounded border p-2" maxLength={4000} value={form.patientPreparation} onChange={(e) => change('patientPreparation', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Fasting instructions <textarea className="rounded border p-2" maxLength={1000} value={form.fastingInstructions} onChange={(e) => change('fastingInstructions', e.target.value)} /></label>
          <label className="grid gap-1">Methodology <input className="rounded border p-2" maxLength={100} value={form.methodology} onChange={(e) => change('methodology', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Test parameters / components <textarea className="rounded border p-2" maxLength={2000} value={form.testParameters} onChange={(e) => change('testParameters', e.target.value)} /></label>
          <label className="grid gap-1">Measurement units <input className="rounded border p-2" maxLength={100} value={form.measurementUnits} onChange={(e) => change('measurementUnits', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Reference range configuration <textarea className="rounded border p-2" maxLength={2000} value={form.referenceRangeConfig} onChange={(e) => change('referenceRangeConfig', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Critical value policy <textarea className="rounded border p-2" maxLength={2000} value={form.criticalValuePolicy} onChange={(e) => change('criticalValuePolicy', e.target.value)} /></label>
          <label className="grid gap-1">Reporting department <input className="rounded border p-2" maxLength={100} value={form.reportingDepartment} onChange={(e) => change('reportingDepartment', e.target.value)} /></label>
          <label className="grid gap-1 col-span-2">Internal notes <textarea className="rounded border p-2" maxLength={4000} value={form.internalNotes} onChange={(e) => change('internalNotes', e.target.value)} /></label>
          <label className="grid gap-1">Status <select className="rounded border p-2" value={form.status} onChange={(e) => change('status', e.target.value)}>
            <option>ACTIVE</option><option>INACTIVE</option>
          </select></label>
          <div className="col-span-3 flex items-end gap-4">
            <button disabled={save.isPending} className="rounded bg-blue-700 px-4 py-2 text-white">Save catalog metadata</button>
            <button type="button" onClick={() => setForm(null)}>Cancel</button>
          </div>
        </form>
      )}
      {tests.isLoading ? <p role="status">Loading tests…</p> : (
        <div className="overflow-auto rounded-xl border bg-white">
          <table className="w-full text-left">
            <thead><tr><th className="p-3"><input type="checkbox" checked={selectedIds.size > 0 && content.filter((t) => `${t.code} ${t.name}`.toLowerCase().includes(search.toLowerCase())).every((t) => selectedIds.has(t.id))} onChange={selectAllPage} /></th><th>Code</th><th>Name</th><th>Category</th><th>Billing unit</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>
              {content.filter((t) => `${t.code} ${t.name}`.toLowerCase().includes(search.toLowerCase())).map((t) => (
                <tr key={t.id} className="border-t">
                  <td className="p-3"><input type="checkbox" checked={selectedIds.has(t.id)} onChange={() => toggleSelect(t.id)} /></td>
                  <td className="p-3">{t.code}</td><td>{t.name}</td><td>{t.categoryId ?? '—'}</td><td>{t.billingUnitId ?? '—'}</td><td>{t.status}</td>
                  <td className="p-3">
                    <button onClick={() => { setEditId(t.id); setForm(Object.fromEntries(Object.keys(blank).map((key) => [key, t[key] ?? '']))); }}>Edit details</button>
                    <button className="ml-2 text-blue-600 underline text-xs" onClick={() => { setAuditId(t.id); setAuditOpen(true); }}>History</button>
                    <button className="ml-4" disabled={toggle.isPending} onClick={() => toggle.mutate({ id: t.id, state: t.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' })}>
                      {t.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
              {content.length === 0 && <tr><td colSpan="6" className="p-4">No tests found.</td></tr>}
            </tbody>
          </table>
        </div>
      )}
      <div className="flex gap-4">
        <button disabled={!page} onClick={() => setPage(page - 1)}>Previous</button>
        <span>Page {page + 1}</span>
        <button disabled={page + 1 >= (tests.data?.totalPages || 1)} onClick={() => setPage(page + 1)}>Next</button>
      </div>
      {auditOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50">
          <div className="bg-white rounded-xl p-6 max-w-2xl w-full max-h-[80vh] overflow-auto">
            <div className="flex justify-between items-start mb-4">
              <h2 className="text-lg font-semibold">Audit history</h2>
              <button onClick={() => setAuditOpen(false)} className="text-slate-600 hover:text-slate-900">Close</button>
            </div>
            {auditQuery.isLoading ? <p>Loading audit history…</p> : labAudit.length === 0 ? <p className="text-sm text-slate-500">No audit history available.</p> : <div className="rounded border p-3"><table className="w-full text-left text-sm"><thead><tr><th className="p-2">Action</th><th className="p-2">Changed By</th><th className="p-2">Changed At</th><th className="p-2">Changes</th></tr></thead><tbody>{labAudit.map((a) => <tr key={a.id} className="border-t"><td className="p-2">{a.action}</td><td className="p-2 text-xs">{a.userId || '—'}</td><td className="p-2 text-xs">{a.timestamp}</td><td className="p-2 text-xs">{a.newValues ? 'Updated metadata' : a.action}</td></tr>)}</tbody></table></div>}
          </div>
        </div>
      )}
    </div>
  );
}
