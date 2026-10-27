import FormField from '../../../components/ui/FormField.jsx'

const controlClass = 'h-10 rounded-lg border border-border bg-white px-3 text-sm text-ink outline-none transition placeholder:text-slate-400 focus:border-primary focus:ring-2 focus:ring-primary/10 aria-[invalid=true]:border-danger'

export default function RegistrationDemographics({ form, genders }) {
  const errors = form.formState.errors

  return (
    <section className="flex flex-col gap-4 rounded-xl border border-border bg-white p-4 sm:p-5" aria-labelledby="demographics-heading">
      <div>
        <h3 className="text-sm font-semibold text-ink" id="demographics-heading">Patient demographics</h3>
        <p className="mt-1 text-xs leading-5 text-muted">Capture only the information required for registration. Patient identifiers are branch-scoped.</p>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField error={errors.name?.message} id="patient-name" label="Full name" required>
          <input
            aria-invalid={Boolean(errors.name)}
            autoComplete="name"
            className={controlClass}
            id="patient-name"
            maxLength={100}
            placeholder="Enter full name"
            {...form.register('name')}
          />
        </FormField>
        <FormField error={errors.dob?.message} id="patient-dob" label="Date of birth" required>
          <input
            aria-invalid={Boolean(errors.dob)}
            className={controlClass}
            id="patient-dob"
            max={new Date().toISOString().slice(0, 10)}
            type="date"
            {...form.register('dob')}
          />
        </FormField>
        <FormField error={errors.gender?.message} id="patient-gender" label="Gender" required>
          <select aria-invalid={Boolean(errors.gender)} className={controlClass} id="patient-gender" {...form.register('genderId')}>
            <option value="">Select gender</option>
            {genders.map((gender) => <option key={gender.id} value={gender.id}>{gender.name}</option>)}
          </select>
        </FormField>
        <FormField error={errors.mobile?.message} hint="Use a 10-digit Indian mobile number." id="patient-mobile" label="Mobile number" required>
          <input
            aria-invalid={Boolean(errors.mobile)}
            autoComplete="tel-national"
            className={controlClass}
            id="patient-mobile"
            inputMode="numeric"
            maxLength={10}
            placeholder="10-digit mobile"
            type="tel"
            {...form.register('mobile')}
          />
        </FormField>
        <FormField error={errors.email?.message} hint="Optional" id="patient-email" label="Email address">
          <input
            aria-invalid={Boolean(errors.email)}
            autoComplete="email"
            className={controlClass}
            id="patient-email"
            maxLength={160}
            placeholder="name@example.com"
            type="email"
            {...form.register('email')}
          />
        </FormField>
      </div>
    </section>
  )
}
