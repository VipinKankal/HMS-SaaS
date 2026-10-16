import { useQuery } from '@tanstack/react-query';
import { doctorService } from '../services/doctor';
import { Button } from '../components/Button';

export default function DoctorList() {
  const { data, isLoading, error } = useQuery({
    queryKey: ['doctors'],
    queryFn: () => doctorService.list(),
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading doctors...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading doctors</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const doctors = data?.items || data?.data || [];

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Doctors</h1>
        <Button variant="primary">Add Doctor</Button>
      </div>

      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Name</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Department</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Specialization</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Branches</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Status</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Actions</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {doctors.map((doctor) => (
              <tr key={doctor.id}>
                <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-slate-900">
                  {doctor.firstName} {doctor.lastName}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {doctor.department || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {doctor.specialization || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {doctor.branches?.length > 0 ? doctor.branches.join(', ') : '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap">
                  <span className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                    doctor.status === 'ACTIVE' ? 'bg-green-100 text-green-800' : 'bg-slate-100 text-slate-800'
                  }`}>
                    {doctor.status || 'ACTIVE'}
                  </span>
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
                  <Button
                    variant="link"
                    size="sm"
                    onClick={() => window.location.hash = `/internal/doctors/${doctor.id}`}
                  >
                    View
                  </Button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}