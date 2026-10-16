import { useQuery } from '@tanstack/react-query';
import { Button } from '../components/Button';

export default function SaaSBilling() {
  const { data, isLoading, error } = useQuery({
    queryKey: ['saas-billing'],
    queryFn: async () => {
      const response = await fetch('/api/v1/saasbilling/subscriptions');
      return response.json();
    },
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading SaaS billing...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading SaaS billing</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const subscriptions = data?.items || data?.data || [];

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">SaaS Billing</h1>
      </div>

      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Organization</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Branch</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Plan</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Status</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Start Date</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">End Date</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Next Billing</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {subscriptions.map((sub) => (
              <tr key={sub.id}>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">{sub.organization || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">{sub.branch || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">{sub.plan || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap">
                  <span className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                    sub.status === 'ACTIVE' ? 'bg-green-100 text-green-800' :
                    sub.status === 'TRIAL' ? 'bg-blue-100 text-blue-800' :
                    sub.status === 'EXPIRED' ? 'bg-red-100 text-red-800' :
                    sub.status === 'CANCELLED' ? 'bg-slate-100 text-slate-800' :
                    'bg-amber-100 text-amber-800'
                  }`}>
                    {sub.status || 'ACTIVE'}
                  </span>
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">{sub.startDate || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">{sub.endDate || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">{sub.nextBillingDate || '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}