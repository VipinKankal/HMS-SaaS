import { CalendarPlus, MapPin, Phone, UserRound, Users } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import StatusBadge from '../../../components/common/StatusBadge.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import Modal from '../../../components/ui/Modal.jsx'
import { formatDate } from '../../../utils/date.js'

export default function PatientQuickPreview({ patient, onClose }) {
  const navigate = useNavigate()
  const closeAndNavigate = (path, state) => {
    onClose()
    navigate(path, state ? { state } : undefined)
  }

  return (
    <Modal
      description="Quick patient record preview"
      onClose={onClose}
      open={Boolean(patient)}
      size="drawer"
      title={patient?.name || 'Patient preview'}
    >
      {patient ? (
        <div className="flex flex-col gap-5">
          <div className="flex items-start gap-3 rounded-xl bg-slate-50 p-4">
            <span className="inline-flex size-11 shrink-0 items-center justify-center rounded-xl bg-blue-100 text-primary">
              <UserRound aria-hidden="true" size={20} />
            </span>
            <div className="min-w-0">
              <p className="font-mono text-xs text-muted">{patient.mrn}</p>
              <p className="mt-1 text-sm text-slate-700">{patient.gender} · DOB {formatDate(patient.dob)}</p>
              <div className="mt-2"><StatusBadge status={patient.status} /></div>
            </div>
          </div>

          <dl className="grid gap-4 text-sm">
            <div className="flex items-start gap-3">
              <Phone aria-hidden="true" className="mt-0.5 text-muted" size={16} />
              <div><dt className="text-xs text-muted">Mobile</dt><dd className="mt-0.5 font-medium text-ink">{patient.mobile}</dd></div>
            </div>
            <div className="flex items-start gap-3">
              <MapPin aria-hidden="true" className="mt-0.5 text-muted" size={16} />
              <div><dt className="text-xs text-muted">Address</dt><dd className="mt-0.5 font-medium text-ink">{[patient.address?.line1, patient.address?.city].filter(Boolean).join(', ') || 'Not provided'}</dd></div>
            </div>
            <div className="flex items-start gap-3">
              <Users aria-hidden="true" className="mt-0.5 text-muted" size={16} />
              <div><dt className="text-xs text-muted">Family group</dt><dd className="mt-0.5 font-medium text-ink">{patient.familyRelation || 'Not linked'}</dd></div>
            </div>
          </dl>

          <div className="flex flex-col gap-2 border-t border-border pt-4">
            <Button onClick={() => closeAndNavigate(`/receptionist/patients/${encodeURIComponent(patient.id)}`)} variant="secondary">
              Open full profile
            </Button>
            <Button onClick={() => closeAndNavigate('/receptionist/appointments', { patientId: patient.id })}>
              <CalendarPlus aria-hidden="true" size={16} />
              Book appointment
            </Button>
            <Button onClick={() => closeAndNavigate('/receptionist/queue', { patientId: patient.id })} variant="soft">
              View queue and tokens
            </Button>
            <p className="text-center text-[11px] leading-4 text-muted">A token is never created from this preview; the queue service controls token issuance.</p>
          </div>
        </div>
      ) : null}
    </Modal>
  )
}
