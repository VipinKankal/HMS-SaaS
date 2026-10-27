import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { ArrowLeft, CalendarPlus, FileText, History, Users, UserRound, Ticket } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent } from '../../../components/ui/Card.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { usePatient, usePatientActions } from '../hooks/usePatients.js'
import { formatDate } from '../../../utils/formatters.js'
import OverviewTab from '../components/OverviewTab.jsx'
import FamilyTab from '../components/FamilyTab.jsx'
import DocumentsTab from '../components/DocumentsTab.jsx'
import VisitsTokensTab from '../components/VisitsTokensTab.jsx'
import TimelineTab from '../components/TimelineTab.jsx'

const tabs = [
  { id: 'overview', label: 'Overview', icon: UserRound },
  { id: 'family', label: 'Family', icon: Users },
  { id: 'documents', label: 'Documents', icon: FileText },
  { id: 'visits', label: 'Visits & Tokens', icon: Ticket },
  { id: 'timeline', label: 'Timeline', icon: History },
]

export default function PatientProfilePage() {
  const { patientId } = useParams()
  const navigate = useNavigate()
  const { data: patient, isPending, isError, error, refetch } = usePatient(patientId)
  const actions = usePatientActions()
  const [activeTab, setActiveTab] = useState('overview')

  if (isPending) return <LoadingState label="Loading patient record" />
  if (isError) return <ErrorState message={error.message} onRetry={refetch} />
  if (!patient) return <EmptyState icon={UserRound} title="Patient not found" description="The record may have been removed or is outside this branch." action={<Button variant="secondary" onClick={() => navigate('/receptionist/patients')}>Back to patients</Button>} />

  async function saveChanges(changes) {
    try {
      await actions.update.mutateAsync({ patientId: patient.id, changes })
      toast.success('Profile updated by the API.')
    } catch (saveError) {
      toast.error(saveError.message || 'The profile could not be saved.')
    }
  }

  const tabContent = {
    overview: <OverviewTab patient={patient} onSave={saveChanges} isSaving={actions.update.isPending} />,
    family: <FamilyTab patient={patient} />,
    documents: <DocumentsTab patient={patient} />,
    visits: <VisitsTokensTab patient={patient} />,
    timeline: <TimelineTab patient={patient} />,
  }

  return (
    <div className="flex flex-col gap-5">
      <Button variant="ghost" className="self-start px-0" onClick={() => navigate('/receptionist/patients')}>
        <ArrowLeft size={16} aria-hidden="true" /> Back to patients
      </Button>

      <PageHeader
        title={patient.name}
        description={`${patient.mrn} · Registered ${formatDate(patient.createdAt)}`}
        actions={(
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => navigate('/receptionist/appointments', { state: { patientId: patient.id } })}>
              <CalendarPlus size={16} aria-hidden="true" /> Book appointment
            </Button>
            <Button variant="ghost" onClick={() => { toast('Token issuance is backend-controlled. No token was created.'); navigate('/receptionist/queue', { state: { patientId: patient.id } }) }}>
              <Ticket size={16} aria-hidden="true" /> Queue & tokens
            </Button>
          </div>
        )}
      />

      <InfoBanner variant="info" title="Branch-scoped patient record">
        Access, branch scope, and allowed edits must be enforced by the configured backend.
      </InfoBanner>

      <Card>
        <CardContent className="flex flex-wrap items-center gap-x-8 gap-y-3 py-4">
          <div><p className="text-xs font-semibold uppercase tracking-wide text-muted">Gender</p><p className="mt-1 text-sm font-medium text-ink">{patient.gender}</p></div>
          <div><p className="text-xs font-semibold uppercase tracking-wide text-muted">Mobile</p><p className="mt-1 text-sm font-medium text-ink">{patient.mobile}</p></div>
          <div><p className="text-xs font-semibold uppercase tracking-wide text-muted">ABHA status</p><div className="mt-1"><StatusBadge status={patient.abhaStatus} /></div></div>
          <div><p className="text-xs font-semibold uppercase tracking-wide text-muted">Documents</p><div className="mt-1"><StatusBadge status={patient.documentsStatus} /></div></div>
        </CardContent>
      </Card>

      <div className="border-b border-border">
        <div role="tablist" aria-label="Patient profile sections" className="-mb-px flex gap-1 overflow-x-auto">
          {tabs.map((tab) => {
            const Icon = tab.icon
            const active = activeTab === tab.id
            return (
              <button
                key={tab.id}
                id={`patient-tab-${tab.id}`}
                type="button"
                role="tab"
                aria-selected={active}
                aria-controls="patient-tab-panel"
                onClick={() => setActiveTab(tab.id)}
                className={`inline-flex shrink-0 items-center gap-2 border-b-2 px-3 py-3 text-sm font-semibold transition ${active ? 'border-primary text-primary' : 'border-transparent text-muted hover:text-ink'}`}
              >
                <Icon size={16} aria-hidden="true" />{tab.label}
              </button>
            )
          })}
        </div>
      </div>
      <section id="patient-tab-panel" role="tabpanel" aria-labelledby={`patient-tab-${activeTab}`}>
        {tabContent[activeTab]}
      </section>
    </div>
  )
}
