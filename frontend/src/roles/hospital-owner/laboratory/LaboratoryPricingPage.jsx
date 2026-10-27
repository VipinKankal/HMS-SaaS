import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { branchService } from '../../../api/branch.api';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';
import PricingPreview from './PricingPreview';
import PricingTransfer from './PricingTransfer';
import PricingAnalytics from './PricingAnalytics';

const inputClass = 'rounded border border-slate-300 p-2';
export default function LaboratoryPricingPage() {
  const client = useQueryClient();
  const [branch, setBranch] = useState('');
  const [search, setSearch] = useState('');
  const [selected, setSelected] = useState({});
  const [effective, setEffective] = useState('');
  const [reason, setReason] = useState('');
  const [preview, setPreview] = useState(null);
  const [historyTest, setHistoryTest] = useState('');
  const [confirmed, setConfirmed] = useState(false);
  const [page, setPage] = useState(0);
  const [method, setMethod] = useState('INDIVIDUAL');
  const [adjustment, setAdjustment] = useState('');
  const [status, setStatus] = useState('');
  const branches = useQuery({ queryKey: ['laboratory', 'branches'], queryFn: () => branchService.list({ size: 100 }) });
  const catalog = useQuery({ queryKey: ['laboratory', 'pricing', branch, search], queryFn: () => laboratoryApi.catalog({ branchId: branch || undefined, search }) });
  const history = useQuery({ queryKey: ['laboratory', 'history', historyTest, branch], queryFn: () => laboratoryApi.history(historyTest, branch), enabled: !!historyTest });
  const validate = useMutation({ mutationFn: (payload) => method === 'INDIVIDUAL' ? laboratoryApi.preview(payload) : laboratoryApi.previewAdjustments(payload), onSuccess: setPreview });
  const publish = useMutation({ mutationFn: () => laboratoryApi.publish(preview.operationId), onSuccess: () => {
    setPreview(null); setSelected({}); setConfirmed(false); client.invalidateQueries({ queryKey: ['laboratory'] });
  } });
  const change = (id, field, value) => { setSelected((old) => ({ ...old, [id]: { ...old[id], [field]: value } })); setPreview(null); };
  const allRows = catalog.data || [];
  const rows = allRows.filter((row) => !status || (status === 'PRICING_PENDING' ? row.current_price == null : status === 'CONFIGURED' ? row.current_price != null : row.scheduled_price != null));
  const updateScope = (value) => { setBranch(value); setSelected({}); setPreview(null); setHistoryTest(''); setPage(0); };
  const error = catalog.error || branches.error || validate.error || publish.error || history.error;
  function submit(event) {
    event.preventDefault();
    const payload = Object.entries(selected).map(([id, values]) => ({ testId: id, branchId: branch || null,
      ...(method === 'INDIVIDUAL' ? { price: values.price, mrp: values.mrp || null, sellingPrice: values.sellingPrice || null } : { method, amount: adjustment }),
      effectiveFrom: new Date(effective).toISOString(), reason, baseVersionId: rows.find((row) => row.id === id)?.latest_version_id || null }));
    validate.mutate(payload);
  }
  return <div className="space-y-5">
    <header className="space-y-1"><p className="text-sm text-slate-500">Service & Pricing Management / Laboratory Pricing</p>
      <h1 className="text-2xl font-bold">Laboratory Pricing</h1><p className="text-slate-600">Publish central prices and branch overrides with immutable history.</p></header>
    <nav className="flex flex-wrap gap-x-5 gap-y-2 text-sm font-medium text-slate-700"><a href="#test-pricing">Test & Bulk Pricing</a><a href="#history">Pricing History</a><Link to="/hospital-owner/package-pricing">Package pricing</Link><Link to="/hospital-owner/discounts">Discounts</Link><Link to="/hospital-owner/tax-rules">Tax configuration</Link><Link to="/hospital-owner/notifications">Notifications & Pricing Alerts</Link></nav>
    <div className="grid grid-cols-2 gap-3 md:grid-cols-4">{[['Total tests', rows.length], ['Pricing pending', allRows.filter((r) => r.current_price == null).length], ['Effective prices', allRows.filter((r) => r.current_price != null).length], ['Scheduled', rows.filter((r) => r.pricing_status === 'SCHEDULED').length]].map(([label, value]) => <div className="rounded-xl border bg-white p-4" key={label}>{label}<strong className="block text-2xl">{value}</strong></div>)}</div>
    {error && <p role="alert" className="rounded bg-red-50 p-3 text-red-800">{error.response?.data?.message || error.message}</p>}
    {publish.isSuccess && <p role="status">Pricing published successfully.</p>}
    <section className="grid gap-4 rounded-xl border bg-white p-4 sm:grid-cols-2 lg:grid-cols-3">
      <label className="grid gap-1 text-sm font-medium">Pricing scope <select className={`${inputClass} w-full`} value={branch} onChange={(e) => updateScope(e.target.value)}>
        <option value="">Central Hospital Default</option>{(branches.data?.items || branches.data?.content || []).map((b) => <option key={b.id} value={b.id}>{b.name} — Branch Override</option>)}
      </select></label>
      <label className="grid gap-1 text-sm font-medium">Search tests <input className={`${inputClass} w-full`} placeholder="Test name or code" value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); setSelected({}); setPreview(null); }} /></label>
      <label className="grid gap-1 text-sm font-medium">Pricing status <select className={`${inputClass} w-full`} value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); setSelected({}); setPreview(null); }}>
        <option value="">All tests</option><option value="PRICING_PENDING">Pending initial pricing</option><option value="CONFIGURED">Configured</option><option value="SCHEDULED">Scheduled changes</option>
      </select></label>
    </section>
    {catalog.isLoading ? <p role="status">Loading laboratory catalog…</p> : <form id="test-pricing" onSubmit={submit} className="space-y-4">
      <div className="flex flex-wrap items-end gap-3 rounded-xl border bg-white p-4">
        <button type="button" onClick={() => { setSelected((old) => ({ ...old, ...Object.fromEntries(rows.slice(page * 20, page * 20 + 20).map((r) => [r.id, { price: '', mrp: '', sellingPrice: '' }])) })); setPreview(null); }}>Select this page</button>
        <button type="button" onClick={() => { setSelected({}); setPreview(null); }}>Clear selection</button>
        <label className="grid gap-1 text-sm font-medium">Bulk method <select className={inputClass} value={method} onChange={(e) => { setMethod(e.target.value); setPreview(null); }}>
          <option value="INDIVIDUAL">Individual row amounts</option><option value="EXACT">Exact amount</option>
          <option value="FIXED_INCREASE">Fixed increase</option><option value="FIXED_DECREASE">Fixed decrease</option>
          <option value="PERCENT_INCREASE">Percentage increase</option><option value="PERCENT_DECREASE">Percentage decrease</option>
        </select></label>
        {method !== 'INDIVIDUAL' && <label className="grid gap-1 text-sm font-medium">Adjustment amount <input className={inputClass} type="number" min="0" step="0.0001" required value={adjustment} onChange={(e) => { setAdjustment(e.target.value); setPreview(null); }} /></label>}
      </div>
      <div className="overflow-x-auto rounded-xl border bg-white"><table className="w-full min-w-[1100px] text-left text-sm"><thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500"><tr><th className="p-3">Select</th><th className="p-3">Test / code</th><th className="p-3">Category / scope</th><th className="p-3">Status</th><th className="p-3">Current effective price / scheduled price</th><th className="p-3">Proposed test price (INR)</th><th className="p-3">MRP (optional)</th><th className="p-3">Selling price (optional)</th><th className="p-3">Last published by</th><th className="p-3">Actions</th></tr></thead>
      <tbody>{rows.slice(page * 20, page * 20 + 20).map((row) => <tr className="border-t" key={row.id}>
        <td className="p-3"><input type="checkbox" aria-label={`Select ${row.name}`} checked={!!selected[row.id]} onChange={(e) => { setSelected((old) => { const next = { ...old }; if (e.target.checked) next[row.id] = { price: '', mrp: '', sellingPrice: '' }; else delete next[row.id]; return next; }); setPreview(null); }} /></td>
        <td className="p-3">{row.name}<small className="block text-slate-500">{row.code}</small></td><td className="p-3">{row.category_name || 'Uncategorized'}<small className="block text-slate-500">{branch ? 'Branch override / central fallback' : 'Central hospital'}</small></td><td className="p-3">{row.pricing_status}</td><td className="p-3">{row.current_price ?? 'Not configured'}{row.scheduled_price != null && <small className="block">Scheduled: {row.scheduled_price}</small>}{row.effective_from && <small className="block">{new Date(row.effective_from).toLocaleString()}</small>}</td>
        {['price', 'mrp', 'sellingPrice'].map((field) => <td className="p-3" key={field}><input className={`${inputClass} w-32`} aria-label={`${row.name} ${field}`} type="number" min="0" step="0.0001" required={method === 'INDIVIDUAL' && field === 'price' && !!selected[row.id]} disabled={method !== 'INDIVIDUAL' || !selected[row.id]} value={selected[row.id]?.[field] || ''} onChange={(e) => change(row.id, field, e.target.value)} /></td>)}
        <td className="p-3">{row.last_published_by || 'Pending'}</td><td className="p-3"><div className="flex flex-col items-start gap-2"><button type="button" onClick={() => { setSelected({ [row.id]: { price: '', mrp: '', sellingPrice: '' } }); setPreview(null); }}>{row.latest_version_id ? 'Create revision' : 'Set initial scope price'}</button><button type="button" onClick={() => setHistoryTest(row.id)}>View history</button></div></td>
      </tr>)}</tbody></table>{!rows.length && <p className="p-4">No laboratory tests match this scope and search.</p>}</div>
      <div className="flex gap-4"><button type="button" disabled={!page} onClick={() => setPage(page - 1)}>Previous</button><span>Page {page + 1}</span><button type="button" disabled={(page + 1) * 20 >= rows.length} onClick={() => setPage(page + 1)}>Next</button></div>
      <label className="block">Effective from (your local timezone) <input type="datetime-local" className={inputClass} required value={effective} onChange={(e) => { setEffective(e.target.value); setPreview(null); }} /></label>
      <label className="block">Reason / notes <textarea className={inputClass} required maxLength={500} value={reason} onChange={(e) => { setReason(e.target.value); setPreview(null); }} /></label>
      <label className="flex gap-2"><input type="checkbox" checked={confirmed} onChange={(e) => { setConfirmed(e.target.checked); setPreview(null); }} />I confirm these proposed prices and their scope.</label>
      <button className="rounded bg-blue-700 px-4 py-2 text-white" disabled={!confirmed || !Object.keys(selected).length || validate.isPending}>Validate & preview selected prices</button>
    </form>}
    <PricingTransfer branch={branch} onPreview={setPreview} />
    <PricingAnalytics branch={branch} />
    <PricingPreview preview={preview} publish={() => publish.mutate()} pending={publish.isPending} />
    {historyTest && <section id="history" className="rounded-xl border bg-white p-4"><h2 className="font-semibold">Immutable pricing history</h2>{history.isLoading ? <p>Loading history…</p> : <div className="overflow-auto"><table className="w-full text-left text-sm"><thead><tr><th>Version</th><th>Test price</th><th>MRP</th><th>Selling price</th><th>Effective</th><th>Reason</th><th>State</th></tr></thead><tbody>{history.data?.map((v) => <tr key={v.id}><td>{v.version_number || 'Legacy'}</td><td>{v.price}</td><td>{v.mrp ?? '—'}</td><td>{v.selling_price ?? 'Uses test price'}</td><td>{new Date(v.effective_from).toLocaleString()}</td><td>{v.change_reason}</td><td>{v.temporal_status}</td></tr>)}</tbody></table>{!history.data?.length && <p>No versions in this scope.</p>}</div>}</section>}
  </div>;
}
