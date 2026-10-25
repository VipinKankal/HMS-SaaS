import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';
import { branchService } from '../../../api/branch.api';

export default function PackagePricingPage() {
  const client = useQueryClient();
  const [branch, setBranch] = useState('');
  const [search, setSearch] = useState('');
  const [form, setForm] = useState({ packageId: '', compositionVersion: '', branchId: '', packagePrice: '', mrp: '', hospitalSellingPrice: '', effectiveFrom: '', reason: '' });
  const [preview, setPreview] = useState(null);
  const catalog = useQuery({
    queryKey: ['laboratory', 'package-pricing', branch, search],
    queryFn: () => laboratoryApi.packagePricingCatalog({ branchId: branch || undefined, search }),
  });
  const branches = useQuery({ queryKey: ['laboratory', 'branches'], queryFn: () => branchService.list({ size: 100 }) });
  const publish = useMutation({
    mutationFn: () => laboratoryApi.publishPackagePrice({
      packageId: form.packageId || null,
      compositionVersion: form.compositionVersion === '' ? null : Number(form.compositionVersion),
      branchId: form.branchId || null,
      packagePrice: form.packagePrice === '' ? null : Number(form.packagePrice),
      mrp: form.mrp === '' ? null : Number(form.mrp),
      hospitalSellingPrice: form.hospitalSellingPrice === '' ? null : Number(form.hospitalSellingPrice),
      effectiveFrom: form.effectiveFrom || null,
      reason: form.reason,
    }),
    onSuccess: () => { setPreview(null); client.invalidateQueries({ queryKey: ['laboratory'] }); },
  });
  const error = catalog.error || branches.error || publish.error;
  const rows = catalog.data || [];
  const change = (field, value) => setForm({ ...form, [field]: value });
  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">Laboratory Package Pricing</h1>
        <p>Set initial and revised package prices. Selling price, when present, is the applicable rate.</p>
      </header>
      {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
      <label className="block">Package scope <select className="rounded border p-2" value={branch} onChange={(e) => { setBranch(e.target.value); setForm({ ...form, branchId: e.target.value || null }); }}>
        <option value="">Central Hospital Default</option>
        {(branches.data?.items || branches.data?.content || []).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
      </select></label>
      <label className="block">Search packages <input className="rounded border p-2" value={search} onChange={(e) => setSearch(e.target.value)} /></label>
      {catalog.isLoading ? <p role="status">Loading package pricing…</p> : (
        <div className="overflow-auto rounded-xl border bg-white">
          <table className="w-full text-left text-sm">
            <thead><tr><th>Package</th><th>Composition Version</th><th>Scope</th><th>Package Price</th><th>Selling Price</th><th>Status</th><th>Effective</th></tr></thead>
            <tbody>
              {rows.filter((r) => `${r.package_code} ${r.package_name}`.toLowerCase().includes(search.toLowerCase())).map((r) => (
                <tr key={r.id} className="border-t">
                  <td className="p-2">{r.package_name}</td><td className="p-2">{r.composition_version}</td>
                  <td className="p-2">{r.branch_id ? 'Branch' : 'Central'}</td>
                  <td className="p-2">{r.package_price}</td>
                  <td className="p-2">{r.hospital_selling_price ?? 'Uses package price'}</td>
                  <td className="p-2">{r.status}</td>
                  <td className="p-2">{r.effective_from}</td>
                </tr>
              ))}
              {rows.length === 0 && <tr><td colSpan="7" className="p-4">No package prices found.</td></tr>}
            </tbody>
          </table>
        </div>
      )}
      <div className="rounded-xl border bg-white p-4">
        <h2 className="font-semibold mb-3">Publish package price</h2>
        <form className="grid gap-3 md:grid-cols-3" onSubmit={(e) => { e.preventDefault(); publish.mutate(); }}>
          <label>Package <select className="rounded border p-2" required value={form.packageId} onChange={(e) => change('packageId', e.target.value)} disabled={publish.isPending}>
            <option value="">Select a package</option>
            {rows.map((r) => <option key={r.package_id} value={r.package_id}>{r.package_name}</option>)}
          </select></label>
          <label>Composition version <input className="rounded border p-2" type="number" required min="1" value={form.compositionVersion} onChange={(e) => change('compositionVersion', e.target.value)} disabled={publish.isPending} /></label>
          <label>Branch (override, optional) <select className="rounded border p-2" value={form.branchId} onChange={(e) => change('branchId', e.target.value)} disabled={publish.isPending}>
            <option value="">Central</option>
            {(branches.data?.items || branches.data?.content || []).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
          </select></label>
          <label>Package price (INR) <input className="rounded border p-2" type="number" min="0" step="0.0001" required value={form.packagePrice} onChange={(e) => change('packagePrice', e.target.value)} disabled={publish.isPending} /></label>
          <label>MRP (optional) <input className="rounded border p-2" type="number" min="0" step="0.0001" value={form.mrp} onChange={(e) => change('mrp', e.target.value)} disabled={publish.isPending} /></label>
          <label>Hospital selling price (optional) <input className="rounded border p-2" type="number" min="0" step="0.0001" value={form.hospitalSellingPrice} onChange={(e) => change('hospitalSellingPrice', e.target.value)} disabled={publish.isPending} /></label>
          <label>Effective from <input className="rounded border p-2" type="datetime-local" required value={form.effectiveFrom} onChange={(e) => change('effectiveFrom', e.target.value)} disabled={publish.isPending} /></label>
          <label className="col-span-3">Reason <textarea className="rounded border p-2" required maxLength={500} value={form.reason} onChange={(e) => change('reason', e.target.value)} disabled={publish.isPending} /></label>
          <button type="submit" disabled={publish.isPending} className="rounded bg-blue-700 px-4 py-2 text-white">{publish.isPending ? 'Publishing…' : 'Publish package price'}</button>
        </form>
      </div>
      {publish.isSuccess && <p role="status">Package price published successfully.</p>}
    </div>
  );
}
