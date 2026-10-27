import { Eye, Printer } from 'lucide-react'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent } from '../../../components/ui/Card.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import Pagination from '../../../components/common/Pagination.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { formatDate } from '../../../utils/formatters.js'

const PAGE_SIZE = 8

export default function AppointmentTable({ appointments, page, onPageChange, onSelect, onPrintToken }) {
  if (!appointments.length) {
    return <EmptyState title="No appointments match" description="Try another search or create a new appointment." />
  }

  const pageCount = Math.max(1, Math.ceil(appointments.length / PAGE_SIZE))
  const visibleAppointments = appointments.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  return (
    <Card className="overflow-hidden">
      <CardContent className="p-0">
        <div className="overflow-x-auto">
          <table className="w-full min-w-[1000px] text-left text-sm">
            <caption className="sr-only">Appointments for the selected date and filters</caption>
            <thead className="border-b border-border bg-slate-50 text-xs uppercase tracking-wide text-muted">
              <tr>
                <th className="px-5 py-3 font-semibold">Date & time</th>
                <th className="px-5 py-3 font-semibold">Patient</th>
                <th className="px-5 py-3 font-semibold">Doctor / department</th>
                <th className="px-5 py-3 font-semibold">Type</th>
                <th className="px-5 py-3 font-semibold">Fee / payment</th>
                <th className="px-5 py-3 font-semibold">Status</th>
                <th className="px-5 py-3 font-semibold">Token</th>
                <th className="px-5 py-3 text-right font-semibold">Details</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {visibleAppointments.map((appointment) => (
                <tr key={appointment.id} className="transition hover:bg-slate-50/80">
                  <td className="px-5 py-4"><p className="font-semibold text-ink">{formatDate(appointment.date)}</p><p className="mt-1 text-xs text-muted">{appointment.time}</p></td>
                  <td className="px-5 py-4"><p className="font-semibold text-ink">{appointment.patientName}</p><p className="mt-1 text-xs text-muted">{appointment.mrn}</p></td>
                  <td className="px-5 py-4"><p className="font-medium text-ink">{appointment.doctorName}</p><p className="mt-1 text-xs text-muted">{appointment.department}</p></td>
                  <td className="px-5 py-4 text-muted">{appointment.appointmentType}</td>
                  <td className="px-5 py-4"><p className="font-medium text-ink">₹{Number(appointment.fee || 0).toLocaleString('en-IN')}</p><p className="mt-1 text-xs text-muted">{appointment.paymentStatus}</p></td>
                  <td className="px-5 py-4"><StatusBadge status={appointment.status} /></td>
                  <td className="px-5 py-4">{appointment.token ? <div className="flex flex-col items-start gap-1"><span className="font-mono text-xs font-semibold text-ink">{appointment.token}</span><Button variant="ghost" size="sm" className="px-1.5" onClick={() => onPrintToken(appointment)} aria-label={`Print demo token ${appointment.token}`}><Printer size={14} aria-hidden="true" />Print demo slip</Button></div> : <span className="text-xs text-muted">Not issued</span>}</td>
                  <td className="px-5 py-4 text-right"><Button variant="secondary" size="sm" onClick={() => onSelect(appointment)}><Eye size={14} aria-hidden="true" />Details</Button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="border-t border-border px-5 py-3">
          <Pagination page={page} pageCount={pageCount} onPageChange={onPageChange} total={appointments.length} pageSize={PAGE_SIZE} />
        </div>
      </CardContent>
    </Card>
  )
}
