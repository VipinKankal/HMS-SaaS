import { useQuery } from '@tanstack/react-query';
import { Button } from '../components/Button';

export default function IpdDashboard() {
  const { data, isLoading, error } = useQuery({
    queryKey: ['ipd-dashboard'],
    queryFn: async () => {
      const response = await fetch('/api/v1/ipd/dashboard');
      return response.json();
    },
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading IPD dashboard...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading IPD dashboard</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const stats = data || {
    totalAdmissions: 0,
    currentPatients: 0,
    availableBeds: 0,
    occupiedBeds: 0,
    reservedBeds: 0,
    dischargesToday: 0,
  };

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">IPD Dashboard</h1>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6 mb-8">
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Total Admissions</p>
          <p className="text-2xl font-bold text-slate-900">{stats.totalAdmissions}</p>
        </div>
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Current Patients</p>
          <p className="text-2xl font-bold text-slate-900">{stats.currentPatients}</p>
        </div>
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Available Beds</p>
          <p className="text-2xl font-bold text-green-600">{stats.availableBeds}</p>
        </div>
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Occupied Beds</p>
          <p className="text-2xl font-bold text-slate-900">{stats.occupiedBeds}</p>
        </div>
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Reserved Beds</p>
          <p className="text-2xl font-bold text-amber-600">{stats.reservedBeds}</p>
        </div>
        <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Discharges Today</p>
          <p className="text-2xl font-bold text-slate-900">{stats.dischargesToday}</p>
        </div>
      </div>

      <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
        <h3 className="text-sm font-semibold text-slate-700 mb-4">Recent Admissions</h3>
        <p className="text-slate-500">No admission data available.</p>
      </div>
    </div>
  );
}