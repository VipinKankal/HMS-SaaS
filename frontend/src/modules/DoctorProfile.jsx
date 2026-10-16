import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { doctorService } from '../services/doctor';
import { Button } from '../components/Button';
import { formatDate } from '../lib/utils';

export default function DoctorProfile() {
  const { id } = useParams();
  const { data, isLoading, error } = useQuery({
    queryKey: ['doctor', id],
    queryFn: () => doctorService.get(id),
    enabled: !!id,
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading doctor profile...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading doctor</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.history.back()} variant="primary">
          Back
        </Button>
      </div>
    );
  }

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">
            {data?.firstName} {data?.lastName}
          </h1>
          <p className="text-slate-500">{data?.specialization || 'Doctor'}</p>
        </div>
        <Button variant="secondary" onClick={() => window.history.back()}>
          Back
        </Button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <h3 className="text-sm font-semibold text-slate-700 mb-4">Profile</h3>
          <div className="space-y-3 text-sm">
            <div className="flex justify-between">
              <span className="text-slate-500">Department</span>
              <span>{data?.department || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Specialization</span>
              <span>{data?.specialization || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Status</span>
              <span className="text-green-600">{data?.status || 'ACTIVE'}</span>
            </div>
          </div>
        </div>

        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <h3 className="text-sm font-semibold text-slate-700 mb-4">Fees</h3>
          <div className="space-y-3 text-sm">
            <div className="flex justify-between">
              <span className="text-slate-500">Consultation Fee</span>
              <span>${data?.consultationFee || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Currency</span>
              <span>{data?.currency || 'USD'}</span>
            </div>
          </div>
        </div>

        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <h3 className="text-sm font-semibold text-slate-700 mb-4">Branches</h3>
          <div className="space-y-2">
            {(data?.branches || []).map((branch, idx) => (
              <div key={idx} className="flex items-center gap-2 text-sm text-slate-700">
                <span className="text-slate-500">•</span>
                {branch}
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}