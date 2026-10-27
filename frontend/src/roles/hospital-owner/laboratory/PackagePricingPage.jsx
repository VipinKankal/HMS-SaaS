import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';
import { branchService } from '../../../api/branch.api';

const inputClass = 'w-full rounded border border-slate-300 p-2';

export default function PackagePricingPage() {
  const client = useQueryClient();
  const [branch, setBranch] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [form, setForm] = useState({ packageId: '', packagePrice: '', mrp: '', hospitalSellingPrice: '', effectiveFrom: '', reason: '' });
  const [preview, setPreview] = useState(null);
  const catalog = useQuery({ queryKey: ['laboratory', 'package-definitions', branch, search], queryFn: () => laboratoryApi.packageDefinitions({ branchId: branch || undefined, search }) });
  const branches = useQuery({ queryKey: ['laboratory', 'branches'], queryFn: () => branchService.list({ size: 100 }) });
  const history = useQuery({ queryKey: ['laboratory', 'package-history', form.packageId, branch], queryFn: () => laboratoryApi.packagePriceHistory(form.packageId, { branchId: branch || undefined }), enabled: !!form.packageId });
  const rows = catalog.data || [];
  const selected = rows.find((r) => r.id === form.packageId);
  const validate = useMutation({ mutationFn: () => laboratoryApi.previewPackagePrice({ ...form,
    compositionVersion: selected.current_composition_version, branchId: branch || null,
    mrp: form.mrp || null, hospitalSellingPrice: form.hospitalSellingPrice || null,
    effectiveFrom: new Date(form.effectiveFrom).toISOString() }), onSuccess: setPreview });
  const publish = useMutation({ mutationFn: () => laboratoryApi.publishPackagePrice(preview.operationId), onSuccess: () => { setPreview(null); client.invalidateQueries({ queryKey: ['laboratory'] }); } });
  const change = (field, value) => { setForm({ ...form, [field]: value }); setPreview(null); };
  const error = catalog.error || branches.error || validate.error || publish.error || history.error;
  return <div className="space-y-5">
    <header className="space-y-1"><h1 className="text-2xl font-bold">Laboratory Package Pricing</h1><p className="text-slate-600">Review the existing clinical composition, preview a price, then confirm publication.</p></header>
    {error && <p role="alert">{error.response?.data?.message || error.message}</p>}
    {publish.isSuccess && <p role="status">Package price published successfully.</p>}
    <section className="grid gap-4 rounded-xl border bg-white p-4 sm:grid-cols-2"><label className="grid gap-1 text-sm font-medium">Package scope <select className={inputClass} value={branch} onChange={(e) => { setBranch(e.target.value); setPreview(null); setPage(0); }}><option value="">Central Hospital Default</option>{(branches.data?.items || branches.data?.content || []).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></label>
    <label className="grid gap-1 text-sm font-medium">Search packages <input className={inputClass} placeholder="Package name or code" value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); setForm({ ...form, packageId: '' }); setPreview(null); }} /></label></section>
    {catalog.isLoading ? <p role="status">Loading package catalog...</p> : <div className="overflow-x-auto rounded-xl border bg-white"><table className="w-full min-w-[760px] text-left text-sm"><thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500"><tr>{['Package', 'Composition', 'Current effective price', 'Latest scope price', 'Effective date', 'Action'].map((label) => <th className="p-3" key={label}>{label}</th>)}</tr></thead><tbody>
      {rows.slice(page * 20, page * 20 + 20).map((r) => <tr className="border-t" key={r.id}><td className="p-3">{r.name} / {r.code}</td><td className="p-3">{r.current_composition_version}</td><td className="p-3">{r.current_price ?? 'Pricing pending'}</td><td className="p-3">{r.latest_price ?? 'No scope price'}</td><td className="p-3">{r.effective_from && new Date(r.effective_from).toLocaleString()}</td><td className="p-3"><button type="button" onClick={() => change('packageId', r.id)}>Price / history</button></td></tr>)}
    </tbody></table>{!rows.length && <p>No packages match this search.</p>}</div>}
    <div className="flex gap-3"><button type="button" disabled={!page} onClick={() => setPage(page - 1)}>Previous packages</button><span>Page {page + 1}</span><button type="button" disabled={(page + 1) * 20 >= rows.length} onClick={() => setPage(page + 1)}>Next packages</button></div>
    <form className="grid gap-4 rounded-xl border bg-white p-4 md:grid-cols-3" onSubmit={(e) => { e.preventDefault(); validate.mutate(); }}>
      <label className="grid gap-1 text-sm font-medium">Package <select className={inputClass} required value={form.packageId} onChange={(e) => change('packageId', e.target.value)}><option value="">Select package</option>{rows.filter((r) => r.catalog_status === 'ACTIVE').map((r) => <option key={r.id} value={r.id}>{r.name} / composition {r.current_composition_version}</option>)}</select></label>
      {[['packagePrice', 'Package price (INR)'], ['mrp', 'MRP (optional)'], ['hospitalSellingPrice', 'Selling price (optional)']].map(([field, label]) => <label className="grid gap-1 text-sm font-medium" key={field}>{label}<input className={inputClass} type="number" min="0" step="0.0001" required={field === 'packagePrice'} value={form[field]} onChange={(e) => change(field, e.target.value)} /></label>)}
      <label className="grid gap-1 text-sm font-medium">Effective from <input className={inputClass} type="datetime-local" required value={form.effectiveFrom} onChange={(e) => change('effectiveFrom', e.target.value)} /></label>
      <label className="grid gap-1 text-sm font-medium md:col-span-2">Reason <textarea className={inputClass} required maxLength={500} value={form.reason} onChange={(e) => change('reason', e.target.value)} /></label>
      <button disabled={!selected || validate.isPending || publish.isPending}>Preview package price</button>
    </form>
    {preview && <section className="rounded-xl border bg-white p-4" aria-label="Package price preview"><h2 className="font-semibold">Confirm persisted package preview</h2><p>Composition {preview.change.compositionVersion}; scope {preview.change.branchId || 'Central hospital'}. Old price: {preview.oldPrice ?? 'Initial pricing'}. New price: {preview.newPrice}. Effective: {preview.change.effectiveFrom}. Reason: {preview.change.reason}.</p>
      <ul>{preview.includedTests.map((test) => <li key={test.test_id}>{test.test_code_snapshot} / {test.test_name_snapshot}</li>)}</ul>
      <button type="button" disabled={publish.isPending} onClick={() => publish.mutate()}>Confirm and publish package price</button></section>}
    {form.packageId && <section className="rounded-xl border bg-white p-4"><h2 className="font-semibold">Package price history</h2>{history.isLoading ? <p>Loading package history...</p> : <ul>{history.data?.map((v) => <li key={v.id}>Version {v.versionNumber}: {v.hospitalSellingPrice ?? v.packagePrice}, effective {new Date(v.effectiveFrom).toLocaleString()} / {v.reason}</li>)}</ul>}</section>}
  </div>;
}
