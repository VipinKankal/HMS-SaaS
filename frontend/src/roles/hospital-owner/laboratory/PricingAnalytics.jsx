import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';

export default function PricingAnalytics({ branch }) {
  const [open, setOpen] = useState(false);
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [period, setPeriod] = useState({});
  const [page, setPage] = useState(0);
  const analytics = useQuery({ queryKey: ['laboratory', 'analytics', branch, period],
    queryFn: () => laboratoryApi.analytics({ branchId: branch || undefined, ...period }), enabled: open });
  return <section className="rounded-xl border bg-white p-4 space-y-3" aria-label="Laboratory pricing analytics">
    <button type="button" className="font-semibold" aria-expanded={open} onClick={() => setOpen(!open)}>Laboratory pricing analytics</button>
    {open && <>
      <form className="flex flex-wrap gap-3" onSubmit={(e) => { e.preventDefault(); setPage(0); setPeriod({ from: from ? new Date(from).toISOString() : undefined, to: to ? new Date(to).toISOString() : undefined }); }}>
        <label>Analytics from <input type="datetime-local" value={from} onChange={(e) => setFrom(e.target.value)} /></label>
        <label>Analytics to <input type="datetime-local" value={to} onChange={(e) => setTo(e.target.value)} /></label>
        <button>Apply period</button>
      </form>
      {analytics.isLoading && <p role="status">Loading analytics...</p>}
      {analytics.error && <p role="alert">{analytics.error.response?.data?.message || analytics.error.message}</p>}
      {analytics.data && <>
        <p>{analytics.data.note}</p>
        <dl className="grid grid-cols-2 gap-3 md:grid-cols-5">{Object.entries(analytics.data.summary).map(([key, value]) => <div key={key}><dt>{key.replaceAll('_', ' ')}</dt><dd className="font-bold">{value}</dd></div>)}</dl>
        <h3 className="font-semibold">Issued laboratory invoice lines by branch and test</h3>
        <div className="overflow-auto"><table className="w-full text-left text-sm"><thead><tr><th>Day</th><th>Branch</th><th>Test</th><th>Billed</th><th>Attributed collections</th><th>Attributed refunds</th></tr></thead>
          <tbody>{analytics.data.revenue.slice(page * 20, page * 20 + 20).map((r, i) => <tr key={i}><td>{r.day}</td><td>{r.branch_id}</td><td>{r.test_name}</td><td>{r.billed}</td><td>{r.attributed_collections}</td><td>{r.attributed_refunds}</td></tr>)}</tbody>
        </table></div>
        {!analytics.data.revenue.length && <p>No issued laboratory invoice lines in this period.</p>}
        <div className="flex gap-3"><button type="button" disabled={!page} onClick={() => setPage(page - 1)}>Previous analytics page</button><span>Page {page + 1}</span><button type="button" disabled={(page + 1) * 20 >= analytics.data.revenue.length} onClick={() => setPage(page + 1)}>Next analytics page</button></div>
        <p>{analytics.data.priceChanges.length} price versions became effective in this period.</p>
      </>}
    </>}
  </section>;
}
