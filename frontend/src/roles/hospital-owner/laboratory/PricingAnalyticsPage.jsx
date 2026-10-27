import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { branchService } from '../../../api/branch.api';
import PricingAnalytics from './PricingAnalytics';

export default function PricingAnalyticsPage() {
  const [branch, setBranch] = useState('');
  const branches = useQuery({ queryKey: ['laboratory', 'branches'], queryFn: () => branchService.list({ size: 100 }) });
  return <div className="space-y-5"><h1 className="text-2xl font-bold">Laboratory Pricing Analytics</h1>
    {branches.error && <p role="alert">{branches.error.message}</p>}
    <label>Analytics branch <select value={branch} onChange={(e) => setBranch(e.target.value)}><option value="">All hospital branches</option>{(branches.data?.items || branches.data?.content || []).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></label>
    <PricingAnalytics branch={branch} />
  </div>;
}
