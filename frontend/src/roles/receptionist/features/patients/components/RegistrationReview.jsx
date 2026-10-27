import { CheckCircle2, FileText, ShieldCheck, UserRound } from 'lucide-react'
import FormField from '../../../components/ui/FormField.jsx'
import InfoBanner from '../../../components/ui/InfoBanner.jsx'
import { formatDate } from '../../../utils/date.js'

function ReviewRow({ label, value }) {
  return (
    <div className="flex flex-col gap-1 border-b border-border py-3 last:border-0 sm:flex-row sm:items-start sm:justify-between sm:gap-5">
      <dt className="text-xs font-medium text-muted">{label}</dt>
      <dd className="max-w-xl text-sm font-medium text-ink sm:text-right">{value || 'Not provided'}</dd>
    </div>
  )
}

export default function RegistrationReview({ form, patients }) {
  const values = form.getValues()
  const linkedPatient = patients.find((patient) => patient.id === values.familyPatientId)
  const address = values.reuseFamilyAddress && values.familyAuthorizationConfirmed && linkedPatient
    ? linkedPatient.address
    : { line1: values.addressLine1, city: values.city }
  const abhaSummary = values.abhaMode === 'number'
    ? `•••• •••• ${String(values.abhaNumber || '').slice(-4)} · not verified`
    : `Exception requested · ${values.abhaExceptionReason || 'Reason required'} · pending authorized review`

  return (
    <section className="flex flex-col gap-4" aria-labelledby="review-heading">
      <div className="flex items-center gap-2">
        <CheckCircle2 aria-hidden="true" className="text-primary" size={18} />
        <div>
          <h3 className="text-sm font-semibold text-ink" id="review-heading">Review before submitting</h3>
          <p className="mt-0.5 text-xs text-muted">Confirm the details and any requested family relationship.</p>
        </div>
      </div>

      <div className="rounded-xl border border-border bg-white px-4 sm:px-5">
        <dl>
          <ReviewRow label="Patient" value={`${values.name || 'Name required'} · ${values.gender || 'Gender required'}`} />
          <ReviewRow label="Date of birth" value={formatDate(values.dob)} />
          <ReviewRow label="Contact" value={`${values.mobile || 'Mobile required'}${values.email ? ` · ${values.email}` : ''}`} />
          <ReviewRow label="ABHA identity" value={abhaSummary} />
          <ReviewRow label="Family link" value={linkedPatient ? `${values.familyRelation || 'Relationship required'} of ${linkedPatient.name} · authorization ${values.familyAuthorizationConfirmed ? 'confirmed' : 'required'}` : 'No family link'} />
          <ReviewRow label="Address" value={[address?.line1, address?.city].filter(Boolean).join(', ')} />
          <ReviewRow label="Emergency contact" value={values.emergencyName ? `${values.emergencyName} · ${values.emergencyMobile || 'Mobile not provided'}` : 'Not provided'} />
          <ReviewRow label="Document types" value={values.documentSelections?.length ? values.documentSelections.join(', ') : 'None selected'} />
        </dl>
      </div>

      <InfoBanner title="Backend-controlled registration" variant="warning">
        The configured API must authorize the branch, assign the MRN, and enforce duplicate and role policies. This interface does not issue identifiers.
      </InfoBanner>

      <FormField error={form.formState.errors.confirmationAccepted?.message} id="confirmation-accepted" label="Registration confirmation" required>
        <label className="flex cursor-pointer items-start gap-2 rounded-lg border border-border bg-slate-50 p-3 text-xs leading-5 text-slate-700">
          <input
            aria-invalid={Boolean(form.formState.errors.confirmationAccepted)}
            className="mt-1 accent-primary"
            type="checkbox"
            {...form.register('confirmationAccepted')}
          />
          <span><UserRound aria-hidden="true" className="mr-1 inline text-primary" size={14} />I have reviewed these details and have the appropriate authority to submit them.</span>
        </label>
      </FormField>

      {values.documentSelections?.length ? (
        <p className="flex items-start gap-2 text-xs leading-5 text-muted">
          <FileText aria-hidden="true" className="mt-0.5 shrink-0" size={15} />
          Selected document types are metadata only. Files must be uploaded through an approved secure backend.
        </p>
      ) : null}
      {linkedPatient ? (
        <p className="flex items-start gap-2 text-xs leading-5 text-muted">
          <ShieldCheck aria-hidden="true" className="mt-0.5 shrink-0 text-primary" size={15} />
          Family link is stored only when authorization is confirmed and accepted by the data service.
        </p>
      ) : null}
    </section>
  )
}
