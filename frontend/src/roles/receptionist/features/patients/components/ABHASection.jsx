import { useEffect, useState } from 'react'
import { BadgeCheck, ShieldCheck, TriangleAlert } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/ui/Button.jsx'
import FormField from '../../../components/ui/FormField.jsx'
import InfoBanner from '../../../components/ui/InfoBanner.jsx'
import { isAbhaNumberFormatValid } from '../schemas/patientSchema.js'
import { normalizeAbhaNumber, requestAbhaVerification } from '../services/abhaService.js'

const exceptionReasons = ['ABHA unavailable', 'Technical issue', 'Emergency workflow', 'Other']
const noop = () => {}

export default function ABHASection({ form, onVerificationStatusChange = noop }) {
  const [verification, setVerification] = useState({ status: 'idle', message: '' })
  const abhaMode = form.watch('abhaMode')
  const abhaNumber = form.watch('abhaNumber') || ''
  const exceptionReason = form.watch('abhaExceptionReason') || ''
  const abhaField = form.register('abhaNumber')

  useEffect(() => {
    setVerification({ status: 'idle', message: '' })
    onVerificationStatusChange('idle')
  }, [abhaNumber, abhaMode, onVerificationStatusChange])

  async function handleVerificationRequest() {
    const valid = await form.trigger('abhaNumber')
    if (!valid) return

    setVerification({ status: 'loading', message: '' })
    try {
      const result = await requestAbhaVerification(abhaNumber)
      const status = String(result.status || 'unverified').toLowerCase()
      setVerification({ status, message: result.message || '' })
      onVerificationStatusChange(status)
      if (status === 'verified') toast.success('ABHA verification was confirmed by the backend.')
      else toast('Format checked. No identity verification was performed in this preview.')
    } catch (error) {
      setVerification({ status: 'error', message: error.message || 'Verification could not be requested.' })
      onVerificationStatusChange('error')
    }
  }

  return (
    <section className="flex flex-col gap-4 rounded-xl border border-border bg-white p-4 sm:p-5" aria-labelledby="abha-heading">
      <div>
        <div className="flex items-center gap-2">
          <ShieldCheck aria-hidden="true" className="text-primary" size={18} />
          <h3 className="text-sm font-semibold text-ink" id="abha-heading">ABHA identity</h3>
          <span className="text-xs font-medium text-danger">Required</span>
        </div>
        <p className="mt-1 text-xs leading-5 text-muted">Enter the 14-digit ABHA number or submit an exception request. An exception never creates a patient record until an authorized backend approval is returned.</p>
      </div>

      <fieldset className="flex flex-col gap-2 sm:flex-row sm:gap-5">
        <legend className="sr-only">ABHA registration path</legend>
        <label className="inline-flex cursor-pointer items-center gap-2 text-sm text-ink">
          <input className="accent-primary" type="radio" value="number" {...form.register('abhaMode')} />
          ABHA number available
        </label>
        <label className="inline-flex cursor-pointer items-center gap-2 text-sm text-ink">
          <input className="accent-primary" type="radio" value="exception" {...form.register('abhaMode')} />
          Request an authorized exception
        </label>
      </fieldset>

      {abhaMode === 'number' ? (
        <div className="flex flex-col gap-3">
          <FormField error={form.formState.errors.abhaNumber?.message} hint="Digits only. This value is never placed in a URL or logged." id="abha-number" label="ABHA number" required>
            <div className="flex flex-col gap-2 sm:flex-row">
              <input
                aria-invalid={Boolean(form.formState.errors.abhaNumber)}
                autoComplete="off"
                className="h-10 min-w-0 flex-1 rounded-lg border border-border bg-white px-3 text-sm outline-none transition focus:border-primary focus:ring-2 focus:ring-primary/10 aria-[invalid=true]:border-danger"
                id="abha-number"
                inputMode="numeric"
                maxLength={14}
                name={abhaField.name}
                onBlur={abhaField.onBlur}
                onChange={(event) => {
                  const normalized = normalizeAbhaNumber(event.target.value)
                  event.target.value = normalized
                  abhaField.onChange(event)
                }}
                placeholder="Enter 14 digits"
                ref={abhaField.ref}
                type="password"
                value={abhaNumber}
              />
              <Button disabled={verification.status === 'loading'} onClick={handleVerificationRequest} variant="secondary">
                <BadgeCheck aria-hidden="true" size={16} />
                {verification.status === 'loading' ? 'Checking…' : 'Request verification'}
              </Button>
            </div>
          </FormField>
          {verification.status === 'verified' ? (
            <InfoBanner title="Backend verification confirmed" variant="success">The connected service confirmed this ABHA number.</InfoBanner>
          ) : verification.message ? (
            <InfoBanner title={verification.status === 'error' ? 'Verification unavailable' : 'Not verified'} variant={verification.status === 'error' ? 'error' : 'info'}>{verification.message}</InfoBanner>
          ) : isAbhaNumberFormatValid(abhaNumber) ? (
            <InfoBanner title="Format looks valid" variant="info">A valid format is not the same as identity verification. Identity verification is performed by the connected backend.</InfoBanner>
          ) : null}
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          <FormField error={form.formState.errors.abhaExceptionReason?.message} id="abha-exception-reason" label="Reason for exception" required>
            <select
              aria-invalid={Boolean(form.formState.errors.abhaExceptionReason)}
              className="h-10 rounded-lg border border-border bg-white px-3 text-sm outline-none focus:border-primary focus:ring-2 focus:ring-primary/10 aria-[invalid=true]:border-danger"
              id="abha-exception-reason"
              {...form.register('abhaExceptionReason')}
            >
              <option value="">Select a reason</option>
              {exceptionReasons.map((reason) => <option key={reason} value={reason}>{reason}</option>)}
            </select>
          </FormField>
          {exceptionReason === 'Other' ? (
            <FormField error={form.formState.errors.abhaExceptionNote?.message} hint="Avoid adding unnecessary identity details." id="abha-exception-note" label="Brief explanation" required>
              <textarea
                aria-invalid={Boolean(form.formState.errors.abhaExceptionNote)}
                className="min-h-20 rounded-lg border border-border bg-white px-3 py-2 text-sm outline-none focus:border-primary focus:ring-2 focus:ring-primary/10 aria-[invalid=true]:border-danger"
                id="abha-exception-note"
                maxLength={240}
                {...form.register('abhaExceptionNote')}
              />
            </FormField>
          ) : null}
          <InfoBanner title="Approval is not simulated" variant="warning">
            <span className="inline-flex items-start gap-2"><TriangleAlert aria-hidden="true" className="mt-0.5 shrink-0" size={15} />The request will remain pending until an authorized service approves it. No patient record or MRN is created while approval is pending.</span>
          </InfoBanner>
        </div>
      )}
    </section>
  )
}
