import { useMemo, useState } from 'react'
import { ArrowLeft, ArrowRight, Check, ClipboardCheck, UserPlus } from 'lucide-react'
import toast from 'react-hot-toast'
import { useNavigate } from 'react-router-dom'
import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import CompleteRegistration from '../components/CompleteRegistration.jsx'
import QuickRegistration from '../components/QuickRegistration.jsx'
import { patientRegistrationSchema, patientQuickStepFields, patientFamilyStepFields, patientEmergencyStepFields } from '../schemas/patientSchema.js'
import { useActiveGenders, usePatientActions, usePatients } from '../hooks/usePatients.js'
import { findPatientMatches } from '../utils/patientUtils.js'

const defaultValues = {
  name: '',
  dob: '',
  genderId: '',
  mobile: '',
  email: '',
  abhaMode: 'number',
  abhaNumber: '',
  abhaExceptionReason: '',
  abhaExceptionNote: '',
  duplicateReviewAcknowledged: false,
  familyPatientId: '',
  familyRelation: '',
  familyAuthorizationConfirmed: false,
  reuseFamilyAddress: false,
  addressLine1: '',
  city: '',
  emergencyName: '',
  emergencyMobile: '',
  documentSelections: [],
  confirmationAccepted: false,
}

const stepLabels = {
  quick: ['Patient details', 'Review & confirm'],
  complete: ['Patient details', 'Family & address', 'Emergency & documents', 'Review & confirm'],
}

export default function RegistrationPage() {
  const navigate = useNavigate()
  const patientsQuery = usePatients()
  const gendersQuery = useActiveGenders()
  const actions = usePatientActions()
  const form = useForm({
    defaultValues,
    resolver: zodResolver(patientRegistrationSchema),
    mode: 'onBlur',
  })
  const [mode, setMode] = useState('quick')
  const [step, setStep] = useState(1)
  const [verificationStatus, setVerificationStatus] = useState('idle')
  const [exceptionResult, setExceptionResult] = useState(null)
  const [createdPatient, setCreatedPatient] = useState(null)
  const patients = patientsQuery.data || []
  const genders = gendersQuery.data || []
  const values = form.watch()
  const matches = useMemo(
    () => findPatientMatches(patients, { name: values.name, dob: values.dob, mobile: values.mobile }),
    [patients, values.name, values.dob, values.mobile],
  )
  const currentSteps = stepLabels[mode]

  if (patientsQuery.isPending || gendersQuery.isPending) return <LoadingState label="Preparing registration" />
  if (patientsQuery.isError) return <ErrorState message={patientsQuery.error.message} onRetry={() => patientsQuery.refetch()} />
  if (gendersQuery.isError) return <ErrorState message={gendersQuery.error.message} onRetry={() => gendersQuery.refetch()} />

  const isFinalStep = step === currentSteps.length
  const isSubmitting = actions.create.isPending || actions.requestAbhaException.isPending || actions.checkAbhaException?.isPending

  function changeMode(nextMode) {
    setMode(nextMode)
    setStep(1)
    setExceptionResult(null)
    setCreatedPatient(null)
  }

  async function continueStep() {
    const fields = mode === 'quick'
      ? patientQuickStepFields
      : step === 1
        ? patientQuickStepFields
        : step === 2
          ? patientFamilyStepFields
          : step === 3
            ? patientEmergencyStepFields
            : ['confirmationAccepted']
    const isValid = await form.trigger(fields)
    if (!isValid) return

    if (step === 1 && matches.exact.length) {
      toast.error('A matching patient already exists. Open that record instead of creating a duplicate.')
      return
    }
    if (step === 1 && matches.possible.length && !form.getValues('duplicateReviewAcknowledged')) {
      toast.error('Review the possible match and confirm it is a different patient before continuing.')
      return
    }

    if (step < currentSteps.length) setStep((currentStep) => currentStep + 1)
  }

  function buildPayload(currentValues) {
    const familyPatient = patients.find((patient) => patient.id === currentValues.familyPatientId)
    const address = currentValues.reuseFamilyAddress && currentValues.familyAuthorizationConfirmed && familyPatient
      ? familyPatient.address
      : { line1: currentValues.addressLine1 || '', city: currentValues.city || '' }

    return {
      ...currentValues,
      address,
      familyAuthorizationConfirmed: Boolean(currentValues.familyAuthorizationConfirmed),
    }
  }

  async function handleExceptionRequest(currentValues) {
    const result = await actions.requestAbhaException.mutateAsync({
      reason: currentValues.abhaExceptionReason,
      note: currentValues.abhaExceptionNote || '',
    })
    setExceptionResult(result)
    if (String(result.status || '').toLowerCase() === 'approved') {
      await createPatientRecord({ ...currentValues, abhaExceptionRequestId: result.requestId })
      return
    }
    toast('Exception request submitted for authorized review. No patient record or MRN was created.')
  }

  async function createPatientRecord(currentValues) {
    const patient = await actions.create.mutateAsync(buildPayload(currentValues))
    if (!patient?.id) throw new Error('The patient service did not return a patient identifier.')
    setCreatedPatient(patient)
    toast.success('Patient record created by the configured API.')
    navigate(`/receptionist/patients/${encodeURIComponent(patient.id)}`)
  }

  async function submitRegistration(event) {
    event.preventDefault()
    const isValid = await form.trigger()
    if (!isValid) return

    try {
      const currentValues = form.getValues()
      const latestMatches = findPatientMatches(patients, currentValues)
      if (latestMatches.exact.length) {
        toast.error('A matching patient already exists. Open that record instead of creating a duplicate.')
        return
      }
      if (latestMatches.possible.length && !currentValues.duplicateReviewAcknowledged) {
        toast.error('Review the possible match and confirm it is a different patient before creating a new record.')
        return
      }

      if (currentValues.abhaMode === 'exception') {
        await handleExceptionRequest(currentValues)
        return
      }

      await createPatientRecord(currentValues)
    } catch (error) {
      toast.error(error.message || 'The patient record could not be created.')
    }
  }

  async function checkExceptionStatus() {
    if (!exceptionResult?.requestId || !actions.checkAbhaException) return
    const result = await actions.checkAbhaException.mutateAsync(exceptionResult.requestId)
    setExceptionResult(result)
    if (String(result.status || '').toLowerCase() === 'approved') {
      await createPatientRecord({ ...form.getValues(), abhaExceptionRequestId: result.requestId })
    } else {
      toast('Exception status has not been approved. No patient record was created.')
    }
  }

  if (createdPatient) {
    return (
      <EmptyState
        icon={Check}
        title="Patient registration complete"
        description={`Patient record ${createdPatient.mrn} created.`}
        action={<Button onClick={() => navigate(`/receptionist/patients/${encodeURIComponent(createdPatient.id)}`)}>Open patient profile</Button>}
      />
    )
  }

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        actions={<Button onClick={() => navigate('/receptionist/patients')} variant="secondary"><ArrowLeft aria-hidden="true" size={16} />Back to patients</Button>}
        description="Use quick registration for the minimum required fields or complete registration to capture authorized family and contact details."
        eyebrow="Patient management"
        title="New patient registration"
      />

      <div className="flex flex-col gap-5 xl:flex-row xl:items-start">
        <div className="flex min-w-0 flex-1 flex-col gap-4">
          <Card>
            <CardHeader className="gap-4">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <CardTitle>Registration workflow</CardTitle>
                  <p className="mt-1 text-sm leading-5 text-muted">Patient identifiers are generated by the configured service in API mode.</p>
                </div>
                <div className="flex rounded-lg border border-border bg-slate-50 p-1" aria-label="Registration type">
                  <Button onClick={() => changeMode('quick')} size="sm" variant={mode === 'quick' ? 'primary' : 'ghost'}>Quick</Button>
                  <Button onClick={() => changeMode('complete')} size="sm" variant={mode === 'complete' ? 'primary' : 'ghost'}>Complete</Button>
                </div>
              </div>

              <ol aria-label="Registration progress" className="grid gap-2 sm:grid-cols-2 xl:grid-cols-4">
                {currentSteps.map((label, index) => {
                  const stepNumber = index + 1
                  const isCurrent = stepNumber === step
                  const isComplete = stepNumber < step
                  return (
                    <li aria-current={isCurrent ? 'step' : undefined} className={`flex items-center gap-2 rounded-lg border px-3 py-2 text-xs ${isCurrent ? 'border-blue-200 bg-blue-50 text-primary' : isComplete ? 'border-green-200 bg-green-50 text-green-800' : 'border-border bg-white text-muted'}`} key={label}>
                      <span className={`inline-flex size-6 shrink-0 items-center justify-center rounded-full text-[11px] font-semibold ${isCurrent ? 'bg-primary text-white' : isComplete ? 'bg-green-700 text-white' : 'bg-slate-100 text-muted'}`}>{isComplete ? <Check aria-hidden="true" size={13} /> : stepNumber}</span>
                      <span className="font-medium">{label}</span>
                    </li>
                  )
                })}
              </ol>
            </CardHeader>
            <CardContent>
              <form className="flex flex-col gap-5" noValidate onSubmit={submitRegistration}>
                {mode === 'quick'
                  ? <QuickRegistration form={form} genders={genders} matches={matches} onVerificationStatusChange={setVerificationStatus} patients={patients} step={step} />
                  : <CompleteRegistration form={form} genders={genders} matches={matches} onVerificationStatusChange={setVerificationStatus} patients={patients} step={step} />}

                {exceptionResult ? (
                  <InfoBanner
                    title={`Exception status: ${exceptionResult.status || 'Pending authorized review'}`}
                    variant={String(exceptionResult.status || '').toLowerCase() === 'approved' ? 'success' : 'warning'}
                  >
                    <div className="flex flex-col gap-3">
                      <p>{exceptionResult.message || 'This request does not create a patient record until the authorized service returns an approved status.'}</p>
                      {exceptionResult.requestId ? <p className="text-xs">Request reference: {exceptionResult.requestId}</p> : null}
                      {String(exceptionResult.status || '').toLowerCase() !== 'approved' ? (
                        <Button disabled={actions.checkAbhaException?.isPending} onClick={checkExceptionStatus} size="sm" variant="secondary">
                          {actions.checkAbhaException?.isPending ? 'Checking status…' : 'Refresh approval status'}
                        </Button>
                      ) : null}
                    </div>
                  </InfoBanner>
                ) : null}

                <div className="flex flex-col-reverse justify-between gap-2 border-t border-border pt-4 sm:flex-row">
                  <Button disabled={step === 1 || isSubmitting} onClick={() => setStep((currentStep) => Math.max(1, currentStep - 1))} variant="secondary">
                    <ArrowLeft aria-hidden="true" size={15} />Previous
                  </Button>
                  {isFinalStep ? (
                    <Button disabled={isSubmitting} type="submit">
                      <ClipboardCheck aria-hidden="true" size={16} />
                      {isSubmitting ? 'Submitting…' : mode === 'quick' ? 'Submit quick registration' : 'Submit complete registration'}
                    </Button>
                  ) : (
                    <Button disabled={isSubmitting} onClick={continueStep} type="button">
                      Continue<ArrowRight aria-hidden="true" size={15} />
                    </Button>
                  )}
                </div>
              </form>
            </CardContent>
          </Card>
        </div>

        <aside className="flex w-full flex-col gap-3 xl:w-[300px]" aria-label="Registration guidance">
          <InfoBanner title="Duplicate check" variant="info">Name, date of birth, and mobile are compared together. A shared mobile alone is not a duplicate.</InfoBanner>
          <InfoBanner title="ABHA exception policy" variant="warning">A pending exception is not approval. The patient record remains uncreated until an authorized backend status is returned.</InfoBanner>
          <InfoBanner title="Privacy" variant="info">ABHA digits are masked in review and never appear in URLs or application logs. Demo document choices store metadata only.</InfoBanner>
        </aside>
      </div>
    </div>
  )
}
