import { useState } from 'react';
import { NavLink, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ipdPricingApi as api } from '../../../api/ipdPricing.api';
import IpdPriceEditor from './IpdPriceEditor';
import IpdFinancialPanel from './IpdFinancialPanel';

const sections = [['overview', 'Overview'], ['admission', 'Admission charges'], ['wards', 'Ward pricing'], ['rooms', 'Room pricing'],
  ['beds', 'Bed pricing'], ['bulk-initial', 'Bulk initial pricing'], ['bulk-revision', 'Bulk revisions'], ['packages', 'Package pricing'],
  ['discounts-taxes', 'Discounts & taxes'], ['deposits', 'Deposits & payments'], ['insurance', 'Insurance / TPA'],
  ['history', 'Upcoming & history'], ['adjustments', 'Credit / debit notes'], ['analytics', 'Analytics'], ['reconciliation', 'Reconciliation']];
import { fieldClass, IpdError, IpdTable } from './IpdPricingComponents';
function Overview({ branchId }) {
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const query = useQuery({ queryKey: ['ipd-overview', branchId, from, to], queryFn: () => api.overview({ branchId: branchId || undefined, from: from ? new Date(from).toISOString() : undefined, to: to ? new Date(to).toISOString() : undefined }) });
  return <section className="space-y-4"><div className="flex flex-wrap gap-4"><label>From<input className={fieldClass} type="datetime-local" value={from} onChange={(e) => setFrom(e.target.value)} /></label><label>To<input className={fieldClass} type="datetime-local" value={to} onChange={(e) => setTo(e.target.value)} /></label></div><IpdError error={query.error} />
    {query.data && <><h2 className="text-lg font-semibold">Invoice and payment totals</h2><IpdTable rows={[query.data.financialTotals || {}]} /><h2 className="text-lg font-semibold">Package totals</h2><IpdTable rows={[query.data.packages || {}]} /><h2 className="text-lg font-semibold">Accommodation by actual occupancy and tariff version</h2><IpdTable rows={query.data.accommodationAllocations} /></>}
    {query.isLoading && <p role="status">Loading IPD activity…</p>}{query.data && <><div className="grid gap-3 sm:grid-cols-3">{[['Admissions in range', query.data.admissions?.admissions], ['Open admissions in range', query.data.admissions?.open_admissions], ['Occupied hours', query.data.occupancy?.occupied_hours]].map(([label, value]) => <div key={label} className="rounded-xl border bg-white p-4"><p>{label}</p><strong className="text-2xl">{value ?? '—'}</strong></div>)}</div><h2 className="text-lg font-semibold">Posted charges</h2><IpdTable rows={query.data.charges} /><p className="text-sm text-slate-500">{query.data.attribution}</p><h2 className="text-lg font-semibold">Pricing versions published in range</h2><IpdTable rows={query.data.versions} /></>}
  </section>;
}
function History({ branchId }) {
  const [page, setPage] = useState(0);
  const [upcoming, setUpcoming] = useState(false);
  const query = useQuery({ queryKey: ['ipd-history', branchId, page, upcoming], queryFn: () => api.history({ branchId: branchId || undefined, page, size: 25, upcoming }) });
  return <section className="space-y-4"><label className="flex gap-2"><input type="checkbox" checked={upcoming} onChange={(e) => { setUpcoming(e.target.checked); setPage(0); }} />Upcoming prices only</label><IpdError error={query.error} />{query.isLoading ? <p role="status">Loading immutable history…</p> : <IpdTable rows={query.data?.items} />}<div className="flex gap-4"><button disabled={!page} onClick={() => setPage(page - 1)}>Previous</button><span>Page {page + 1}</span><button disabled={(page + 1) * 25 >= (query.data?.totalElements || 0)} onClick={() => setPage(page + 1)}>Next</button></div></section>;
}
export default function IpdPricingPage() {
  const { section = 'overview' } = useParams();
  const [branchId, setBranchId] = useState('');
  const branches = useQuery({ queryKey: ['ipd-branches'], queryFn: api.branches });
  const title = sections.find(([id]) => id === section)?.[1] || 'Overview';
  return <main className="space-y-5"><header><p className="text-sm text-slate-500">Hospital Owner / IPD Pricing</p><h1 className="text-2xl font-bold">{title}</h1><p className="mt-1 text-slate-600">Publish tariffs, review locked admission charges and reconcile financial records.</p></header>
    <nav aria-label="IPD pricing" className="flex flex-wrap gap-2">{sections.map(([id, label]) => <NavLink key={id} to={`/hospital-owner/ipd-pricing/${id}`} className={({ isActive }) => `rounded-lg border px-3 py-2 text-sm ${isActive ? 'bg-blue-700 text-white' : 'bg-white text-slate-700'}`}>{label}</NavLink>)}</nav>
    <IpdError error={branches.error} /><label className="block max-w-md">Pricing / reporting scope<select className={fieldClass} value={branchId} onChange={(e) => setBranchId(e.target.value)}><option value="">Central hospital / all branches</option>{(branches.data || []).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></label>
    {['overview', 'analytics'].includes(section) ? <Overview key={branchId} branchId={branchId} /> : section === 'history' ? <History key={branchId} branchId={branchId} /> : ['deposits', 'insurance', 'adjustments', 'reconciliation', 'discounts-taxes'].includes(section) ? <IpdFinancialPanel key={`${section}:${branchId}`} section={section} branchId={branchId} /> : <IpdPriceEditor key={`${section}:${branchId}`} section={section} branchId={branchId} />}
  </main>;
}
