import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { appointmentService } from '../services/appointment';
import { Button } from '../components/Button';
import { useToast } from '../hooks/useToast';

export default function AppointmentDetails() {
  const { id } = useParams();
  const { showToast } = useToast();
  const { data, isLoading, error } = useQuery({
    queryKey: ['appointment', id],
    queryFn: () => appointmentService.get(id),
    enabled: !!id,
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading appointment details...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading appointment</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.history.back()} variant="primary">
          Back
        </Button>
      </div>
    );
  }

  const apt = data;
  const statusActions = {
    PENDING: ['CONFIRM', 'CANCEL'],
    CONFIRMED: ['CHECK_IN', 'CANCEL', 'NO_SHOW'],
    CHECKED_IN: ['START_CONSULTATION', 'CANCEL'],
    IN_CONSULTATION: ['COMPLETE', 'CANCEL'],
    COMPLETED: [],
    CANCELLED: [],
    NO_SHOW: [],
  };

  const availableActions = statusActions[apt?.status || 'PENDING'] || [];

  const handleAction = async (action) => {
    try {
      await appointmentService.update(id, { status: action });
      showToast({ title: 'Success', description: `Appointment ${action.toLowerCase()}`, type: 'success' });
      window.location.reload();
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Appointment Details</h1>
        <Button variant="secondary" onClick={() => window.history.back()}>
          Back
        </Button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200 col-span-2 md:col-span-2">
          <h3 className="text-sm font-semibold text-slate-700 mb-4">Appointment Information</h3>
          <div className="space-y-4">
            <div className="flex justify-between">
              <span className="text-slate-500">Patient</span>
              <span className="font-medium">{apt?.patientName || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Doctor</span>
              <span className="font-medium">{apt?.doctorName || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Department</span>
              <span>{apt?.department || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Branch</span>
              <span>{apt?.branch || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Date & Time</span>
              <span>{apt?.dateTime || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Type</span>
              <span>{apt?.appointmentType || '—'}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Status</span>
              <span className={`font-medium ${apt?.status === 'CONFIRMED' ? 'text-green-600' : 'text-slate-600'}`}>
                {apt?.status || '—'}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Notes</span>
              <span>{apt?.notes || '—'}</span>
            </div>
          </div>
        </div>

        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200 md:col-span-1">
          <h3 className="text-sm font-semibold text-slate-700 mb-4">Actions</h3>
          <div className="space-y-2">
            {availableActions.map((action) => (
              <Button
                key={action}
                onClick={() => handleAction(action)}
                variant={action === 'CANCEL' ? 'danger' : 'primary'}
                className="w-full"
              >
                {action.replace('_', ' ')}
              </Button>
            ))}
            {availableActions.length === 0 && (
              <p className="text-sm text-slate-500">No actions available for this status.</p>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}