import DuplicateWarning from './DuplicateWarning.jsx'
import RegistrationDemographics from './RegistrationDemographics.jsx'
import RegistrationReview from './RegistrationReview.jsx'
import ABHASection from './ABHASection.jsx'

export default function QuickRegistration({ step, form, patients, matches, genders, onVerificationStatusChange }) {
  if (step === 1) {
    return (
      <div className="flex flex-col gap-4">
        <RegistrationDemographics form={form} genders={genders} />
        <ABHASection form={form} onVerificationStatusChange={onVerificationStatusChange} />
        <DuplicateWarning matches={matches} register={form.register} />
      </div>
    )
  }

  return <RegistrationReview form={form} patients={patients} />
}
