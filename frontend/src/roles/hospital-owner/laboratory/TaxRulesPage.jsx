import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';
import { branchService } from '../../../api/branch.api';

export default function TaxRulesPage() {
  const client = useQueryClient();
  const [status, setStatus] = useState('');
  const [form, setForm] = useState({ ruleName: '', serviceCategory: '', applicableRate: '', effectiveFrom: '', branchId: '', exemptionClassification: '' });
  const rules = useQuery({
    queryKey: ['laboratory', 'tax-rules', status],
    queryFn: () => laboratoryApi.taxRules({ status: status || undefined }),
  });
  const branches = useQuery({ queryKey: ['laboratory', 'branches'], queryFn: () => branchService.list({ size: 100 }) });
  const create = useMutation({
    mutationFn: () => laboratoryApi.createTaxRule({
      ruleName: form.ruleName, serviceCategory: form.serviceCategory,
      applicableRate: form.applicableRate === '' ? null : Number(form.applicableRate),
      effectiveFrom: form.effectiveFrom ? new Date(form.effectiveFrom).toISOString() : null, branchId: form.branchId || null, exemptionClassification: form.exemptionClassification,
    }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['laboratory'] }),
  });
  const publish = useMutation({
    mutationFn: (id) => laboratoryApi.publishTaxRule(id),
    onSuccess: () => client.invalidateQueries({ queryKey: ['laboratory'] }),
  });
  const error = rules.error || branches.error || create.error || publish.error;
  const change = (field, value) => setForm({ ...form, [field]: value });
  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">Tax Rules</h1>
        <p>Tax configuration. Publication remains BLOCKED until verified laboratory service tax treatment exists.</p>
      </header>
      {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
      <label className="block">Status <select className="rounded border p-2" value={status} onChange={(e) => setStatus(e.target.value)}>
        <option value="">All</option><option>DRAFT</option><option>VERIFIED</option><option>PUBLISHED</option><option>RETIRED</option>
      </select></label>
      {rules.isLoading ? <p role="status">Loading tax rules…</p> : (
        <div className="overflow-auto rounded-xl border bg-white">
          <table className="w-full text-left text-sm">
            <thead><tr><th>Rule</th><th>Category</th><th>Rate</th><th>Branch</th><th>Version</th><th>Status</th><th>Effective</th><th>Actions</th></tr></thead>
            <tbody>
              {(rules.data?.content || rules.data || []).map((t) => (
                <tr key={t.id} className="border-t">
                  <td className="p-2">{t.ruleName}</td><td className="p-2">{t.serviceCategory}</td><td className="p-2">{t.applicableRate}</td>
                  <td className="p-2">{t.branchId ?? 'All branches'}</td><td className="p-2">{t.version}</td><td className="p-2">{t.status}</td>
                  <td className="p-2">{t.effectiveFrom}</td><td className="p-2"><button onClick={() => publish.mutate(t.id)}>Publish</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <div className="rounded-xl border bg-white p-4">
        <h2 className="font-semibold mb-3">Create tax rule draft</h2>
        <form className="grid gap-3 md:grid-cols-3" onSubmit={(e) => { e.preventDefault(); create.mutate(); }}>
          <label>Rule name <input className="rounded border p-2" required value={form.ruleName} onChange={(e) => change('ruleName', e.target.value)} disabled={create.isPending} /></label>
          <label>Service category <input className="rounded border p-2" required value={form.serviceCategory} onChange={(e) => change('serviceCategory', e.target.value)} disabled={create.isPending} /></label>
          <label>Applicable rate (%) <input className="rounded border p-2" type="number" min="0" step="0.0001" required value={form.applicableRate} onChange={(e) => change('applicableRate', e.target.value)} disabled={create.isPending} /></label>
          <label>Effective from <input className="rounded border p-2" type="datetime-local" required value={form.effectiveFrom} onChange={(e) => change('effectiveFrom', e.target.value)} disabled={create.isPending} /></label>
          <label>Branch <select className="rounded border p-2" value={form.branchId} onChange={(e) => change('branchId', e.target.value)} disabled={create.isPending}>
            <option value="">All branches</option>
            {(branches.data?.items || branches.data?.content || []).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
          </select></label>
          <label>Exemption classification <input className="rounded border p-2" value={form.exemptionClassification} onChange={(e) => change('exemptionClassification', e.target.value)} disabled={create.isPending} /></label>
          <button type="submit" disabled={create.isPending} className="rounded bg-blue-700 px-4 py-2 text-white">{create.isPending ? 'Creating…' : 'Create tax rule draft'}</button>
        </form>
        <p className="text-xs text-slate-500 mt-2">Publication is blocked pending verified laboratory service tax treatment.</p>
      </div>
    </div>
  );
}
