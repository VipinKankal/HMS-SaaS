import { useQuery, useMutation } from '@tanstack/react-query';
import { opdService } from '../services/opd';
import { Button } from '../components/Button';
import { formatDateTime } from '../lib/utils';

export default function OpdQueue() {
  const { data, isLoading, error } = useQuery({
    queryKey: ['opd-queue'],
    queryFn: () => opdService.getQueue(),
  });

  const callMutation = useMutation({
    mutationFn: opdService.callPatient,
    onSuccess: () => {
      window.location.reload();
    },
  });

  const startMutation = useMutation({
    mutationFn: opdService.startConsultation,
    onSuccess: () => {
      window.location.reload();
    },
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading OPD queue...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading OPD queue</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const queue = data?.items || data?.data || [];

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">OPD Queue</h1>
        <Button variant="primary">Refresh</Button>
      </div>

      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Token</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Patient</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Appointment</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Doctor</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Waiting Since</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Status</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Actions</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {queue.map((item) => (
              <tr key={item.token || item.id}>
                <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-slate-900">
                  #{item.token || item.id}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">
                  {item.patientName || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {item.appointmentId || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {item.doctorName || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {item.waitingSince ? formatDateTime(item.waitingSince) : '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap">
                  <span className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                    item.status === 'WAITING' ? 'bg-amber-100 text-amber-800' :
                    item.status === 'CALLED' ? 'bg-blue-100 text-blue-800' :
                    item.status === 'IN_CONSULTATION' ? 'bg-purple-100 text-purple-800' :
                    'bg-slate-100 text-slate-800'
                  }`}>
                    {item.status || 'WAITING'}
                  </span>
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
                  <div className="flex gap-2 justify-end">
                    {item.status === 'WAITING' && (
                      <Button
                        size="sm"
                        onClick={() => callMutation.mutate(item.token || item.id)}
                        variant="primary"
                        disabled={callMutation.isPending}
                      >
                        Call
                      </Button>
                    )}
                    {item.status === 'CALLED' && (
                      <Button
                        size="sm"
                        onClick={() => startMutation.mutate(item.token || item.id)}
                        variant="primary"
                        disabled={startMutation.isPending}
                      >
                        Start Consultation
                      </Button>
                    )}
                    <Button
                      size="sm"
                      variant="link"
                      onClick={() => window.location.hash = `/internal/patients/${item.patientId || item.patientUhid}`}
                    >
                      View Patient
                    </Button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}