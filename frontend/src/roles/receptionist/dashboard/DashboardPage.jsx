import { useMemo } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Activity, BedDouble, CalendarDays, CheckCircle2, Clock3, ListTodo, UserRoundCheck } from 'lucide-react';
import { receptionistService } from '../../../api/receptionist.api';
import { opdService } from '../../../api/opd.api';
import { useSession } from '../../../shared/hooks/useSession';
import { ActionLink, DataTable, ErrorState, LoadingState, Panel } from '../components/ReceptionistUi';
import { Stat } from '../../../shared/components/ui';

const rows = (value) => value?.content || value?.items || value || [];

export default function DashboardPage() {
  const { selectedBranch } = useSession();
  const dashboard = useQuery({ queryKey: ['receptionist', 'dashboard'], queryFn: receptionistService.dashboard, refetchInterval: 30_000 });
  const queue = useQuery({
    queryKey: ['opd', 'queue', selectedBranch],
    queryFn: () => opdService.getQueue({ branchId: selectedBranch, status: 'REGISTERED,WAITING,IN_CONSULTATION,COMPLETED', page: 0, size: 100 }),
    enabled: Boolean(selectedBranch),
    refetchInterval: 20_000,
  });

  const d = dashboard.data;
  const arrivals = rows(d?.todayArrivals);
  const queueRows = useMemo(() => {
    const visits = rows(queue.data);
    return visits.map((visit) => {
      const appointment = arrivals.find((item) => item.appointmentId === visit.appointmentId);
      return { ...visit, patientName: appointment?.patientName, doctorName: appointment?.doctorName, token: visit.visitNumber || appointment?.token };
    });
  }, [queue.data, arrivals]);

  if (dashboard.isLoading) return <LoadingState label="Loading receptionist dashboard…" />;
  if (dashboard.isError) return <ErrorState message={dashboard.error.message} onRetry={dashboard.refetch} />;

  const stats = [
    ['Today’s appointments', d.todayAppointments, CalendarDays, 'blue'],
    ['Waiting patients', d.waitingPatients, Clock3, 'amber'],
    ['Checked in', d.checkedInPatients, CheckCircle2, 'emerald'],
    ['Pending admissions', d.pendingAdmissionRequests, BedDouble, 'white'],
    ['Available beds', d.availableBeds, UserRoundCheck, 'white'],
    ['Pending tasks', d.pendingTasks, ListTodo, 'white'],
  ];

  return <div className="space-y-4">
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-6">{stats.map(([label, value, icon, tone]) => <Stat key={label} label={label} value={value ?? 0} icon={icon} tone={tone} />)}</div>

    <div className="grid gap-4 xl:grid-cols-5">
      <Panel className="xl:col-span-3" title="Live Patient Queue" description="Active OPD visits · assigned branch">
        {queue.isLoading ? <LoadingState /> : queue.isError ? <ErrorState message={queue.error.message} onRetry={queue.refetch} /> : <DataTable rows={queueRows.slice(0, 6)} empty="No active queue records for this branch." columns={[
          { label: 'Token', render: (item) => item.token || '—' },
          { label: 'Patient', render: (item) => item.patientName || item.patientId ? (item.patientName || 'Patient record') : '—' },
          { label: 'Doctor', render: (item) => item.doctorName || (item.doctorId ? 'Assigned doctor' : '—') },
          { label: 'Status', key: 'status' },
          { label: 'Actions', render: () => <Link to="/receptionist/queue/live-queue" className="font-semibold text-blue-700">Open →</Link> },
        ]} />}
        <div className="border-t border-slate-100 px-4 py-3"><Link to="/receptionist/queue/live-queue" className="text-sm font-semibold text-blue-700">View all queue →</Link></div>
      </Panel>

      <Panel className="xl:col-span-2" title="Today’s Appointments" description="Assigned branch schedule">
        <DataTable rows={arrivals.slice(0, 6)} empty="No appointments scheduled today." columns={[
          { label: 'Time', render: (item) => item.appointmentTime ? new Date(item.appointmentTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : '—' },
          { label: 'Patient', render: (item) => item.patientName || item.uhid || '—' },
          { label: 'Status', key: 'status' },
        ]} />
        <div className="border-t border-slate-100 px-4 py-3"><Link to="/receptionist/appointments/appointment-list" className="text-sm font-semibold text-blue-700">Open appointments →</Link></div>
      </Panel>
    </div>

    <div className="grid gap-4 xl:grid-cols-5">
      <Panel className="xl:col-span-3" title="Quick Actions"><div className="grid gap-2 p-4 sm:grid-cols-2 lg:grid-cols-3">
        <ActionLink to="/receptionist/registration/new-patient">New registration</ActionLink>
        <ActionLink to="/receptionist/appointments/book-appointment" className="bg-blue-50 text-blue-800 hover:bg-blue-100">Book appointment</ActionLink>
        <ActionLink to="/receptionist/queue/live-queue" className="bg-blue-50 text-blue-800 hover:bg-blue-100"><Activity size={15}/> Live queue</ActionLink>
        <ActionLink to="/receptionist/ipd/new-admission" className="bg-blue-50 text-blue-800 hover:bg-blue-100">IPD admission</ActionLink>
        <ActionLink to="/receptionist/tasks/shift-handover" className="bg-blue-50 text-blue-800 hover:bg-blue-100">Shift handover</ActionLink>
      </div></Panel>

      <Panel className="xl:col-span-2" title="IPD Bed Status" description="Live branch counts">
        <div className="grid grid-cols-2 gap-3 p-4"><div className="rounded-lg bg-slate-50 p-3"><span className="text-xs text-slate-500">Available beds</span><strong className="mt-1 block text-xl text-slate-900">{d.availableBeds ?? 0}</strong></div><div className="rounded-lg bg-slate-50 p-3"><span className="text-xs text-slate-500">Active admissions</span><strong className="mt-1 block text-xl text-slate-900">{d.activeAdmissions ?? 0}</strong></div><div className="rounded-lg bg-slate-50 p-3"><span className="text-xs text-slate-500">Pending admissions</span><strong className="mt-1 block text-xl text-slate-900">{d.pendingAdmissionRequests ?? 0}</strong></div><div className="rounded-lg bg-slate-50 p-3"><span className="text-xs text-slate-500">Pending discharges</span><strong className="mt-1 block text-xl text-slate-900">{d.pendingDischargeClearances ?? 0}</strong></div></div>
        <div className="border-t border-slate-100 px-4 py-3"><Link to="/receptionist/ipd/bed-board" className="text-sm font-semibold text-blue-700">Open Bed Board →</Link></div>
      </Panel>
    </div>
  </div>;
}
