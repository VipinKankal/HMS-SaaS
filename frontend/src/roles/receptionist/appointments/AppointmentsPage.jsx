import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { appointmentService } from '../../../api/appointment.api';
import { patientService } from '../../../api/patient.api';
import { doctorService } from '../../../api/doctor.api';
import { masterService } from '../../../api/master.api';
import { DataTable, ErrorState, LoadingState, Panel } from '../components/ReceptionistUi';
import { inputClass } from '../../../shared/components/ui';

const rows = (value) => value?.content || value?.items || value || [];
const endpoint = (value) => value?.toISOString?.() || value;
const localDateTime = (value) => {
  if (!value) return '';
  const date = new Date(value);
  const offset = date.getTimezoneOffset() * 60000;
  return new Date(date.getTime() - offset).toISOString().slice(0, 16);
};

export default function AppointmentsPage() {
  const client = useQueryClient();
  const location = useLocation();

  const screen = location.pathname.split('/').at(-1);
  const [patientSearch, setPatientSearch] = useState('');
  const [selectedId, setSelectedId] = useState(location.state?.appointmentId || '');
  const [newDateTime, setNewDateTime] = useState('');
  const [reason, setReason] = useState('');
  const [form, setForm] = useState({ patientId: '', doctorId: '', departmentId: '', appointmentTypeId: '', visitDate: '', scheduledStartAt: '', reason: '' });

  const patients = useQuery({ queryKey: ['appointment-patients', patientSearch], queryFn: () => patientService.list({ q: patientSearch, size: 10 }), enabled: patientSearch.length >= 2 });
  const doctors = useQuery({ queryKey: ['appointment-doctors'], queryFn: () => doctorService.list({ status: 'ACTIVE', size: 100 }) });
  const departments = useQuery({ queryKey: ['appointment-departments'], queryFn: () => masterService.departments({ status: 'ACTIVE', size: 100 }) });
  const types = useQuery({ queryKey: ['appointment-types'], queryFn: () => masterService.appointmentTypes({ status: 'ACTIVE', size: 100 }) });
  const appointments = useQuery({ queryKey: ['appointments'], queryFn: () => appointmentService.list({ page: 0, size: 50 }) });
  const appointmentRows = rows(appointments.data);
  const fee = useQuery({
    queryKey: ['appointment-fee', form.doctorId, form.appointmentTypeId, form.patientId, form.scheduledStartAt],
    queryFn: () => appointmentService.getConsultationFee({ doctorId: form.doctorId, appointmentTypeId: form.appointmentTypeId, patientId: form.patientId || undefined, scheduledAt: form.scheduledStartAt || undefined }),
    enabled: Boolean(form.doctorId && form.appointmentTypeId), retry: false, staleTime: 0,
  });
  const selected = appointmentRows.find((appointment) => appointment.id === selectedId);
  const slots = useQuery({
    queryKey: ['appointment-slots', form.doctorId, form.departmentId, form.visitDate],
    queryFn: () => appointmentService.getAvailableSlots({ doctorId: form.doctorId, departmentId: form.departmentId, date: form.visitDate, durationMinutes: 30 }),
    enabled: Boolean(form.doctorId && form.departmentId && form.visitDate),
  });
  const book = useMutation({ mutationFn: appointmentService.create, onSuccess: () => client.invalidateQueries({ queryKey: ['appointments'] }) });
  const cancel = useMutation({ mutationFn: appointmentService.cancel, onSuccess: () => client.invalidateQueries({ queryKey: ['appointments'] }) });
  const reschedule = useMutation({
    mutationFn: () => appointmentService.update(selected.id, { patientId: selected.patientId, doctorId: selected.doctorId, departmentId: selected.departmentId, appointmentTypeId: selected.appointmentTypeId, scheduledStartAt: new Date(newDateTime).toISOString(), reason: reason || selected.reason, notes: selected.notes }),
    onSuccess: () => { setNewDateTime(''); setReason(''); client.invalidateQueries({ queryKey: ['appointments'] }); },
  });
  const checkIn = useMutation({ mutationFn: appointmentService.checkIn, onSuccess: () => client.invalidateQueries({ queryKey: ['appointments'] }) });
  const set = (key, value) => setForm((old) => ({ ...old, [key]: value }));
  const submit = (event) => { event.preventDefault(); if (!fee.data || fee.isError || fee.isFetching) return; book.mutate({ ...form, scheduledStartAt: endpoint(form.scheduledStartAt) }); };
  const chooseAppointment = <label className="block"><span className="text-sm font-medium">Appointment *</span><select required value={selectedId} onChange={(event) => setSelectedId(event.target.value)} className={inputClass}><option value="">Select appointment</option>{appointmentRows.map((item) => <option key={item.id} value={item.id}>{item.appointmentNumber || 'Appointment'} · {new Date(item.scheduledStartAt).toLocaleString()} · {item.status}</option>)}</select></label>;
  const listState = appointments.isLoading ? <LoadingState /> : appointments.isError ? <ErrorState message={appointments.error.message} onRetry={appointments.refetch} /> : null;
  const table = <Panel title="Appointment Records" description={`${appointmentRows.length} records · assigned branch`}>
    {listState || <DataTable rows={appointmentRows} columns={[
      { label: 'Time', render: (item) => item.scheduledStartAt ? new Date(item.scheduledStartAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : '—' },
      { label: 'Appointment', key: 'appointmentNumber' },
      { label: 'Patient', key: 'patientName' },
      { label: 'Doctor', key: 'doctorName' },
      { label: 'Department', key: 'departmentName' },
      { label: 'Status', key: 'status' },
      { label: 'Actions', render: (item) => <div className="flex items-center gap-3">{item.status === 'CONFIRMED' && <button type="button" onClick={() => checkIn.mutate(item.id)} className="font-semibold text-blue-700">Check in</button>}</div> },
    ]} />}
  </Panel>;

  if (screen === 'appointment-list') return <div className="space-y-5">{table}</div>;

  if (screen === 'doctor-schedule') return <div className="space-y-5">
    <Panel title="Doctor Auto Schedule" description="Review active doctors. Select a doctor, department and date when booking to load server-verified available slots.">
      {doctors.isLoading ? <LoadingState /> : doctors.isError ? <ErrorState message={doctors.error.message} onRetry={doctors.refetch} /> : <DataTable rows={rows(doctors.data)} columns={[{ label: 'Doctor', render: (item) => [item.firstName, item.lastName].filter(Boolean).join(' ') || item.name || item.specialization || 'Doctor' }, { label: 'Department', key: 'departmentName' }, { label: 'Status', key: 'status' }, { label: 'Scheduling', render: () => <Link to="/receptionist/appointments/book-appointment" className="font-semibold text-blue-700">Check available slots</Link> }]} />}
    </Panel>{table}
  </div>;

  if (screen === 'reschedule-cancel') return <div className="space-y-5">
    <Panel title="Reschedule / Cancel Appointment" description="Changes are submitted to the appointment service and remain subject to its authorization and scheduling rules.">
      <div className="grid gap-4 p-4 md:grid-cols-2">{chooseAppointment}
        <label className="block"><span className="text-sm font-medium">New date and time</span><input type="datetime-local" min={new Date().toISOString().slice(0, 16)} value={newDateTime} onChange={(event) => setNewDateTime(event.target.value)} className={inputClass}/></label>
        <label className="block md:col-span-2"><span className="text-sm font-medium">Change reason</span><input value={reason} onChange={(event) => setReason(event.target.value)} className={inputClass} /></label>
        {(cancel.isError || reschedule.isError) && <div className="md:col-span-2"><ErrorState message={(cancel.error || reschedule.error).message}/></div>}
        {(cancel.isSuccess || reschedule.isSuccess) && <p role="status" className="md:col-span-2 text-sm text-emerald-700">Appointment updated successfully.</p>}
        <div className="flex gap-3 md:col-span-2"><button type="button" disabled={!selected || !newDateTime || reschedule.isPending} onClick={() => reschedule.mutate()} className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Reschedule</button><button type="button" disabled={!selected || cancel.isPending} onClick={() => cancel.mutate(selected.id)} className="rounded-lg border border-red-200 px-4 py-2 text-sm font-semibold text-red-700 disabled:opacity-50">Cancel appointment</button></div>
      </div>
    </Panel>{table}
  </div>;

  return <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,2fr)_minmax(280px,1fr)]">
    <Panel title="Book Appointment" description="Choose a patient and server-verified available branch slot. The server revalidates availability when booking.">
      <form onSubmit={submit} className="grid gap-4 p-4 md:grid-cols-2">
        <label><span className="text-sm font-medium">Patient *</span><input required value={patientSearch} onChange={(event) => { setPatientSearch(event.target.value); set('patientId', ''); }} className={inputClass} placeholder="Search patient name or UHID" />{rows(patients.data).length > 0 && <select required value={form.patientId} onChange={(event) => set('patientId', event.target.value)} className={inputClass}><option value="">Select patient</option>{rows(patients.data).map((patient) => <option key={patient.id} value={patient.id}>{patient.uhid || patient.mrn || 'Patient'} — {[patient.firstName, patient.lastName].filter(Boolean).join(' ')}</option>)}</select>}</label>
        <label><span className="text-sm font-medium">Doctor *</span><select required value={form.doctorId} onChange={(event) => { set('doctorId', event.target.value); set('scheduledStartAt', ''); }} className={inputClass}><option value="">Select doctor</option>{rows(doctors.data).map((item) => <option key={item.id} value={item.id}>{[item.firstName, item.lastName].filter(Boolean).join(' ') || item.name || item.specialization || 'Doctor'}</option>)}</select></label>
        <label><span className="text-sm font-medium">Department *</span><select required value={form.departmentId} onChange={(event) => { set('departmentId', event.target.value); set('scheduledStartAt', ''); }} className={inputClass}><option value="">Select department</option>{rows(departments.data).map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        <label><span className="text-sm font-medium">Appointment date *</span><input required type="date" min={new Date().toISOString().slice(0, 10)} value={form.visitDate} onChange={(event) => { set('visitDate', event.target.value); set('scheduledStartAt', ''); }} className={inputClass} /></label>
        <label><span className="text-sm font-medium">Appointment type *</span><select required value={form.appointmentTypeId} onChange={(event) => set('appointmentTypeId', event.target.value)} className={inputClass}><option value="">Select type</option>{rows(types.data).map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        <label><span className="text-sm font-medium">Available slot *</span><select required disabled={!form.doctorId || !form.departmentId || !form.visitDate || slots.isLoading} value={form.scheduledStartAt} onChange={(event) => set('scheduledStartAt', event.target.value)} className={inputClass}><option value="">{slots.isLoading ? 'Loading available times…' : 'Select available time'}</option>{rows(slots.data).map((slot) => <option key={slot.startAt} value={slot.startAt}>{new Date(slot.startAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</option>)}</select>{slots.isError && <span className="mt-1 block text-xs text-red-700">{slots.error.message}</span>}{slots.data && rows(slots.data).length === 0 && <span className="mt-1 block text-xs text-slate-500">No available slots for this date.</span>}</label>
        {fee.data?.eligibility && <p className="md:col-span-2 rounded-lg bg-blue-50 p-3 text-sm" aria-live="polite">{fee.data.eligibility.eligible ? 'Follow-up consultation' : 'New consultation'} · {fee.data.eligibility.reason.replaceAll('_', ' ')}{fee.data.eligibility.eligibilityExpiresOn && ` · Follow-up window ends ${fee.data.eligibility.eligibilityExpiresOn}`}</p>}
        <label className="md:col-span-2"><span className="text-sm font-medium">Visit reason</span><input value={form.reason} onChange={(event) => set('reason', event.target.value)} className={inputClass} /></label>
        {book.isError && <div className="md:col-span-2"><ErrorState message={book.error.message} /></div>}{book.isSuccess && <p role="status" className="md:col-span-2 rounded bg-emerald-50 p-3 text-sm text-emerald-800">Appointment booked. The backend generated the canonical appointment number.</p>}
        <div className="md:col-span-2"><p role="status" className="mb-3 text-sm">{fee.isFetching ? 'Checking consultation fee…' : fee.isError ? `Fee Pending / Not Configured: ${fee.error.message}` : fee.data ? `Consultation fee: ${fee.data.currencyCode || 'INR'} ${fee.data.fee}` : 'Select doctor and consultation type to retrieve the effective fee.'}</p><button disabled={book.isPending || !fee.data || fee.isError || fee.isFetching} className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{book.isPending ? 'Booking…' : 'Confirm booking'}</button></div>
      </form>
    </Panel>
    <aside className="min-w-0 xl:sticky xl:top-5" aria-label="Appointment preview">
      <Panel title="Appointment Preview" description="Review the details before confirming your booking.">
        <dl className="space-y-4 p-4" aria-live="polite">
          {[
            ['Patient', rows(patients.data).filter((item) => item.id === form.patientId).map((item) => [item.firstName, item.lastName].filter(Boolean).join(' ') || item.uhid).join('') || 'Select a patient'],
            ['Doctor', rows(doctors.data).filter((item) => item.id === form.doctorId).map((item) => [item.firstName, item.lastName].filter(Boolean).join(' ') || item.name || item.specialization).join('') || 'Select a doctor'],
            ['Department', rows(departments.data).find((item) => item.id === form.departmentId)?.name || 'Select a department'],
            ['Appointment date', form.visitDate ? new Date(form.visitDate + 'T00:00:00').toLocaleDateString() : 'Select a date'],
            ['Available slot', form.scheduledStartAt ? new Date(form.scheduledStartAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : 'Select a time'],
            ['Appointment type', rows(types.data).find((item) => item.id === form.appointmentTypeId)?.name || 'Select a type'],
            ['Visit reason', form.reason.trim() || '?'],
          ].map(([label, value]) => <div key={label} className="border-b border-slate-100 pb-3 last:border-0 last:pb-0"><dt className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</dt><dd className="mt-1 break-words text-sm font-medium text-slate-900">{value}</dd></div>)}
        </dl>
      </Panel>
    </aside>
  </div>;
}
