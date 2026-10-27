import { useMemo, useState } from 'react'
import { BarChart3, Download, CalendarRange, FileDown } from 'lucide-react'
import { usePatients } from '../../patients/hooks/usePatients.js'
import { useAppointments } from '../../appointments/hooks/useAppointments.js'
import { getTodayISO } from '../../../utils/date.js'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { StatCard } from '../../../components/ui/StatCard.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { Button } from '../../../components/ui/Button.jsx'

function getRangeStart(range) {
  const today = new Date(`${getTodayISO()}T00:00:00`)
  const days = range === '30' ? 30 : range === '7' ? 7 : 1
  today.setDate(today.getDate() - (days - 1))
  return today.toISOString().slice(0, 10)
}

function escapeCsv(value) {
  return `"${String(value ?? '').replaceAll('"', '""')}"`
}

export default function ReportsPage() {
  const [range, setRange] = useState('7')
  const patientsQuery = usePatients()
  const appointmentsQuery = useAppointments()
  const patients = patientsQuery.data ?? []
  const appointments = appointmentsQuery.data ?? []
  const startDate = getRangeStart(range)
  const today = getTodayISO()

  const patientRows = useMemo(() => patients.filter((patient) => patient.createdAt >= startDate && patient.createdAt <= today), [patients, startDate, today])
  const appointmentRows = useMemo(() => appointments.filter((appointment) => appointment.date >= startDate && appointment.date <= today), [appointments, startDate, today])
  const departmentRows = useMemo(() => {
    const departments = [...new Set(appointmentRows.map((appointment) => appointment.department).filter(Boolean))].sort()
    return departments.map((department) => {
      const rows = appointmentRows.filter((appointment) => appointment.department === department)
      return {
        department,
        scheduled: rows.length,
        checkedIn: rows.filter((appointment) => appointment.status === 'Checked in').length,
        cancelled: rows.filter((appointment) => appointment.status === 'Cancelled').length,
      }
    })
  }, [appointmentRows])

  const exportSummary = () => {
    const summary = [
      ['Metric', 'Count', 'Range start', 'Range end'],
      ['Patients registered', patientRows.length, startDate, today],
      ['Appointments scheduled', appointmentRows.length, startDate, today],
      ['Checked in', appointmentRows.filter((item) => item.status === 'Checked in').length, startDate, today],
      ['Cancelled', appointmentRows.filter((item) => item.status === 'Cancelled').length, startDate, today],
      ...departmentRows.map((row) => [`Department: ${row.department}`, row.scheduled, startDate, today]),
    ]
    const csv = summary.map((row) => row.map(escapeCsv).join(',')).join('\r\n')
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    const link = document.createElement('a')
    link.href = url
    link.download = `receptionist-aggregate-report-${range}d.csv`
    link.click()
    URL.revokeObjectURL(url)
  }

  if (patientsQuery.isPending || appointmentsQuery.isPending) return <LoadingState label="Loading reports" />
  if (patientsQuery.isError) return <ErrorState message={patientsQuery.error.message} onRetry={patientsQuery.refetch} />
  if (appointmentsQuery.isError) return <ErrorState message={appointmentsQuery.error.message} onRetry={appointmentsQuery.refetch} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Reports"
        description="Branch-scoped operational summaries for the front desk. Patient identifiers are excluded from exports."
        actions={(
          <label className="flex items-center gap-2 rounded-lg border border-border bg-white px-3 py-2 text-sm font-medium text-slate-700">
            <CalendarRange aria-hidden="true" className="text-muted" size={16} />
            <span className="sr-only">Reporting period</span>
            <select aria-label="Reporting period" className="border-0 bg-transparent text-sm outline-none" onChange={(event) => setRange(event.target.value)} value={range}>
              <option value="1">Today</option>
              <option value="7">Last 7 days</option>
              <option value="30">Last 30 days</option>
            </select>
          </label>
        )}
      />

      <InfoBanner variant="info" title="Aggregate-only export">
        CSV files contain counts and department totals only. Names, MRNs, phone numbers, ABHA values, and clinical notes are not included.
      </InfoBanner>

      <section aria-label="Report summary" className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="New registrations" value={patientRows.length} note={`Since ${startDate}`} icon={FileDown} tone="blue" />
        <StatCard label="Appointments" value={appointmentRows.length} note="Scheduled in selected range" icon={BarChart3} tone="violet" />
        <StatCard label="Checked in" value={appointmentRows.filter((item) => item.status === 'Checked in').length} note="Status from appointment service" icon={CalendarRange} tone="green" />
        <StatCard label="Cancelled" value={appointmentRows.filter((item) => item.status === 'Cancelled').length} note="No cancellation is inferred" icon={Download} tone="amber" />
      </section>

      <Card>
        <CardHeader className="flex-row flex-wrap items-center justify-between gap-3">
          <div>
            <CardTitle>Appointment volume by department</CardTitle>
            <p className="mt-1 text-sm text-muted">Counts are limited to the selected period.</p>
          </div>
          <Button onClick={exportSummary} size="sm" variant="secondary"><Download aria-hidden="true" size={16} /> Export aggregate CSV</Button>
        </CardHeader>
        <CardContent className="p-0">
          {departmentRows.length ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[620px] text-left text-sm">
                <caption className="sr-only">Appointment counts by department</caption>
                <thead className="bg-slate-50 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">
                  <tr><th className="px-5 py-3">Department</th><th className="px-5 py-3">Scheduled</th><th className="px-5 py-3">Checked in</th><th className="px-5 py-3">Cancelled</th></tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {departmentRows.map((row) => (
                    <tr key={row.department}>
                      <td className="px-5 py-3.5 font-semibold text-ink">{row.department}</td>
                      <td className="px-5 py-3.5 text-slate-700">{row.scheduled}</td>
                      <td className="px-5 py-3.5 text-slate-700">{row.checkedIn}</td>
                      <td className="px-5 py-3.5 text-slate-700">{row.cancelled}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="px-5 py-10 text-center text-sm text-muted">No appointments were recorded in this range.</div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
