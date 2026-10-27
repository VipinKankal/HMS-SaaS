import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { FormField } from '../../../components/ui/FormField.jsx'
import { patientEditSchema } from '../schemas/patientSchema.js'

const inputClass = 'w-full rounded-lg border border-border bg-white px-3 py-2.5 text-sm text-ink outline-none transition placeholder:text-slate-400 focus:border-primary focus:ring-4 focus:ring-primary/10'

export default function OverviewTab({ patient, onSave, isSaving }) {
  const form = useForm({
    resolver: zodResolver(patientEditSchema),
    defaultValues: {
      name: patient.name || '',
      mobile: patient.mobile || '',
      email: patient.email || '',
      addressLine1: patient.address?.line1 || '',
      city: patient.address?.city || '',
      emergencyName: patient.emergencyContact?.name || '',
      emergencyMobile: patient.emergencyContact?.mobile || '',
    },
  })

  const submit = form.handleSubmit((values) => onSave({
    name: values.name,
    mobile: values.mobile,
    email: values.email,
    address: {
      ...patient.address,
      line1: values.addressLine1,
      city: values.city,
    },
    emergencyContact: {
      name: values.emergencyName,
      mobile: values.emergencyMobile,
    },
  }))

  return (
    <form onSubmit={submit} className="flex flex-col gap-5">
      <Card>
        <CardHeader>
          <CardTitle>Patient details</CardTitle>
          <p className="text-sm text-muted">Only fields permitted for this role can be saved by the configured backend.</p>
        </CardHeader>
        <CardContent className="grid gap-4 md:grid-cols-2">
          <FormField id="profile-name" label="Full name" error={form.formState.errors.name?.message} required>
            <input id="profile-name" autoComplete="name" maxLength={100} className={inputClass} {...form.register('name')} aria-invalid={Boolean(form.formState.errors.name)} />
          </FormField>
          <FormField id="profile-mobile" label="Mobile number" error={form.formState.errors.mobile?.message} required>
            <input id="profile-mobile" inputMode="numeric" autoComplete="tel-national" maxLength={10} className={inputClass} {...form.register('mobile')} aria-invalid={Boolean(form.formState.errors.mobile)} />
          </FormField>
          <FormField id="profile-email" label="Email address" error={form.formState.errors.email?.message}>
            <input id="profile-email" type="email" autoComplete="email" className={inputClass} {...form.register('email')} aria-invalid={Boolean(form.formState.errors.email)} />
          </FormField>
          <FormField id="profile-mrn" label="MRN / UHID">
            <input id="profile-mrn" value={patient.mrn} readOnly className={`${inputClass} bg-slate-50 text-muted`} />
          </FormField>
          <FormField id="profile-address" label="Address">
            <input id="profile-address" autoComplete="street-address" maxLength={160} className={inputClass} {...form.register('addressLine1')} />
          </FormField>
          <FormField id="profile-city" label="City">
            <input id="profile-city" autoComplete="address-level2" maxLength={80} className={inputClass} {...form.register('city')} />
          </FormField>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Emergency contact</CardTitle>
          <p className="text-sm text-muted">Optional contact details. Changes are subject to server-side role checks.</p>
        </CardHeader>
        <CardContent className="grid gap-4 md:grid-cols-2">
          <FormField id="profile-emergency-name" label="Contact name">
            <input id="profile-emergency-name" autoComplete="off" maxLength={100} className={inputClass} {...form.register('emergencyName')} />
          </FormField>
          <FormField id="profile-emergency-mobile" label="Contact mobile" error={form.formState.errors.emergencyMobile?.message}>
            <input id="profile-emergency-mobile" inputMode="numeric" autoComplete="off" maxLength={10} className={inputClass} {...form.register('emergencyMobile')} aria-invalid={Boolean(form.formState.errors.emergencyMobile)} />
          </FormField>
        </CardContent>
      </Card>

      <div className="flex justify-end">
        <Button type="submit" disabled={isSaving || !form.formState.isDirty}>
          {isSaving ? 'Saving…' : 'Save profile'}
        </Button>
      </div>
    </form>
  )
}
