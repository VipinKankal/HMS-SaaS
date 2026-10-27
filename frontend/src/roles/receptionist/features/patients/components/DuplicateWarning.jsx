import { useNavigate } from 'react-router-dom'
import { Button } from '../../../components/ui/Button.jsx'
import InfoBanner from '../../../components/ui/InfoBanner.jsx'
import { formatDate } from '../../../utils/date.js'

export default function DuplicateWarning({ matches, register }) {
  const navigate = useNavigate()
  if (!matches.exact.length && !matches.possible.length && !matches.sharedMobile.length) return null

  return (
    <div className="flex flex-col gap-3">
      {matches.exact.length ? (
        <InfoBanner title="A likely duplicate was found" variant="error">
          <p className="mb-3">A record matches the patient&apos;s name, date of birth, and mobile number. Open the existing profile; a duplicate registration is blocked.</p>
          <div className="flex flex-col gap-2">
            {matches.exact.map((patient) => (
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-red-200 bg-white/70 p-3" key={patient.id}>
                <div>
                  <p className="font-semibold">{patient.name} <span className="font-normal">· {patient.mrn}</span></p>
                  <p className="mt-0.5 text-xs">DOB {formatDate(patient.dob)} · {patient.mobile}</p>
                </div>
                <Button onClick={() => navigate(`/receptionist/patients/${encodeURIComponent(patient.id)}`)} size="sm" variant="secondary">Open record</Button>
              </div>
            ))}
          </div>
        </InfoBanner>
      ) : null}

      {matches.possible.length ? (
        <InfoBanner title="Review possible matches before continuing" variant="warning">
          <p className="mb-3">The name and one additional identifier match. Check the existing records before confirming this is a different patient.</p>
          <div className="flex flex-col gap-2">
            {matches.possible.map((patient) => (
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-amber-200 bg-white/70 p-3" key={patient.id}>
                <div>
                  <p className="font-semibold">{patient.name} <span className="font-normal">· {patient.mrn}</span></p>
                  <p className="mt-0.5 text-xs">DOB {formatDate(patient.dob)} · mobile ending {patient.mobile.slice(-4)}</p>
                </div>
                <Button onClick={() => navigate(`/receptionist/patients/${encodeURIComponent(patient.id)}`)} size="sm" variant="secondary">Review profile</Button>
              </div>
            ))}
          </div>
          <label className="mt-3 flex cursor-pointer items-start gap-2 text-xs font-medium">
            <input className="mt-0.5 accent-primary" type="checkbox" {...register('duplicateReviewAcknowledged')} />
            I reviewed the possible match and confirm this is not the same patient.
          </label>
        </InfoBanner>
      ) : null}

      {matches.sharedMobile.length ? (
        <InfoBanner title="Shared mobile number" variant="info">
          <p>This mobile number is used by another patient. A shared mobile by itself is not treated as a duplicate.</p>
          <ul className="mt-2 flex flex-wrap gap-x-3 gap-y-1 text-xs">
            {matches.sharedMobile.map((patient) => <li key={patient.id}>{patient.name} · {patient.mrn}</li>)}
          </ul>
        </InfoBanner>
      ) : null}
    </div>
  )
}
