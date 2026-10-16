import { useQuery } from '@tanstack/react-query';
import { appointmentService } from '../services/appointment';
import { Button } from '../components/Button';

const VIEWS = ['day', 'week', 'month'];

export default function AppointmentCalendar() {
  const [view, setView] = useState('day');
  const [date, setDate] = useState(new Date().toISOString().split('T')[0]);
  const [filters, setFilters] = useState({
    doctor: '',
    department: '',
    branch: '',
    status: '',
  });

  const { data, isLoading, error } = useQuery({
    queryKey: ['appointments', { view, date, filters }],
    queryFn: () => appointmentService.list({ view, date, ...filters }),
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading appointments...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading appointments</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const appointments = data?.items || data?.data || [];

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Appointment Calendar</h1>
        <Button variant="primary">Book Appointment</Button>
      </div>

      <div className="flex gap-4 mb-6">
        {VIEWS.map((v) => (
          <Button
            key={v}
            onClick={() => setView(v)}
            variant={view === v ? 'primary' : 'secondary'}
            size="sm"
          >
            {v.charAt(0).toUpperCase() + v.slice(1)}
          </Button>
        ))}
      </div>

      <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200 h-[600px] overflow-y-auto">
        <h3 className="text-lg font-semibold text-slate-900 mb-4">
          {view.charAt(0).toUpperCase() + view.slice(1)} View - {date}
        </h3>

        {appointments.length === 0 ? (
          <div className="text-center py-20 text-slate-500">
            No appointments found for this view.
          </div>
        ) : (
          <div className="space-y-4">
            {appointments.map((apt) => (
              <div key={apt.id} className="flex items-center justify-between p-4 border border-slate-200 rounded-lg">
                <div>
                  <div className="font-medium text-slate-900">{apt.patientName || 'Patient'}</div>
                  <div className="text-sm text-slate-500">
                    {apt.doctorName || 'Doctor'} • {apt.time || '—'}
                  </div>
                </div>
                <span className={`px-2 py-1 rounded-full text-xs font-medium ${
                  apt.status === 'CONFIRMED' ? 'bg-green-100 text-green-800' :
                  apt.status === 'PENDING' ? 'bg-amber-100 text-amber-800' :
                  'bg-slate-100 text-slate-800'
                }`}>
                  {apt.status || 'PENDING'}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}