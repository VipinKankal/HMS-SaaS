import { useMemo, useState } from 'react'
import { UserPlus } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import PatientFilters from '../components/PatientFilters.jsx'
import PatientQuickPreview from '../components/PatientQuickPreview.jsx'
import PatientStats from '../components/PatientStats.jsx'
import PatientTable from '../components/PatientTable.jsx'
import { usePatients } from '../hooks/usePatients.js'
import { filterPatients } from '../utils/patientUtils.js'

const initialFilters = { search: '', abhaStatus: 'all', documentsStatus: 'all', status: 'all', sort: 'recent' }

export default function PatientsPage() {
  const navigate = useNavigate()
  const patientsQuery = usePatients()
  const [filters, setFilters] = useState(initialFilters)
  const [page, setPage] = useState(1)
  const [previewPatient, setPreviewPatient] = useState(null)
  const patients = patientsQuery.data || []
  const filteredPatients = useMemo(() => filterPatients(patients, filters), [patients, filters])

  function updateFilters(nextFilters) {
    setFilters(nextFilters)
    setPage(1)
  }

  if (patientsQuery.isPending) return <LoadingState label="Loading patient directory" />
  if (patientsQuery.isError) return <ErrorState message={patientsQuery.error.message} onRetry={() => patientsQuery.refetch()} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        description="Search branch-scoped records, review identity follow-up, and open patient profiles."
        eyebrow="Reception desk"
        title="Patients"
        actions={(
          <Button onClick={() => navigate('/receptionist/patients/new')}>
            <UserPlus aria-hidden="true" size={16} />
            New registration
          </Button>
        )}
      />

      <PatientStats patients={patients} />
      <PatientFilters filters={filters} onChange={updateFilters} />
      <PatientTable
        onOpenProfile={(patient) => navigate(`/receptionist/patients/${encodeURIComponent(patient.id)}`)}
        onPageChange={setPage}
        onPreview={setPreviewPatient}
        page={page}
        patients={filteredPatients}
      />
      <PatientQuickPreview onClose={() => setPreviewPatient(null)} patient={previewPatient} />
    </div>
  )
}
