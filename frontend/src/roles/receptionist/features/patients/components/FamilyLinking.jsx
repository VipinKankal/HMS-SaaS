import { Link2, ShieldCheck } from 'lucide-react'
import FormField from '../../../components/ui/FormField.jsx'
import InfoBanner from '../../../components/ui/InfoBanner.jsx'
import { FAMILY_RELATIONSHIPS } from '../../../constants/clinic.js'

export default function FamilyLinking({ form, patients, excludePatientId = '' }) {
  const familyPatientId = form.watch('familyPatientId') || ''
  const familyPatient = patients.find((patient) => patient.id === familyPatientId)
  const canReuseAddress = Boolean(familyPatient && form.watch('familyAuthorizationConfirmed'))

  return (
    <section className="flex flex-col gap-4 rounded-xl border border-border bg-white p-4 sm:p-5" aria-labelledby="family-heading">
      <div>
        <div className="flex items-center gap-2">
          <Link2 aria-hidden="true" className="text-primary" size={17} />
          <h3 className="text-sm font-semibold text-ink" id="family-heading">Family relationship</h3>
          <span className="text-xs text-muted">Optional</span>
        </div>
        <p className="mt-1 text-xs leading-5 text-muted">Only link records with the patient&apos;s authorization. A shared mobile number alone does not establish a family relationship.</p>
      </div>

      <FormField hint="Search by name or MRN. Only records in this branch are listed." id="family-patient" label="Link to an existing patient">
        <select
          className="h-10 rounded-lg border border-border bg-white px-3 text-sm outline-none focus:border-primary focus:ring-2 focus:ring-primary/10"
          id="family-patient"
          {...form.register('familyPatientId')}
        >
          <option value="">No family link</option>
          {patients.filter((patient) => patient.id !== excludePatientId).map((patient) => (
            <option key={patient.id} value={patient.id}>{patient.name} · {patient.mrn}</option>
          ))}
        </select>
      </FormField>

      {familyPatient ? (
        <div className="flex flex-col gap-3 rounded-lg border border-blue-100 bg-blue-50/60 p-3">
          <FormField error={form.formState.errors.familyRelation?.message} id="family-relation" label="Relationship to selected patient" required>
            <select
              aria-invalid={Boolean(form.formState.errors.familyRelation)}
              className="h-10 rounded-lg border border-border bg-white px-3 text-sm outline-none focus:border-primary focus:ring-2 focus:ring-primary/10 aria-[invalid=true]:border-danger"
              id="family-relation"
              {...form.register('familyRelation')}
            >
              <option value="">Choose relationship</option>
              {FAMILY_RELATIONSHIPS.map((relationship) => <option key={relationship} value={relationship}>{relationship}</option>)}
            </select>
          </FormField>
          <label className="flex cursor-pointer items-start gap-2 text-xs leading-5 text-slate-700">
            <input className="mt-1 accent-primary" type="checkbox" {...form.register('familyAuthorizationConfirmed')} />
            <span><ShieldCheck aria-hidden="true" className="mr-1 inline text-primary" size={14} />I confirm the patient authorized this family link.</span>
          </label>
          {form.formState.errors.familyAuthorizationConfirmed?.message ? <p className="text-xs text-danger" role="alert">{form.formState.errors.familyAuthorizationConfirmed.message}</p> : null}
          <label className={`flex cursor-pointer items-start gap-2 text-xs leading-5 ${canReuseAddress ? 'text-slate-700' : 'text-slate-400'}`}>
            <input className="mt-1 accent-primary" disabled={!canReuseAddress} type="checkbox" {...form.register('reuseFamilyAddress')} />
            Reuse the selected patient&apos;s address after authorization.
          </label>
          {!canReuseAddress ? <p className="text-[11px] text-muted">Confirm authorization first; no address is copied automatically.</p> : null}
        </div>
      ) : null}

      {!familyPatient ? (
        <div className="grid gap-3 sm:grid-cols-2">
          <FormField hint="Optional" id="address-line" label="Address">
            <input className="h-10 rounded-lg border border-border bg-white px-3 text-sm outline-none focus:border-primary focus:ring-2 focus:ring-primary/10" id="address-line" maxLength={120} {...form.register('addressLine1')} />
          </FormField>
          <FormField hint="Optional" id="city" label="City">
            <input className="h-10 rounded-lg border border-border bg-white px-3 text-sm outline-none focus:border-primary focus:ring-2 focus:ring-primary/10" id="city" maxLength={80} {...form.register('city')} />
          </FormField>
        </div>
      ) : null}

      {familyPatient && form.watch('reuseFamilyAddress') ? (
        <InfoBanner title="Address reuse selected" variant="info">The address will only be copied after the required authorization confirmation is validated.</InfoBanner>
      ) : null}
    </section>
  )
}
