import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { appointmentService } from '../../../api/appointment.api';
import { patientService } from '../../../api/patient.api';
import { doctorService } from '../../../api/doctor.api';
import { masterService } from '../../../api/master.api';
import { DataTable, ErrorState, LoadingState, PageIntro, Panel } from '../components/ReceptionistUi';
import { inputClass } from '../../../shared/components/ui';

const rows = (value) => value?.content || value?.items || value || [];

export default function AppointmentsPage() {
  const client = useQueryClient();
  const [patientSearch, setPatientSearch] = useState('');
  const [form, setForm] = useState({ patientId: '', doctorId: '', departmentId: '', appointmentTypeId: '', scheduledStartAt: '', reason: '' });
  const patients = useQuery({ queryKey: ['appointment-patients', patientSearch], queryFn: () => patientService.list({ q: patientSearch, size: 10 }), enabled: patientSearch.length >= 2 });
  const doctors = useQuery({ queryKey: ['appointment-doctors'], queryFn: () => doctorService.list({ status: 'ACTIVE', size: 100 }) });
  const departments = useQuery({ queryKey: ['appointment-departments'], queryFn: () => masterService.departments({ status: 'ACTIVE', size: 100 }) });
  const types = useQuery({ queryKey: ['appointment-types'], queryFn: () => masterService.appointmentTypes({ status: 'ACTIVE', size: 100 }) });
  const appointments = useQuery({ queryKey: ['appointments'], queryFn: () => appointmentService.list({ page: 0, size: 50 }) });
  const book = useMutation({ mutationFn: appointmentService.create, onSuccess: () => client.invalidateQueries({ queryKey: ['appointments'] }) });
  const checkIn = useMutation({ mutationFn: appointmentService.checkIn, onSuccess: () => client.invalidateQueries({ queryKey: ['appointments'] }) });
  const set = (key, value) => setForm((old) => ({ ...old, [key]: value }));
  const submit = (event) => { event.preventDefault(); book.mutate({ ...form, scheduledStartAt: new Date(form.scheduledStartAt).toISOString() }); };

  return <div className="space-y-6">
    <PageIntro title="Appointments" description="Book using shared directory data. The server validates schedules, leave, blocks, conflicts and branch scope." />
    <Panel title="Book appointment" description="No available-slots endpoint exists; the chosen time is validated authoritatively on submission.">
      <form onSubmit={submit} className="grid gap-4 p-4 md:grid-cols-2">
        <label><span className="text-sm font-medium">Find patient *</span><input required value={patientSearch} onChange={(e) => { setPatientSearch(e.target.value); set('patientId', ''); }} className={inputClass} placeholder="Search name or MRN" />
          {rows(patients.data).length > 0 && <select required value={form.patientId} onChange={(e) => set('patientId', e.target.value)} className={inputClass}><option value="">Select verified patient</option>{rows(patients.data).map((p) => <option key={p.id} value={p.id}>{p.uhid} — {[p.firstName, p.lastName].filter(Boolean).join(' ')}</option>)}</select>}
        </label>
        <label><span className="text-sm font-medium">Department *</span><select required value={form.departmentId} onChange={(e) => set('departmentId', e.target.value)} className={inputClass}><option value="">Select department</option>{rows(departments.data).map((x) => <option key={x.id} value={x.id}>{x.name}</option>)}</select></label>
        <label><span className="text-sm font-medium">Doctor *</span><select required value={form.doctorId} onChange={(e) => set('doctorId', e.target.value)} className={inputClass}><option value="">Select doctor</option>{rows(doctors.data).map((x) => <option key={x.id} value={x.id}>{x.specialization || x.medicalRegistrationNumber || x.id}</option>)}</select></label>
        <label><span className="text-sm font-medium">Appointment type *</span><select required value={form.appointmentTypeId} onChange={(e) => set('appointmentTypeId', e.target.value)} className={inputClass}><option value="">Select type</option>{rows(types.data).map((x) => <option key={x.id} value={x.id}>{x.name}</option>)}</select></label>
        <label><span className="text-sm font-medium">Date and time *</span><input required type="datetime-local" value={form.scheduledStartAt} onChange={(e) => set('scheduledStartAt', e.target.value)} className={inputClass} /></label>
        <label><span className="text-sm font-medium">Administrative reason</span><input value={form.reason} onChange={(e) => set('reason', e.target.value)} className={inputClass} /></label>
        {book.isError && <div className="md:col-span-2"><ErrorState message={book.error.message} /></div>}
        {book.isSuccess && <p role="status" className="md:col-span-2 rounded bg-emerald-50 p-3 text-sm text-emerald-800">Appointment booked. The backend generated the canonical appointment number.</p>}
        <div className="md:col-span-2"><button disabled={book.isPending} className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{book.isPending ? 'Booking…' : 'Confirm booking'}</button></div>
      </form>
    </Panel>
    <Panel title="Appointment list">{appointments.isLoading ? <LoadingState /> : appointments.isError ? <ErrorState message={appointments.error.message} onRetry={appointments.refetch} /> : <DataTable rows={rows(appointments.data)} columns={[{ label: 'Appointment', key: 'appointmentNumber' }, { label: 'Start', render: (r) => r.scheduledStartAt && new Date(r.scheduledStartAt).toLocaleString() }, { label: 'Status', key: 'status' }, { label: 'Action', render: (r) => r.status === 'CONFIRMED' ? <button onClick={() => checkIn.mutate(r.id)} className="font-semibold text-blue-700">Check in</button> : '—' }]} />}</Panel>
  </div>;
}
