import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { patientService } from '../services/patient';
import { Button } from '../components/Button';
import { useToast } from '../hooks/useToast';
import { formatDateTime, formatDate, displayName } from '../lib/utils';

const TABS = [
  { key: 'overview', label: 'Overview' },
  { key: 'appointments', label: 'Appointments' },
  { key: 'opd-visits', label: 'OPD Visits' },
  { key: 'clinical', label: 'Clinical' },
  { key: 'prescriptions', label: 'Prescriptions' },
  { key: 'laboratory', label: 'Laboratory' },
  { key: 'radiology', label: 'Radiology' },
  { key: 'ipd', label: 'IPD' },
  { key: 'billing', label: 'Billing' },
  { key: 'payments', label: 'Payments' },
  { key: 'documents', label: 'Documents' },
  { key: 'consents', label: 'Consents' },
  { key: 'audit', label: 'Audit/Activity' },
];

export default function PatientProfile() {
  const { uhid } = useParams();
  const { showToast } = useToast();
  const [activeTab, setActiveTab] = useState('overview');

  const { data: patient, isLoading, error } = useQuery({
    queryKey: ['patient', uhid],
    queryFn: () => patientService.get(uhid),
    enabled: !!uhid,
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <div className="animate-pulse bg-slate-200 rounded h-8 w-32 mx-auto mb-4" />
        <p className="text-slate-500">Loading patient profile...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading patient</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  return (
    <div className="p-6">
      {/* Patient Header */}
      <div className="flex items-center justify-between mb-6">
        <div>
          <div className="flex items-center gap-4">
            <div className="w-16 h-16 bg-brand-100 rounded-full flex items-center justify-center text-brand-600 text-xl font-bold">
              {patient.firstName?.charAt(0) || '?'}{patient.lastName?.charAt(0) || '?'}
            </div>
            <div>
              <h1 className="text-2xl font-bold text-slate-900">
                {displayName(patient)}
              </h1>
              <p className="text-slate-500">UHID: {patient.uhid || patient.id}</p>
            </div>
          </div>
          <div className="flex gap-2">
            <Button variant="secondary" onClick={() => window.history.back()}>
              Back
            </Button>
            <Button variant="primary">Edit Patient</Button>
          </div>
        </div>
      </div>

      {/* Patient Info Grid */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-8">
        <div className="bg-white p-4 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Age</p>
          <p className="text-lg font-medium text-slate-900">{patient.age || '—'}</p>
        </div>
        <div className="bg-white p-4 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Gender</p>
          <p className="text-lg font-medium text-slate-900">{patient.gender || '—'}</p>
        </div>
        <div className="bg-white p-4 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Blood Group</p>
          <p className="text-lg font-medium text-slate-900">{patient.bloodGroup || '—'}</p>
        </div>
        <div className="bg-white p-4 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Mobile</p>
          <p className="text-lg font-medium text-slate-900">{patient.mobile || '—'}</p>
        </div>
        <div className="bg-white p-4 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Last Visit</p>
          <p className="text-lg font-medium text-slate-900">
            {patient.lastVisit ? formatDateTime(patient.lastVisit) : '—'}
          </p>
        </div>
        <div className="bg-white p-4 rounded-lg shadow-sm border border-slate-200">
          <p className="text-xs font-medium text-slate-500 uppercase">Status</p>
          <span className={`text-lg font-medium ${
            patient.status === 'ACTIVE' ? 'text-green-800' : 'text-slate-800'
          }`}>
            {patient.status || 'ACTIVE'}
          </span>
        </div>
      </div>

      {/* Tabs */}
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

      {/* Tab Content */}
      <div className="space-y-6">
        {activeTab === 'overview' && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
              <h3 className="text-sm font-semibold text-slate-700 mb-4">Contact Information</h3>
              <div className="space-y-3 text-sm">
                <div className="flex justify-between">
                  <span className="text-slate-500">Email</span>
                  <span>{patient.email || '—'}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-500">Address</span>
                  <span>{patient.address || '—'}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-500">City, State</span>
                  <span>
                    {patient.city || '—'}{patient.city && patient.state ? ', ' : ''}{patient.state || ''}
                  </span>
                </div>
              </div>
            </div>
            <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
              <h3 className="text-sm font-semibold text-slate-700 mb-4">Identifiers</h3>
              <div className="space-y-3 text-sm">
                <div className="flex justify-between">
                  <span className="text-slate-500">Government ID</span>
                  <span>{patient.governmentId || '—'}</span>
                </div>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'appointments' && (
          <div className="text-center py-20">
            <p className="text-slate-500">No appointments found.</p>
          </div>
        )}

        {activeTab === 'clinical' && (
          <div className="text-center py-20">
            <p className="text-slate-500">No clinical records found.</p>
          </div>
        )}

        {/* Other tabs show empty state */}
        {!['overview'].includes(activeTab) && (
          <div className="text-center py-20">
            <p className="text-slate-500">No data available for this section.</p>
          </div>
        )}
      </div>
    </div>
  );
}