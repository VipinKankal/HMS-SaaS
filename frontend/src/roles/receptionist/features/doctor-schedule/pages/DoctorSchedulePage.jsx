import { useMemo, useState } from 'react'
import { CalendarClock, Clock3, UserRound, ArrowRight, CircleAlert, CalendarPlus } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import toast from 'react-hot-toast'
import { useDoctors } from '../hooks/useDoctors.js'
import { useAppointments } from '../../appointments/hooks/useAppointments.js'
import { getTodayISO } from '../../../utils/date.js'
import { formatDate, formatTime } from '../../../utils/formatters.js'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'

export default function DoctorSchedulePage() {
  const navigate = useNavigate()
  const [date, setDate] = useState(getTodayISO())
  const doctorsQuery = useDoctors()
  const appointmentsQuery = useAppointments()
  const doctors = doctorsQuery.data ?? []
  const appointments = appointmentsQuery.data ?? []
  const todayAppointments = appointments.filter((appointment) => appointment.date === date && appointment.status !== 'Cancelled')

  if (doctorsQuery.isPending || appointmentsQuery.isPending) return <LoadingState label="Loading provider schedules" />
  if (doctorsQuery.isError) return <ErrorState message={doctorsQuery.error.message} onRetry={doctorsQuery.refetch} />
  if (appointmentsQuery.isError) return <ErrorState message={appointmentsQuery.error.message} onRetry={appointmentsQuery.refetch} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Doctor schedule"
        description="Review clinic availability and open appointment slots. The backend rechecks every booking."
        actions={(
          <label className="flex items-center gap-2 rounded-lg border border-border bg-white px-3 py-2 text-sm font-medium text-slate-700">
            <CalendarClock aria-hidden="true" className="text-muted" size={16} />
            <span className="sr-only">Schedule date</span>
            <input aria-label="Schedule date" className="border-0 bg-transparent p-0 text-sm outline-none" onChange={(event) => setDate(event.target.value)} type="date" value={date} />
          </label>
        )}
      />

      <InfoBanner variant="info" title="Availability changes are controlled by scheduling roles">
        This view is read-only. Asking to change hours or provider availability does not update the schedule. Slot availability is rechecked by the backend when booking.
      </InfoBanner>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
        <ScheduleMetric label="Providers listed" value={doctors.length} icon={UserRound} />
        <ScheduleMetric label="Appointments on date" value={todayAppointments.length} icon={CalendarClock} />
      </div>

      <section aria-label="Provider availability" className="grid grid-cols-1 gap-4 xl:grid-cols-2">
        {doctors.map((doctor) => {
          const bookedOnDate = todayAppointments.filter((appointment) => appointment.doctorId === doctor.id).length
          return (
            <Card key={doctor.id}>
              <CardHeader className="flex-row items-start justify-between gap-3">
                <div className="flex items-center gap-3">
                  <span className="inline-flex size-11 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-sm font-bold text-primary">{getDoctorInitials(doctor.name)}</span>
                  <div>
                    <CardTitle>{doctor.name}</CardTitle>
                    <p className="mt-1 text-sm text-muted">{doctor.department}</p>
                  </div>
                </div>
                <StatusBadge status={doctor.status} />
              </CardHeader>
              <CardContent className="flex flex-col gap-4">
                <div className="flex flex-wrap items-center gap-x-5 gap-y-2 text-xs text-muted">
                  <span>{bookedOnDate} booked on {formatDate(date)}</span>
                  {doctor.consultationDurationMinutes ? <span>Slot duration: {doctor.consultationDurationMinutes} min</span> : null}
                </div>

                {doctor.status === 'Delayed' ? (
                  <InfoBanner variant="warning" title="Provider delay notice">
                    Confirm revised arrival timing before changing patient appointments. Existing bookings remain unchanged.
                  </InfoBanner>
                ) : null}
                {doctor.status === 'On leave' ? (
                  <InfoBanner variant="warning" title="Provider is on leave">
                    New bookings are disabled for this provider on the selected date.
                  </InfoBanner>
                ) : null}

                <div className="rounded-lg border border-dashed border-border px-4 py-6 text-center text-sm text-muted">
                  Open slots are confirmed by the backend when you book a slot.
                </div>

                <div className="flex flex-wrap gap-2 border-t border-border pt-4">
                  <Button
                    disabled={doctor.status === 'On leave'}
                    onClick={() => navigate('/receptionist/appointments', { state: { doctorId: doctor.id } })}
                    size="sm"
                  >
                    <CalendarPlus aria-hidden="true" size={15} /> Book a slot
                  </Button>
                  <Button
                    onClick={() => toast('Schedule changes require an authorized scheduling role. No availability was changed.')}
                    size="sm"
                    variant="secondary"
                  >
                    <CircleAlert aria-hidden="true" size={15} /> Request schedule change
                  </Button>
                  <Button
                    onClick={() => navigate('/receptionist/appointments', { state: { doctorId: doctor.id } })}
                    size="sm"
                    variant="ghost"
                  >
                    Appointments <ArrowRight aria-hidden="true" size={15} />
                  </Button>
                </div>
              </CardContent>
            </Card>
          )
        })}
      </section>
    </div>
  )
}

function getDoctorInitials(name = '') {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join('') || 'DR'
}

function ScheduleMetric({ label, value, icon: Icon }) {
  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-3">
        <div>
          <p className="text-xs font-semibold text-muted">{label}</p>
          <p className="mt-1 text-2xl font-bold tracking-tight text-ink">{value}</p>
        </div>
        <span className="inline-flex size-10 items-center justify-center rounded-xl bg-blue-50 text-primary"><Icon aria-hidden="true" size={18} /></span>
      </div>
    </Card>
  )
}
