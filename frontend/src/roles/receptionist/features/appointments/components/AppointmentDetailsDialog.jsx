import { useMemo, useState } from 'react'
import { CalendarClock, Check, CircleAlert, Printer, ShieldCheck, X } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/ui/Button.jsx'
import { Modal } from '../../../components/ui/Modal.jsx'
import { FormField } from '../../../components/ui/FormField.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { useAppointmentActions } from '../hooks/useAppointments.js'
import { canRequestNoShow } from '../utils/appointmentUtils.js'
import { getTodayISO } from '../../../utils/date.js'

const inputClass = 'w-full rounded-lg border border-border bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-primary focus:ring-4 focus:ring-primary/10'

export default function AppointmentDetailsDialog({ appointment, appointments, doctors = [], onClose, onPrintToken }) {
  const actions = useAppointmentActions()
  const [mode, setMode] = useState('details')
  const [cancelReason, setCancelReason] = useState('')
  const [rescheduleDate, setRescheduleDate] = useState(appointment?.date || getTodayISO())
  const [rescheduleTime, setRescheduleTime] = useState(appointment?.time || '')
  const [identityConfirmed, setIdentityConfirmed] = useState(false)
  const doctor = doctors.find((item) => item.id === appointment?.doctorId) || null
  const canCancel = appointment && !['Cancelled', 'Completed', 'No show'].includes(appointment.status)
  const noShowEligible = canRequestNoShow(appointment)

  async function handleCancel(event) {
    event.preventDefault()
    try {
      await actions.cancel.mutateAsync({ appointmentId: appointment.id, reason: cancelReason })
      toast.success('Cancellation saved by the configured API.')
      onClose()
    } catch (error) {
      toast.error(error.message || 'Cancellation could not be completed.')
    }
  }

  async function handleReschedule(event) {
    event.preventDefault()
    if (!rescheduleTime) return
    try {
      await actions.reschedule.mutateAsync({ appointmentId: appointment.id, schedule: { date: rescheduleDate, time: rescheduleTime } })
      toast.success('Reschedule saved by the configured API.')
      onClose()
    } catch (error) {
      toast.error(error.message || 'Reschedule could not be completed.')
    }
  }

  async function handleCheckIn() {
    if (!identityConfirmed) {
      toast.error('Confirm identity verification before requesting check-in.')
      return
    }
    try {
      const result = await actions.checkIn.mutateAsync({ appointmentId: appointment.id, payload: { identityVerified: true } })
      if (result?.token) {
        toast.success(`Backend check-in confirmed. Token ${result.token} received.`)
        onClose()
      } else {
        toast.error('The API did not return a backend-issued token; no check-in was shown as complete.')
      }
    } catch (error) {
      toast.error(error.message || 'Check-in was not completed.')
    }
  }

  async function handleNoShow() {
    if (!noShowEligible) {
      toast('No-show requests are available only after the appointment time plus the grace period. No status changed.')
      return
    }
    try {
      await actions.noShow.mutateAsync({ appointmentId: appointment.id })
      toast.success('No-show status returned by the configured API.')
      onClose()
    } catch (error) {
      toast.error(error.message || 'No-show request was not accepted.')
    }
  }

  function handlePrint() {
    if (!appointment?.token) return
    onPrintToken?.(appointment)
  }

  return (
    <Modal open={Boolean(appointment)} onClose={onClose} title={mode === 'details' ? 'Appointment details' : mode === 'cancel' ? 'Cancel appointment' : mode === 'reschedule' ? 'Reschedule appointment' : 'Request check-in'} size="lg">
      {appointment && (
        <div className="flex flex-col gap-5">
          {mode === 'details' && (
            <>
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div><p className="text-lg font-semibold text-ink">{appointment.patientName}</p><p className="mt-1 text-sm text-muted">{appointment.mrn} · {appointment.doctorName}</p></div>
                <StatusBadge status={appointment.status} />
              </div>
              <InfoBanner variant="info" title="Backend-controlled workflow">
                Check-in and token issuance require an authorized server response. Payment status and fees are never changed from this dialog.
              </InfoBanner>
              <dl className="grid gap-4 rounded-xl bg-slate-50 p-4 sm:grid-cols-2">
                <div><dt className="text-xs font-semibold uppercase tracking-wide text-muted">Date & time</dt><dd className="mt-1 text-sm font-medium text-ink">{appointment.date} · {appointment.time}</dd></div>
                <div><dt className="text-xs font-semibold uppercase tracking-wide text-muted">Department</dt><dd className="mt-1 text-sm font-medium text-ink">{appointment.department}</dd></div>
                <div><dt className="text-xs font-semibold uppercase tracking-wide text-muted">Appointment type</dt><dd className="mt-1 text-sm font-medium text-ink">{appointment.appointmentType}</dd></div>
                <div><dt className="text-xs font-semibold uppercase tracking-wide text-muted">Fee / payment</dt><dd className="mt-1 text-sm font-medium text-ink">₹{Number(appointment.fee || 0).toLocaleString('en-IN')} · {appointment.paymentStatus}</dd></div>
                <div><dt className="text-xs font-semibold uppercase tracking-wide text-muted">Token</dt><dd className="mt-1 font-mono text-sm font-semibold text-ink">{appointment.token || 'Not issued'}</dd></div>
              </dl>
              <div className="flex flex-wrap gap-2">
                <Button variant="secondary" onClick={() => setMode('checkin')} disabled={!canCancel || appointment.status === 'Checked in'}><ShieldCheck size={15} aria-hidden="true" />Request check-in</Button>
                <Button variant="secondary" onClick={() => setMode('reschedule')} disabled={!canCancel || appointment.status === 'Checked in'}><CalendarClock size={15} aria-hidden="true" />Reschedule</Button>
                <Button variant="danger" onClick={() => setMode('cancel')} disabled={!canCancel}><X size={15} aria-hidden="true" />Cancel</Button>
                <Button variant="ghost" onClick={handleNoShow} disabled={!noShowEligible || appointment.status === 'Checked in'} title={noShowEligible ? 'Request no-show status from the backend' : 'Available after appointment time plus the grace period'}><CircleAlert size={15} aria-hidden="true" />No-show</Button>
                {appointment.token && <Button variant="ghost" onClick={handlePrint}><Printer size={15} aria-hidden="true" />Print token</Button>}
              </div>
              {!noShowEligible && !['Cancelled', 'Completed', 'No show'].includes(appointment.status) && <p className="text-xs text-muted">No-show remains unavailable until the appointment time plus 15 minutes has passed.</p>}
            </>
          )}

          {mode === 'checkin' && (
            <div className="flex flex-col gap-4">
              <InfoBanner variant="warning" title="Confirm identity before requesting check-in">This action cannot create a token in the browser. The backend must validate eligibility and return any token.</InfoBanner>
              <p className="text-sm text-muted">Patient: <span className="font-semibold text-ink">{appointment.patientName}</span> · {appointment.mrn}</p>
              <label className="flex items-start gap-3 rounded-lg border border-border bg-slate-50 p-3 text-sm text-muted"><input type="checkbox" checked={identityConfirmed} onChange={(event) => setIdentityConfirmed(event.target.checked)} className="mt-0.5 size-4 accent-primary" /><span>I verified this patient&apos;s identity against the required source documents.</span></label>
              <div className="flex justify-end gap-2"><Button variant="secondary" onClick={() => setMode('details')}>Back</Button><Button onClick={handleCheckIn} disabled={actions.checkIn.isPending || !identityConfirmed}><Check size={15} aria-hidden="true" />{actions.checkIn.isPending ? 'Requesting…' : 'Request check-in'}</Button></div>
            </div>
          )}

          {mode === 'cancel' && (
            <form onSubmit={handleCancel} className="flex flex-col gap-4">
              <InfoBanner variant="warning" title="Cancellation reason required">The live service must apply cancellation policy.</InfoBanner>
              <FormField id="cancel-reason" label="Reason for cancellation" required>
                <textarea id="cancel-reason" value={cancelReason} onChange={(event) => setCancelReason(event.target.value)} className={inputClass} rows={3} maxLength={240} required />
              </FormField>
              <div className="flex justify-end gap-2"><Button variant="secondary" onClick={() => setMode('details')}>Back</Button><Button variant="danger" type="submit" disabled={actions.cancel.isPending || !cancelReason.trim()}>{actions.cancel.isPending ? 'Cancelling…' : 'Confirm cancellation'}</Button></div>
            </form>
          )}

          {mode === 'reschedule' && (
            <form onSubmit={handleReschedule} className="flex flex-col gap-4">
              <InfoBanner variant="info" title="Availability is rechecked on submit">A slot may become unavailable after it is displayed. The server remains authoritative.</InfoBanner>
              <FormField id="reschedule-date" label="New date" required>
                <input id="reschedule-date" type="date" min={getTodayISO()} value={rescheduleDate} onChange={(event) => { setRescheduleDate(event.target.value); setRescheduleTime('') }} className={inputClass} required />
              </FormField>
              <FormField id="reschedule-time" label="New time" hint="Enter the agreed time in HH:MM format." error={form.formState.errors.time?.message} required>
                <input id="reschedule-time" type="time" value={rescheduleTime} onChange={(event) => setRescheduleTime(event.target.value)} className={inputClass} required />
              </FormField>
              <div className="flex justify-end gap-2"><Button variant="secondary" onClick={() => setMode('details')}>Back</Button><Button type="submit" disabled={actions.reschedule.isPending || !rescheduleTime}>{actions.reschedule.isPending ? 'Saving…' : 'Confirm reschedule'}</Button></div>
            </form>
          )}
        </div>
      )}
    </Modal>
  )
}
