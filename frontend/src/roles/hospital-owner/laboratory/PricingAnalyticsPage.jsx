import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';

export default function PricingAnalyticsPage() {
  const [branch, setBranch] = useState('');
  const [category, setCategory] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const analytics = useQuery({
    queryKey: ['laboratory', 'pricing-analytics', branch, category, from, to],
    queryFn: () => laboratoryApi.packagePricingCatalog({ branchId: branch || undefined, search: '' }),
    enabled: false,
  });
  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">Pricing Analytics</h1>
        <p>Actual billing-based laboratory pricing monitoring.</p>
      </header>
      <div className="grid gap-3 md:grid-cols-4">
        {['Total Tests', 'Active Prices', 'Pricing Pending', 'Scheduled'].map((label) => (
          <div key={label} className="rounded-xl border bg-white p-4">{label}<strong className="block text-2xl">—</strong></div>
        ))}
      </div>
      <div className="rounded-xl border bg-white p-4">
        <h2 className="font-semibold mb-3">Filters</h2>
        <div className="grid gap-3 md:grid-cols-4">
          <label>Branch <select className="rounded border p-2" value={branch} onChange={(e) => setBranch(e.target.value)}>
            <option value="">All</option>
          </select></label>
          <label>Category <input className="rounded border p-2" value={category} onChange={(e) => setCategory(e.target.value)} /></label>
          <label>From <input className="rounded border p-2" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></label>
          <label>To <input className="rounded border p-2" type="date" value={to} onChange={(e) => setTo(e.target.value)} /></label>
        </div>
        <p className="text-xs text-slate-500 mt-3">Analytics requires billing integration data. Placeholder pending wired billing aggregates.</p>
      </div>
    </div>
  );
}
