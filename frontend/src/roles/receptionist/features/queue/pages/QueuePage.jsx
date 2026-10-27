import { useEffect, useMemo, useState } from 'react'
import { Clock3, Printer, CalendarDays, CircleAlert, ListFilter, ArrowRight } from 'lucide-react'
import { useLocation, useNavigate } from 'react-router-dom'
import toast from 'react-hot-toast'
import { useAppointments } from '../../appointments/hooks/useAppointments.js'
import { useDoctors } from '../../doctor-schedule/hooks/useDoctors.js'
import AppointmentDetailsDialog from '../../appointments/components/AppointmentDetailsDialog.jsx'
import { getTodayISO } from '../../../utils/date.js'
import { formatTime } from '../../../utils/formatters.js'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'

function QueueMetric({ label, value, note }) {
  return (
    <div className="rounded-xl border border-border bg-white p-4">
      <p className="text-xs font-semibold text-muted">{label}</p>
      <p className="mt-1 text-2xl font-bold tracking-tight text-ink">{value}</p>
      <p className="mt-1 text-xs text-muted">{note}</p>
    </div>
  )
}

export default function QueuePage() {
  const location = useLocation()
  const navigate = useNavigate()
  const appointmentsQuery = useAppointments()
  const doctorsQuery = useDoctors()
  const [selectedAppointment, setSelectedAppointment] = useState(null)
  const [filter, setFilter] = useState('active')
  const [printAppointment, setPrintAppointment] = useState(null)
  const appointments = appointmentsQuery.data ?? []
  const doctors = doctorsQuery.data ?? []
  const today = getTodayISO()
  const todayQueue = useMemo(() => appointments
    .filter((appointment) => appointment.date === today && appointment.status !== 'Cancelled')
    .sort((a, b) => a.time.localeCompare(b.time)), [appointments, today])
  const visibleQueue = todayQueue.filter((appointment) => {
    if (filter === 'all') return true
    if (filter === 'tokened') return Boolean(appointment.token)
    return ['Booked', 'Checked in'].includes(appointment.status)
  })

  useEffect(() => {
    if (!printAppointment) return undefined
    const handleAfterPrint = () => setPrintAppointment(null)
    window.addEventListener('afterprint', handleAfterPrint)
    window.print()
    return () => window.removeEventListener('afterprint', handleAfterPrint)
  }, [printAppointment])

  if (appointmentsQuery.isPending || doctorsQuery.isPending) return <LoadingState label="Loading live queue" />
  if (appointmentsQuery.isError) return <ErrorState message={appointmentsQuery.error.message} onRetry={appointmentsQuery.refetch} />
  if (doctorsQuery.isError) return <ErrorState message={doctorsQuery.error.message} onRetry={doctorsQuery.refetch} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Live queue"
        description="Review today’s arrivals and backend-issued visit tokens. The receptionist UI never creates tokens."
        actions={<Button variant="secondary" onClick={() => navigate('/receptionist/appointments')}><CalendarDays aria-hidden="true" size={16} /> Appointments <ArrowRight aria-hidden="true" size={15} /></Button>}
      />

      {location.state?.patientId ? (
        <InfoBanner variant="info" title="No token was issued">
          Queue tokens are created only by the authorized backend check-in workflow. No patient or token record was changed.
        </InfoBanner>
      ) : null}

      <section aria-label="Queue summary" className="grid grid-cols-1 gap-3 sm:grid-cols-3">
        <QueueMetric label="Appointments today" value={todayQueue.length} note="Cancelled visits excluded" />
        <QueueMetric label="Checked in" value={todayQueue.filter((item) => item.status === 'Checked in').length} note="Status comes from the backend" />
        <QueueMetric label="Tokens issued" value={todayQueue.filter((item) => Boolean(item.token)).length} note="Backend-issued tokens only" />
      </section>

      <Card>
        <CardHeader className="flex-row flex-wrap items-center justify-between gap-3">
          <div>
            <CardTitle>Today’s patient queue</CardTitle>
            <p className="mt-1 text-sm text-muted">Appointments without a token stay visible but are not treated as checked in.</p>
          </div>
          <label className="flex items-center gap-2 rounded-lg border border-border bg-white px-3 py-2 text-sm text-slate-700">
            <ListFilter aria-hidden="true" className="text-muted" size={16} />
            <span className="sr-only">Filter queue</span>
            <select aria-label="Filter queue" className="border-0 bg-transparent text-sm outline-none" onChange={(event) => setFilter(event.target.value)} value={filter}>
              <option value="active">Active</option>
              <option value="tokened">Token issued</option>
              <option value="all">All today</option>
            </select>
          </label>
        </CardHeader>
        <CardContent className="p-0">
          {visibleQueue.length ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[780px] text-left text-sm">
                <caption className="sr-only">Today’s appointment queue and token status</caption>
                <thead className="bg-slate-50 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">
                  <tr>
                    <th className="px-5 py-3">Token / arrival</th>
                    <th className="px-5 py-3">Patient</th>
                    <th className="px-5 py-3">Provider</th>
                    <th className="px-5 py-3">Time</th>
                    <th className="px-5 py-3">Visit status</th>
                    <th className="px-5 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {visibleQueue.map((appointment) => (
                    <tr key={appointment.id} className="hover:bg-slate-50/70">
                      <td className="px-5 py-3.5">
                        {appointment.token ? <span className="font-mono font-semibold text-ink">{appointment.token}</span> : <span className="text-xs text-muted">Not issued</span>}
                        <div className="mt-1 text-xs text-muted">{appointment.token ? 'Existing token' : 'Backend check-in required'}</div>
                      </td>
                      <td className="px-5 py-3.5">
                        <p className="font-semibold text-ink">{appointment.patientName}</p>
                        <p className="mt-0.5 text-xs text-muted">{appointment.patientMrn}</p>
                      </td>
                      <td className="px-5 py-3.5">
                        <p className="font-medium text-slate-700">{appointment.doctorName}</p>
                        <p className="mt-0.5 text-xs text-muted">{appointment.department}</p>
                      </td>
                      <td className="px-5 py-3.5 text-slate-700">{formatTime(appointment.time)}</td>
                      <td className="px-5 py-3.5"><StatusBadge status={appointment.status} /></td>
                      <td className="px-5 py-3.5">
                        <div className="flex justify-end gap-2">
                          <Button onClick={() => setSelectedAppointment(appointment)} size="sm" variant="secondary">Details</Button>
                          <Button disabled={!appointment.token} onClick={() => setPrintAppointment(appointment)} size="sm" variant="ghost" title={appointment.token ? 'Print the existing backend-issued token' : 'A backend-issued token is required'}>
                            <Printer aria-hidden="true" size={15} /> Print
                          </Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="p-6"><EmptyState icon={Clock3} title="No queue entries" description="There are no appointments in this filter for today." action={<Button variant="secondary" onClick={() => navigate('/receptionist/appointments')}>Open appointments</Button>} /></div>
          )}
        </CardContent>
      </Card>

      {printAppointment ? (
        <section aria-label="Printable token slip" className="token-print-area">
          <div className="token-print-card">
            <p className="text-xs font-bold uppercase tracking-[0.18em] text-primary">Backend-issued visit token</p>
            <h1 className="mt-3 text-2xl font-bold">Visit token</h1>
            <p className="mt-5 text-4xl font-black">{printAppointment.token}</p>
            <p className="mt-5 text-lg font-semibold">{printAppointment.patientName}</p>
            <p className="mt-1 text-sm">{printAppointment.patientMrn} · {printAppointment.department}</p>
            <p className="mt-2 text-sm">{printAppointment.doctorName} · {formatTime(printAppointment.time)}</p>
            <p className="mt-8 border-t border-dashed border-slate-400 pt-3 text-xs text-slate-600">Token issued by the authorized backend check-in workflow.</p>
          </div>
        </section>
      ) : null}

      <AppointmentDetailsDialog appointment={selectedAppointment} appointments={appointments} doctors={doctors} onClose={() => setSelectedAppointment(null)} />
    </div>
  )
}
