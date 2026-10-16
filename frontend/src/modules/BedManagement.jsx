import { useQuery } from '@tanstack/react-query';
import { Button } from '../components/Button';

const BED_STATES = [
  { key: 'AVAILABLE', label: 'Available', color: 'bg-green-100 text-green-800' },
  { key: 'RESERVED', label: 'Reserved', color: 'bg-amber-100 text-amber-800' },
  { key: 'OCCUPIED', label: 'Occupied', color: 'bg-red-100 text-red-800' },
  { key: 'MAINTENANCE', label: 'Maintenance', color: 'bg-slate-100 text-slate-800' },
  { key: 'BLOCKED', label: 'Blocked', color: 'bg-purple-100 text-purple-800' },
];

export default function BedManagement() {
  const { data, isLoading, error } = useQuery({
    queryKey: ['beds'],
    queryFn: async () => {
      const response = await fetch('/api/v1/beds');
      return response.json();
    },
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading beds...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading beds</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const beds = data?.items || data?.data || [];

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Bed Management</h1>
        <Button variant="primary">Transfer Bed</Button>
      </div>

      <div className="flex gap-4 mb-6">
        {BED_STATES.map((state) => (
          <div key={state.key} className="flex items-center gap-2">
            <span className={`px-2 py-1 rounded-full text-xs font-medium ${state.color}`}>
              {state.label}
            </span>
          </div>
        ))}
      </div>

      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Ward</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Room</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Bed</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">State</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Patient</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Actions</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {beds.map((bed) => (
              <tr key={bed.id}>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">{bed.ward || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">{bed.room || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-slate-900">{bed.bedNumber || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap">
                  <span className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                    BED_STATES.find(s => s.key === bed.state)?.color || 'bg-slate-100 text-slate-800'
                  }`}>
                    {bed.state || 'AVAILABLE'}
                  </span>
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">{bed.patientName || '—'}</td>
                <td className="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
                  {bed.state === 'AVAILABLE' && (
                    <Button variant="primary" size="sm">Admit</Button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}