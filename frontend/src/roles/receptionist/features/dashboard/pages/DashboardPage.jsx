import { useMemo } from 'react'
import { CalendarCheck, CalendarPlus, Clock3, FileText, Users, UserPlus, CircleAlert, ArrowRight, Stethoscope, TrendingUp } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { useDashboard } from '../../../services/useDashboard.js'
import { getTodayISO } from '../../../utils/date.js'
import { formatDate, formatTime } from '../../../utils/formatters.js'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { StatCard } from '../../../components/ui/StatCard.jsx'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'

function getPatientInitials(name = '') {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase()
}

export default function DashboardPage() {
  const navigate = useNavigate()
  const dashboardQuery = useDashboard()
  const dashboard = dashboardQuery.data
  const today = getTodayISO()

  const todayAppointments = dashboard?.todayArrivals || []
  const pendingAbha = 0
  const pendingDocuments = 0

  if (dashboardQuery.isPending) return <LoadingState label="Loading receptionist dashboard" />
  if (dashboardQuery.isError) return <ErrorState message={dashboardQuery.error.message} onRetry={dashboardQuery.refetch} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Front desk overview"
        description={`A clear view of today’s patient activity · ${formatDate(today)}`}
        actions={(
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => navigate('/receptionist/patients/new')}>
              <UserPlus aria-hidden="true" size={16} /> New patient
            </Button>
            <Button onClick={() => navigate('/receptionist/appointments')}>
              <CalendarPlus aria-hidden="true" size={16} /> Book appointment
            </Button>
          </div>
        )}
      />

      <section aria-label="Reception desk metrics" className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Appointments today" value={dashboard?.todayAppointments ?? 0} note="Backend dashboard" icon={CalendarCheck} tone="violet" />
        <StatCard label="Checked in" value={dashboard?.checkedInPatients ?? 0} note="Backend dashboard" icon={Users} tone="blue" />
        <StatCard label="Waiting patients" value={dashboard?.waitingPatients ?? 0} note="Backend dashboard" icon={Clock3} tone="amber" />
        <StatCard label="Available beds" value={dashboard?.availableBeds ?? 0} note="Backend dashboard" icon={TrendingUp} tone="green" />
      </section>

      <section className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1.7fr)_minmax(300px,0.9fr)]">
        <Card className="overflow-hidden">
          <CardHeader className="flex-row items-start justify-between gap-4 border-b border-border">
            <div>
              <CardTitle>Today’s arrivals</CardTitle>
              <p className="mt-1 text-sm text-muted">Appointments and backend-issued tokens for today.</p>
            </div>
            <Button variant="ghost" size="sm" onClick={() => navigate('/receptionist/appointments')}>
              View all <ArrowRight aria-hidden="true" size={15} />
            </Button>
          </CardHeader>
          <CardContent className="p-0">
            {todayAppointments.length ? (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[680px] text-left text-sm">
                  <caption className="sr-only">Appointments scheduled for today</caption>
                  <thead className="bg-slate-50 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">
                    <tr>
                      <th className="px-5 py-3">Patient</th>
                      <th className="px-5 py-3">Provider</th>
                      <th className="px-5 py-3">Time</th>
                      <th className="px-5 py-3">Status</th>
                      <th className="px-5 py-3">Token</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {todayAppointments.slice(0, 6).map((arrival) => (
                      <tr key={arrival.appointmentId} className="hover:bg-slate-50/70">
                        <td className="px-5 py-3.5">
                          <p className="font-semibold text-ink">{arrival.patientName}</p>
                          <p className="mt-0.5 text-xs text-muted">{arrival.uhid}</p>
                        </td>
                        <td className="px-5 py-3.5">
                          <p className="font-medium text-slate-700">{arrival.doctorName}</p>
                        </td>
                        <td className="px-5 py-3.5 font-medium text-slate-700">{arrival.appointmentTime ? String(arrival.appointmentTime).slice(11, 16) : '—'}</td>
                        <td className="px-5 py-3.5"><StatusBadge status={arrival.status} /></td>
                        <td className="px-5 py-3.5"><span className={arrival.token != null ? 'font-mono font-semibold text-ink' : 'text-xs text-muted'}>{arrival.token != null ? String(arrival.token) : 'Not issued'}</span></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="px-5 py-10 text-center text-sm text-muted">No arrivals are scheduled for today.</div>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Desk alerts</CardTitle>
            <p className="mt-1 text-sm text-muted">Items to review before the next patient arrives.</p>
          </CardHeader>
          <CardContent className="flex flex-col gap-3">
            {(dashboard?.doctorQueues || []).filter((doctor) => String(doctor.dutyStatus || '').toLowerCase().includes('delay')).map((doctor) => (
              <div key={doctor.doctorId} className="flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 p-3.5">
                <Clock3 aria-hidden="true" className="mt-0.5 text-amber-700" size={17} />
                <div className="min-w-0 flex-1">
                  <p className="text-sm font-semibold text-ink">{doctor.doctorName} is delayed</p>
                  <p className="mt-1 text-xs leading-5 text-slate-600">Confirm revised arrival timing before rebooking. Existing appointments were not changed.</p>
                </div>
              </div>
            ))}
            {(dashboard?.pendingTasks || 0) > 0 && (
              <button
                className="flex items-start gap-3 rounded-xl border border-border p-3.5 text-left transition hover:bg-slate-50"
                onClick={() => navigate('/receptionist/tasks')}
                type="button"
              >
                <FileText aria-hidden="true" className="mt-0.5 text-primary" size={17} />
                <span className="min-w-0 flex-1">
                  <span className="block text-sm font-semibold text-ink">Pending handover tasks</span>
                  <span className="mt-1 block text-xs leading-5 text-muted">{dashboard.pendingTasks} task(s) awaiting completion.</span>
                </span>
                <ArrowRight aria-hidden="true" className="mt-1 text-muted" size={15} />
              </button>
            )}
            <button
              className="flex items-start gap-3 rounded-xl border border-border p-3.5 text-left transition hover:bg-slate-50"
              onClick={() => navigate('/receptionist/doctor-schedule')}
              type="button"
            >
              <Stethoscope aria-hidden="true" className="mt-0.5 text-primary" size={17} />
              <span className="min-w-0 flex-1">
                <span className="block text-sm font-semibold text-ink">Check provider availability</span>
                <span className="mt-1 block text-xs leading-5 text-muted">Review open slots and on-duty status for this branch.</span>
              </span>
              <ArrowRight aria-hidden="true" className="mt-1 text-muted" size={15} />
            </button>
          </CardContent>
        </Card>
      </section>

      <section className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1.2fr)_minmax(0,0.8fr)]">
        <QuickNavCard />
      </section>
    </div>
  )
}

function QuickNavCard() {
  const navigate = useNavigate()
  function go(path) {
    return () => navigate(path)
  }
  return (
    <Card>
      <CardHeader>
        <CardTitle>Quick navigation</CardTitle>
        <p className="mt-1 text-sm text-muted">Common receptionist tasks.</p>
      </CardHeader>
      <CardContent className="grid grid-cols-1 gap-2 sm:grid-cols-2">
        <button className="flex items-center gap-3 rounded-xl border border-border p-3 text-left transition hover:border-blue-200 hover:bg-blue-50/40" onClick={go('/receptionist/patients')} type="button">
          <span className="inline-flex size-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-700"><Users aria-hidden="true" size={17} /></span>
          <span className="min-w-0 flex-1">
            <span className="block truncate text-sm font-semibold text-ink">Patient directory</span>
            <span className="mt-0.5 block truncate text-xs text-muted">Search and review records</span>
          </span>
          <ArrowRight aria-hidden="true" className="shrink-0 text-muted" size={15} />
        </button>
        <button className="flex items-center gap-3 rounded-xl border border-border p-3 text-left transition hover:border-blue-200 hover:bg-blue-50/40" onClick={go('/receptionist/appointments')} type="button">
          <span className="inline-flex size-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-700"><CalendarCheck aria-hidden="true" size={17} /></span>
          <span className="min-w-0 flex-1">
            <span className="block truncate text-sm font-semibold text-ink">Appointments</span>
            <span className="mt-0.5 block truncate text-xs text-muted">Book or manage slots</span>
          </span>
          <ArrowRight aria-hidden="true" className="shrink-0 text-muted" size={15} />
        </button>
        <button className="flex items-center gap-3 rounded-xl border border-border p-3 text-left transition hover:border-blue-200 hover:bg-blue-50/40" onClick={go('/receptionist/queue')} type="button">
          <span className="inline-flex size-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-700"><Clock3 aria-hidden="true" size={17} /></span>
          <span className="min-w-0 flex-1">
            <span className="block truncate text-sm font-semibold text-ink">Live queue</span>
            <span className="mt-0.5 block truncate text-xs text-muted">View backend-issued tokens</span>
          </span>
          <ArrowRight aria-hidden="true" className="shrink-0 text-muted" size={15} />
        </button>
        <button className="flex items-center gap-3 rounded-xl border border-border p-3 text-left transition hover:border-blue-200 hover:bg-blue-50/40" onClick={go('/receptionist/tasks')} type="button">
          <span className="inline-flex size-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-700"><FileText aria-hidden="true" size={17} /></span>
          <span className="min-w-0 flex-1">
            <span className="block truncate text-sm font-semibold text-ink">Tasks & handover</span>
            <span className="mt-0.5 block truncate text-xs text-muted">Coordinate the desk</span>
          </span>
          <ArrowRight aria-hidden="true" className="shrink-0 text-muted" size={15} />
        </button>
      </CardContent>
    </Card>
  )
}
