import { useMemo, useState, useEffect } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { CalendarPlus, Clock3, Search } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { FormField } from '../../../components/ui/FormField.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { getTodayISO } from '../../../utils/date.js'
import { appointmentSchema } from '../schemas/appointmentSchema.js'
import { useAppointmentActions } from '../hooks/useAppointments.js'

const inputClass = 'w-full rounded-lg border border-border bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-primary focus:ring-4 focus:ring-primary/10'

export default function BookingForm({ patients, appointments = [], doctors = [], initialPatientId = '', initialDoctorId = '', onCancel, onCreated }) {
  const initialPatient = patients.find((patient) => patient.id === initialPatientId)
  const [patientSearch, setPatientSearch] = useState(initialPatient?.name || '')
  const [patientListOpen, setPatientListOpen] = useState(false)
  const [departmentId, setDepartmentId] = useState('')
  const [slotDurationMinutes, setSlotDurationMinutes] = useState(15)
  const [slotLoading, setSlotLoading] = useState(false)
  const [slots, setSlots] = useState([])
  const [consultationFee, setConsultationFee] = useState(null)
  const actions = useAppointmentActions()
  const form = useForm({
    resolver: zodResolver(appointmentSchema),
    defaultValues: {
      patientId: initialPatientId,
      doctorId: initialDoctorId,
      date: getTodayISO(),
      time: '',
      appointmentType: '',
      reason: '',
    },
  })
  const selectedPatientId = form.watch('patientId')
  const selectedDoctorId = form.watch('doctorId')
  const selectedDate = form.watch('date')
  const selectedTime = form.watch('time')
  const appointmentType = form.watch('appointmentType')
  const selectedPatient = patients.find((patient) => patient.id === selectedPatientId)
  const selectedDoctor = doctors.find((doctor) => doctor.id === selectedDoctorId) || null
  const patientOptions = useMemo(() => {
    const query = patientSearch.trim().toLowerCase()
    if (!query) return patients.slice(0, 5)
    return patients.filter((patient) => `${patient.name} ${patient.mrn}`.toLowerCase().includes(query)).slice(0, 6)
  }, [patientSearch, patients])

  const appointmentTypes = actions.appointmentTypes.data ?? []
  const typeByName = useMemo(() => new Map(appointmentTypes.map((type) => [type.name, type])), [appointmentTypes])
  const selectedType = typeByName.get(appointmentType)

  useEffect(() => {
    if (!selectedDoctorId) {
      setDepartmentId('')
      setSlotDurationMinutes(15)
      return
    }
    let cancelled = false
    ;(async () => {
      setSlotLoading(true)
      try {
        const schedules = await fetchDoctorSchedules(selectedDoctorId)
        const schedule = schedules[0]
        if (!cancelled) {
          setDepartmentId(String(schedule?.departmentId || ''))
          setSlotDurationMinutes(Number(schedule?.slotDurationMinutes || 15))
        }
      } catch {
        if (!cancelled) setDepartmentId('')
      } finally {
        if (!cancelled) setSlotLoading(false)
      }
    })()
    return () => { cancelled = true }
  }, [selectedDoctorId])

  async function fetchDoctorSchedules(doctorId) {
    const { getDoctorSchedules } = await import('../../doctor-schedule/services/doctorService.js')
    return getDoctorSchedules(doctorId)
  }

  async function loadSlots() {
    if (!departmentId || !selectedDate || !selectedDoctorId || !selectedType) return
    setSlotLoading(true)
    setSlots([])
    try {
      const data = await actions.availableSlots.mutateAsync({
        doctorId: selectedDoctorId,
        departmentId,
        date: selectedDate,
        durationMinutes: Number(selectedType.durationMinutes || slotDurationMinutes),
      })
      setSlots(data || [])
    } catch (error) {
      toast.error(error.message || 'Unable to load available slots.')
    } finally {
      setSlotLoading(false)
    }
  }

  async function loadConsultationFee() {
    if (!selectedDoctorId || !selectedType || !selectedDate) return
    const start = new Date(`${selectedDate}T${form.watch('time') || '09:00'}:00Z`)
    try {
      const data = await actions.consultationFee.mutateAsync({
        doctorId: selectedDoctorId,
        appointmentTypeId: selectedType.id,
        scheduledAt: start.toISOString(),
      })
      setConsultationFee(data)
    } catch {
      setConsultationFee(null)
    }
  }

  useEffect(() => {
    if (selectedType && selectedDoctorId && selectedDate && selectedTime) {
      loadConsultationFee()
    }
  }, [selectedType, selectedDoctorId, selectedDate, selectedTime])

  async function choosePatient(patient) {
    form.setValue('patientId', patient.id, { shouldValidate: true, shouldDirty: true })
    setPatientSearch(patient.name)
    setPatientListOpen(false)
  }

  async function submit(values) {
    if (selectedDoctor?.status === 'On leave') {
      toast.error('This doctor is not accepting appointments.')
      return
    }
    if (!departmentId) {
      toast.error('Unable to determine the department for the selected doctor.')
      return
    }
    const type = typeByName.get(values.appointmentType)
    if (!type) {
      toast.error('Select a valid appointment type.')
      return
    }
    const start = new Date(`${values.date}T${values.time}:00Z`)
    const end = new Date(start.getTime() + (type.durationMinutes || 15) * 60 * 1000)
    try {
      const appointment = await actions.create.mutateAsync({
        patientId: values.patientId,
        doctorId: values.doctorId,
        departmentId,
        appointmentTypeId: type.id,
        scheduledStartAt: start.toISOString(),
        scheduledEndAt: end.toISOString(),
        reason: values.reason || '',
        notes: '',
      })
      toast.success('Appointment created by the configured API.')
      onCreated?.(appointment)
    } catch (error) {
      toast.error(error.message || 'The appointment could not be created.')
    }
  }

  if (actions.appointmentTypes.isPending) {
    return <div className="flex items-center justify-center py-10">Loading appointment types…</div>
  }
  if (actions.appointmentTypes.isError) {
    return <div className="py-10 text-center text-sm text-danger">{actions.appointmentTypes.error.message}</div>
  }

  return (
    <Card>
      <CardHeader className="flex-row items-start justify-between gap-4">
        <div>
          <CardTitle>New appointment</CardTitle>
          <p className="mt-1 text-sm text-muted">Appointment slots and fees are rechecked by the backend before booking.</p>
        </div>
        {onCancel && <Button variant="ghost" size="sm" onClick={onCancel} aria-label="Close booking form">Close</Button>}
      </CardHeader>
      <CardContent>
        <InfoBanner variant="info" title="Backend-controlled booking">
          The backend must validate eligibility, availability, fees, branch scope, and any required authorization before a booking is created.
        </InfoBanner>

        <form onSubmit={form.handleSubmit(submit)} className="mt-5 flex flex-col gap-5">
          <div className="grid gap-4 md:grid-cols-2">
            <div className="relative">
              <FormField id="booking-patient-search" label="Search patient" error={form.formState.errors.patientId?.message} required>
                <div className="relative">
                  <Search size={16} aria-hidden="true" className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted" />
                  <input id="booking-patient-search" value={patientSearch} onChange={(event) => { setPatientSearch(event.target.value); setPatientListOpen(true); form.setValue('patientId', '', { shouldValidate: true }) }} onFocus={() => setPatientListOpen(true)} className={`${inputClass} pl-9`} placeholder="Name or MRN" autoComplete="off" role="combobox" aria-expanded={patientListOpen} aria-controls="booking-patient-results" />
                </div>
              </FormField>
              {patientListOpen && patientOptions.length > 0 && (
                <ul id="booking-patient-results" role="listbox" className="absolute z-20 mt-1 max-h-52 w-full overflow-auto rounded-xl border border-border bg-white p-1 shadow-lg">
                  {patientOptions.map((patient) => (
                    <li key={patient.id} role="option" aria-selected={patient.id === selectedPatientId}>
                      <button type="button" className="flex w-full flex-col items-start rounded-lg px-3 py-2 text-left hover:bg-slate-50" onClick={() => choosePatient(patient)}>
                        <span className="text-sm font-semibold text-ink">{patient.name}</span><span className="text-xs text-muted">{patient.mrn}</span>
                      </button>
                    </li>
                  ))}
                </ul>
              )}
              {selectedPatient && !patientListOpen && <p className="mt-1 text-xs text-muted">Selected: {selectedPatient.name} · {selectedPatient.mrn}</p>}
            </div>

            <FormField id="booking-doctor" label="Doctor" error={form.formState.errors.doctorId?.message} required>
              <select id="booking-doctor" className={inputClass} {...form.register('doctorId')}>
                <option value="">Select a doctor</option>
                {doctors.map((doctor) => <option key={doctor.id} value={doctor.id} disabled={doctor.status === 'On leave'}>{doctor.name} · {doctor.department} · {doctor.status}</option>)}
              </select>
            </FormField>
            <FormField id="booking-date" label="Appointment date" error={form.formState.errors.date?.message} required>
              <input id="booking-date" type="date" min={getTodayISO()} className={inputClass} {...form.register('date')} />
            </FormField>
            <FormField id="booking-type" label="Appointment type" error={form.formState.errors.appointmentType?.message} required>
              <select id="booking-type" className={inputClass} {...form.register('appointmentType')}>
                <option value="">Select an appointment type</option>
                {appointmentTypes.map((type) => <option key={type.id} value={type.name}>{type.name}</option>)}
              </select>
            </FormField>
          </div>

          <div>
            <div className="mb-2 flex items-center justify-between gap-3">
              <div><p className="text-sm font-semibold text-ink">Available time slots</p><p className="text-xs text-muted">Select an open slot.</p></div>
              {selectedType && <span className="text-sm font-semibold text-ink">Slot duration: {selectedType.durationMinutes} min</span>}
            </div>
            <div className="flex flex-wrap gap-2">
              <Button disabled={slotLoading || !departmentId || !selectedDate || !selectedDoctorId || !selectedType} onClick={loadSlots} size="sm" variant="secondary">
                {slotLoading ? 'Loading slots…' : 'Check availability'}
              </Button>
            </div>
            {slotLoading ? (
              <p className="rounded-lg border border-dashed border-border px-4 py-6 text-center text-sm text-muted">Checking availability with the scheduling service…</p>
            ) : selectedDoctor ? (
              <div role="radiogroup" aria-label="Available time slots" className="flex flex-wrap gap-2 mt-3">
                {slots.length ? (
                  slots.map((slot) => {
                    const start = new Date(slot.startAt)
                    const timeLabel = `${String(start.getUTCHours()).padStart(2, '0')}:${String(start.getUTCMinutes()).padStart(2, '0')}`
                    const selected = form.watch('time') === timeLabel
                    return <button key={timeLabel} type="button" role="radio" aria-checked={selected} onClick={() => { form.setValue('time', timeLabel, { shouldValidate: true, shouldDirty: true }); loadConsultationFee() }} className={`rounded-lg border px-3 py-2 text-sm font-medium transition ${selected ? 'border-primary bg-blue-50 text-primary' : 'border-border bg-white text-ink hover:border-primary/40'}`}><Clock3 size={14} className="mr-1.5 inline" aria-hidden="true" />{timeLabel}</button>
                  })
                ) : (
                  <p className="rounded-lg border border-dashed border-border px-4 py-6 text-center text-sm text-muted">No available slots for this provider and date.</p>
                )}
              </div>
            ) : (
              <p className="rounded-lg border border-dashed border-border px-4 py-6 text-center text-sm text-muted">Choose a doctor and check availability to view open slots.</p>
            )}
            {form.formState.errors.time?.message && <p className="mt-1 text-sm text-danger" role="alert">{form.formState.errors.time.message}</p>}
          </div>

          {consultationFee && (
            <div className="mt-3 flex items-center gap-3 rounded-lg border border-blue-100 bg-blue-50 p-3">
              <span className="font-semibold text-ink">Consultation fee:</span>
              <span className="font-mono font-semibold text-primary">₹{Number(consultationFee.fee || 0).toLocaleString('en-IN')} {consultationFee.currencyCode || ''}</span>
            </div>
          )}

          <FormField id="booking-reason" label="Visit reason" hint="Optional." error={form.formState.errors.reason?.message}>
            <textarea id="booking-reason" rows={3} maxLength={240} className={inputClass} {...form.register('reason')} />
          </FormField>

          <div className="flex flex-wrap justify-end gap-2 border-t border-border pt-4">
            {onCancel && <Button variant="secondary" onClick={onCancel}>Cancel</Button>}
            <Button type="submit" disabled={actions.create.isPending || !selectedPatient || !selectedDoctor || selectedDoctor.status === 'On leave' || !form.watch('time')}>
              <CalendarPlus size={16} aria-hidden="true" />{actions.create.isPending ? 'Saving…' : 'Create appointment'}
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  )
}
