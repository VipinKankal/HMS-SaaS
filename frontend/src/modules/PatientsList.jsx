import { useState, useEffect } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { patientService } from '../services/patient';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useToast } from '../hooks/useToast';
import { formatDateTime } from '../lib/utils';

export default function PatientsList() {
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['patients', { search, page, pageSize }],
    queryFn: () =>
      patientService.list({ search, page, pageSize }),
  });

  const createMutation = useMutation({
    mutationFn: patientService.create,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['patients'] });
      showToast({ title: 'Success', description: 'Patient created successfully', type: 'success' });
      navigate('/internal/patients');
    },
    onError: (error) => {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    },
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <div className="animate-pulse bg-slate-200 rounded h-8 w-32 mx-auto mb-4" />
        <p className="text-slate-500">Loading patients...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading patients</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => refetch()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const patients = data?.items || data?.data || [];
  const total = data?.total || data?.count || 0;
  const totalPages = Math.ceil(total / pageSize);

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Patients</h1>
        <Button onClick={() => navigate('/internal/patients/register')} variant="primary">
          Register Patient
        </Button>
      </div>

      <div className="flex gap-4 mb-6">
        <Input
          placeholder="Search by UHID, name, or mobile..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="max-w-xs"
        />
        <Select
          label="Page size"
          options={[
            { value: '10', label: '10' },
            { value: '25', label: '25' },
            { value: '50', label: '50' },
          ]}
          value={String(pageSize)}
          onChange={(v) => {
            setPageSize(parseInt(v));
            setPage(1);
          }}
        />
      </div>

      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">UHID</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Name</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Age</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Gender</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Mobile</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Last Visit</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Status</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Actions</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {patients.map((patient) => (
              <tr key={patient.uhid || patient.id}>
                <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-slate-900">
                  {patient.uhid || patient.id}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">
                  {patient.firstName} {patient.lastName}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {patient.age || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {patient.gender || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {patient.mobile || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {patient.lastVisit ? formatDateTime(patient.lastVisit) : '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap">
                  <span className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                    patient.status === 'ACTIVE' ? 'bg-green-100 text-green-800' : 'bg-slate-100 text-slate-800'
                  }`}>
                    {patient.status || 'ACTIVE'}
                  </span>
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
                  <Button
                    variant="link"
                    size="sm"
                    onClick={() => navigate(`/internal/patients/${patient.uhid || patient.id}`)}
                  >
                    View
                  </Button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="mt-6 flex items-center justify-between">
        <p className="text-sm text-slate-500">
          Showing {patients.length} of {total} patients
        </p>
        <div className="flex gap-2">
          {page > 1 && (
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setPage(page - 1)}
            >
              Previous
            </Button>
          )}
          <span className="text-sm text-slate-500">Page {page} of {totalPages}</span>
          {page < totalPages && (
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setPage(page + 1)}
            >
              Next
            </Button>
          )}
        </div>
      </div>
    </div>
  );
}