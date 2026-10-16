import { useQuery } from '@tanstack/react-query';
import { laboratoryService } from '../services/laboratory';
import { Button } from '../components/Button';

const TABS = [
  { key: 'orders', label: 'Orders' },
  { key: 'samples', label: 'Samples' },
  { key: 'processing', label: 'Processing' },
  { key: 'results', label: 'Results' },
  { key: 'verification', label: 'Verification' },
  { key: 'finalization', label: 'Finalization' },
  { key: 'reports', label: 'Reports' },
  { key: 'rejected', label: 'Rejected Samples' },
];

export default function Laboratory() {
  const [activeTab, setActiveTab] = useState('orders');
  const { data, isLoading, error } = useQuery({
    queryKey: ['lab-orders'],
    queryFn: () => laboratoryService.listOrders(),
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading laboratory...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading laboratory</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const orders = data?.items || data?.data || [];

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Laboratory</h1>
      </div>

      <div className="border-b border-slate-200 mb-6">
        <div className="flex overflow-x-auto space-x-1">
          {TABS.map((tab) => (
            <button
              key={tab.key}
              onClick={() => setActiveTab(tab.key)}
              className={`px-4 py-2 text-sm font-medium border-b-2 transition-colors ${
                activeTab === tab.key
                  ? 'border-brand-600 text-brand-600'
                  : 'border-transparent text-slate-500 hover:text-slate-700 hover:bg-slate-50'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Order #</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Patient</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Doctor</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Priority</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Tests</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Status</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Actions</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {orders.map((order) => (
              <tr key={order.id}>
                <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-slate-900">
                  {order.orderNumber || order.id}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">
                  {order.patientName || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {order.doctorName || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {order.priority || 'NORMAL'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {order.tests?.length > 0 ? order.tests.join(', ') : '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap">
                  <span className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                    order.status === 'COLLECTED' ? 'bg-blue-100 text-blue-800' :
                    order.status === 'PROCESSING' ? 'bg-purple-100 text-purple-800' :
                    order.status === 'VERIFIED' ? 'bg-green-100 text-green-800' :
                    order.status === 'FINALIZED' ? 'bg-emerald-100 text-emerald-800' :
                    order.status === 'REJECTED' ? 'bg-red-100 text-red-800' :
                    'bg-slate-100 text-slate-800'
                  }`}>
                    {order.status || 'PENDING'}
                  </span>
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
                  <Button variant="link" size="sm">View</Button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}