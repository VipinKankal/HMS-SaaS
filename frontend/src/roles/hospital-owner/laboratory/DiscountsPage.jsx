import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';

export default function DiscountsPage() {
  const client = useQueryClient();
  const [status, setStatus] = useState('');
  const [eligibleType, setEligibleType] = useState('');
  const [form, setForm] = useState({ name: '', kind: 'PERCENTAGE', value: '', eligibleType: 'TEST', eligibleId: '', branchId: '', effectiveFrom: '', effectiveUntil: '', reason: '' });
  const discounts = useQuery({
    queryKey: ['laboratory', 'discounts', status, eligibleType],
    queryFn: () => laboratoryApi.discounts({ status: status || undefined, eligibleType: eligibleType || undefined }),
  });
  const create = useMutation({
    mutationFn: () => laboratoryApi.createDiscount({
      name: form.name, kind: form.kind, value: form.value === '' ? null : Number(form.value),
      eligibleType: form.eligibleType, eligibleId: form.eligibleId || null, branchId: form.branchId || null,
      effectiveFrom: form.effectiveFrom ? new Date(form.effectiveFrom).toISOString() : null, effectiveUntil: form.effectiveUntil ? new Date(form.effectiveUntil).toISOString() : null, reason: form.reason,
    }),
    onSuccess: () => { client.invalidateQueries({ queryKey: ['laboratory'] }); },
  });
  const activate = useMutation({
    mutationFn: (id) => laboratoryApi.activateDiscount(id),
    onSuccess: () => client.invalidateQueries({ queryKey: ['laboratory'] }),
  });
  const error = discounts.error || create.error || activate.error;
  const change = (field, value) => setForm({ ...form, [field]: value });
  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">Discounts</h1>
        <p>Discount configuration. Live billing remains BLOCKED until an approved discount policy exists.</p>
      </header>
      {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
      <label className="block">Status <select className="rounded border p-2" value={status} onChange={(e) => setStatus(e.target.value)}>
        <option value="">All</option><option>DRAFT</option><option>ACTIVE</option><option>EXPIRED</option>
      </select></label>
      <label className="block">Eligible type <select className="rounded border p-2" value={eligibleType} onChange={(e) => setEligibleType(e.target.value)}>
        <option value="">All</option><option>TEST</option><option>PACKAGE</option>
      </select></label>
      {discounts.isLoading ? <p role="status">Loading discounts…</p> : (
        <div className="overflow-auto rounded-xl border bg-white">
          <table className="w-full text-left text-sm">
            <thead><tr><th>Name</th><th>Kind</th><th>Value</th><th>Eligible</th><th>Branch</th><th>Effective From</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>
              {(discounts.data?.content || discounts.data || []).map((d) => (
                <tr key={d.id} className="border-t">
                  <td className="p-2">{d.name}</td><td className="p-2">{d.kind}</td><td className="p-2">{d.value}</td>
                  <td className="p-2">{d.eligibleType}</td><td className="p-2">{d.branchId ?? 'All branches'}</td>
                  <td className="p-2">{d.effectiveFrom}</td><td className="p-2">{d.status}</td>
                  <td className="p-2"><button onClick={() => activate.mutate(d.id)}>Activate</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <div className="rounded-xl border bg-white p-4">
        <h2 className="font-semibold mb-3">Create discount draft</h2>
        <form className="grid gap-3 md:grid-cols-3" onSubmit={(e) => { e.preventDefault(); create.mutate(); }}>
          <label>Name <input className="rounded border p-2" required value={form.name} onChange={(e) => change('name', e.target.value)} disabled={create.isPending} /></label>
          <label>Kind <select className="rounded border p-2" value={form.kind} onChange={(e) => change('kind', e.target.value)} disabled={create.isPending}>
            <option>PERCENTAGE</option><option>FIXED</option>
          </select></label>
          <label>Value <input className="rounded border p-2" type="number" min="0" step="0.0001" required value={form.value} onChange={(e) => change('value', e.target.value)} disabled={create.isPending} /></label>
          <label>Eligible type <select className="rounded border p-2" value={form.eligibleType} onChange={(e) => change('eligibleType', e.target.value)} disabled={create.isPending}>
            <option>TEST</option><option>PACKAGE</option>
          </select></label>
          <label>Effective from <input className="rounded border p-2" type="datetime-local" required value={form.effectiveFrom} onChange={(e) => change('effectiveFrom', e.target.value)} disabled={create.isPending} /></label>
          <label>Effective until <input className="rounded border p-2" type="datetime-local" value={form.effectiveUntil} onChange={(e) => change('effectiveUntil', e.target.value)} disabled={create.isPending} /></label>
          <label className="col-span-3">Reason <textarea className="rounded border p-2" value={form.reason} onChange={(e) => change('reason', e.target.value)} disabled={create.isPending} /></label>
          <button type="submit" disabled={create.isPending} className="rounded bg-blue-700 px-4 py-2 text-white">{create.isPending ? 'Creating…' : 'Create discount draft'}</button>
        </form>
        <p className="text-xs text-slate-500 mt-2">Activation is blocked pending approved discount stacking/eligibility/approval policy.</p>
      </div>
    </div>
  );
}
