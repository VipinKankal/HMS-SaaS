import { useMemo, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { CalendarPlus, Search } from 'lucide-react'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent } from '../../../components/ui/Card.jsx'
import { FormField } from '../../../components/ui/FormField.jsx'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { useAppointments } from '../hooks/useAppointments.js'
import { usePatients } from '../../patients/hooks/usePatients.js'
import { useDoctors } from '../../doctor-schedule/hooks/useDoctors.js'
import { filterAppointments } from '../utils/appointmentUtils.js'
import AppointmentTable from '../components/AppointmentTable.jsx'
import BookingForm from '../components/BookingForm.jsx'
import AppointmentDetailsDialog from '../components/AppointmentDetailsDialog.jsx'
import { getTodayISO } from '../../../utils/date.js'
import toast from 'react-hot-toast'

const inputClass = 'w-full rounded-lg border border-border bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-primary focus:ring-4 focus:ring-primary/10'
const initialFilters = { search: '', status: 'all', doctorId: 'all', date: 'today' }

export default function AppointmentsPage() {
  const location = useLocation()
  const { data: appointments = [], isPending: appointmentsPending, isError: appointmentsError, error: appointmentError, refetch: refetchAppointments } = useAppointments()
  const { data: patients = [], isPending: patientsPending, isError: patientsError, error: patientError, refetch: refetchPatients } = usePatients()
  const { data: doctors = [], isPending: doctorsPending, isError: doctorsError, error: doctorError, refetch: refetchDoctors } = useDoctors()
  const [filters, setFilters] = useState(initialFilters)
  const [page, setPage] = useState(1)
  const [bookingOpen, setBookingOpen] = useState(Boolean(location.state?.patientId || location.state?.doctorId))
  const [selectedAppointment, setSelectedAppointment] = useState(null)
  const today = getTodayISO()
  const filtered = useMemo(() => filterAppointments(appointments, {
    ...filters,
    date: filters.date === 'today' ? today : filters.date,
  }), [appointments, filters, today])

  if (appointmentsPending || patientsPending || doctorsPending) return <LoadingState label="Loading appointments" />
  if (appointmentsError) return <ErrorState message={appointmentError.message} onRetry={refetchAppointments} />
  if (patientsError) return <ErrorState message={patientError.message} onRetry={refetchPatients} />
  if (doctorsError) return <ErrorState message={doctorError.message} onRetry={refetchDoctors} />

  function updateFilter(key, value) {
    setFilters((current) => ({ ...current, [key]: value }))
    setPage(1)
  }

  function printToken(appointment) {
    if (!appointment.token) {
      toast('No backend-issued token exists for this appointment.')
      return
    }
    onPrintToken?.(appointment)
  }

  const todayCount = appointments.filter((appointment) => appointment.date === today).length
  const activeCount = appointments.filter((appointment) => !['Cancelled', 'Completed', 'No show'].includes(appointment.status)).length

  return (
    <div className="flex flex-col gap-5">
      <PageHeader
        title="Appointments"
        description="Book, review, reschedule, and request check-in for clinic visits."
        actions={<Button onClick={() => setBookingOpen((open) => !open)}><CalendarPlus size={16} aria-hidden="true" />{bookingOpen ? 'Hide booking form' : 'New appointment'}</Button>}
      />
      <InfoBanner variant="info" title="Server is authoritative">
        Check-in, token issuance, fee collection, and no-show decisions are backend-controlled. No tokens or payments are created in the browser.
      </InfoBanner>

      {bookingOpen && (
        <BookingForm
          patients={patients}
          appointments={appointments}
          doctors={doctors}
          initialPatientId={location.state?.patientId || ''}
          initialDoctorId={location.state?.doctorId || ''}
          onCancel={() => setBookingOpen(false)}
          onCreated={() => { setBookingOpen(false); setPage(1) }}
        />
      )}

      <div className="grid gap-3 sm:grid-cols-2">
        <Card><CardContent className="flex items-center justify-between py-4"><div><p className="text-xs font-semibold uppercase tracking-wide text-muted">Today&apos;s appointments</p><p className="mt-1 text-2xl font-bold text-ink">{todayCount}</p></div><CalendarPlus className="text-primary" size={22} aria-hidden="true" /></CardContent></Card>
        <Card><CardContent className="flex items-center justify-between py-4"><div><p className="text-xs font-semibold uppercase tracking-wide text-muted">Active bookings</p><p className="mt-1 text-2xl font-bold text-ink">{activeCount}</p></div><Search className="text-primary" size={22} aria-hidden="true" /></CardContent></Card>
      </div>

      <Card>
        <CardContent className="grid gap-3 py-4 md:grid-cols-4">
          <FormField id="appointment-search" label="Search appointments">
            <input id="appointment-search" type="search" value={filters.search} onChange={(event) => updateFilter('search', event.target.value)} className={inputClass} placeholder="Patient, MRN, doctor" />
          </FormField>
          <FormField id="appointment-status" label="Status">
            <select id="appointment-status" value={filters.status} onChange={(event) => updateFilter('status', event.target.value)} className={inputClass}>
              <option value="all">All statuses</option><option value="Booked">Booked</option><option value="Checked in">Checked in</option><option value="Completed">Completed</option><option value="Cancelled">Cancelled</option><option value="No show">No show</option>
            </select>
          </FormField>
          <FormField id="appointment-date" label="Date">
            <select id="appointment-date" value={filters.date} onChange={(event) => updateFilter('date', event.target.value)} className={inputClass}>
              <option value="today">Today</option><option value="all">All dates</option>
            </select>
          </FormField>
          <FormField id="appointment-doctor" label="Doctor">
            <select id="appointment-doctor" value={filters.doctorId} onChange={(event) => updateFilter('doctorId', event.target.value)} className={inputClass}>
              <option value="all">All doctors</option>
              {[...new Map(appointments.map((appointment) => [appointment.doctorId, appointment.doctorName])).entries()].map(([doctorId, doctorName]) => <option key={doctorId} value={doctorId}>{doctorName}</option>)}
            </select>
          </FormField>
        </CardContent>
      </Card>

      <AppointmentTable appointments={filtered} page={page} onPageChange={setPage} onSelect={setSelectedAppointment} onPrintToken={printToken} />
      <AppointmentDetailsDialog appointment={selectedAppointment} appointments={appointments} doctors={doctors} onClose={() => setSelectedAppointment(null)} onPrintToken={printToken} />
    </div>
  )
}
