import DuplicateWarning from './DuplicateWarning.jsx'
import RegistrationDemographics from './RegistrationDemographics.jsx'
import RegistrationReview from './RegistrationReview.jsx'
import ABHASection from './ABHASection.jsx'
import DocumentSelection from './DocumentSelection.jsx'
import FamilyLinking from './FamilyLinking.jsx'
import FormField from '../../../components/ui/FormField.jsx'

const controlClass = 'h-10 rounded-lg border border-border bg-white px-3 text-sm text-ink outline-none transition focus:border-primary focus:ring-2 focus:ring-primary/10 aria-[invalid=true]:border-danger'

export default function CompleteRegistration({ step, form, patients, matches, genders, onVerificationStatusChange }) {
  if (step === 1) {
    return (
      <div className="flex flex-col gap-4">
        <RegistrationDemographics form={form} genders={genders} />
        <ABHASection form={form} onVerificationStatusChange={onVerificationStatusChange} />
        <DuplicateWarning matches={matches} register={form.register} />
      </div>
    )
  }

  if (step === 2) {
    return (
      <div className="flex flex-col gap-4">
        <FamilyLinking form={form} patients={patients} />
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField error={form.formState.errors.addressLine1?.message} hint="Optional when using an authorized family address." id="complete-address" label="Address line">
            <input aria-invalid={Boolean(form.formState.errors.addressLine1)} className={controlClass} id="complete-address" maxLength={120} {...form.register('addressLine1')} />
          </FormField>
          <FormField error={form.formState.errors.city?.message} id="complete-city" label="City">
            <input aria-invalid={Boolean(form.formState.errors.city)} className={controlClass} id="complete-city" maxLength={80} {...form.register('city')} />
          </FormField>
        </div>
      </div>
    )
  }

  if (step === 3) {
    return (
      <div className="flex flex-col gap-4">
        <section className="flex flex-col gap-4 rounded-xl border border-border bg-white p-4 sm:p-5" aria-labelledby="emergency-heading">
          <div>
            <h3 className="text-sm font-semibold text-ink" id="emergency-heading">Emergency contact</h3>
            <p className="mt-1 text-xs leading-5 text-muted">Optional. Confirm the patient is comfortable sharing this contact.</p>
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <FormField error={form.formState.errors.emergencyName?.message} id="emergency-name" label="Contact name">
              <input aria-invalid={Boolean(form.formState.errors.emergencyName)} autoComplete="off" className={controlClass} id="emergency-name" maxLength={100} {...form.register('emergencyName')} />
            </FormField>
            <FormField error={form.formState.errors.emergencyMobile?.message} hint="10 digits when provided." id="emergency-mobile" label="Contact mobile">
              <input aria-invalid={Boolean(form.formState.errors.emergencyMobile)} className={controlClass} id="emergency-mobile" inputMode="numeric" maxLength={10} type="tel" {...form.register('emergencyMobile')} />
            </FormField>
          </div>
        </section>
        <DocumentSelection form={form} />
      </div>
    )
  }

  return <RegistrationReview form={form} patients={patients} />
}
