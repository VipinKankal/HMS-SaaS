import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { opdService } from '../../../api/opd.api';
import { useSession } from '../../../shared/hooks/useSession';
import { DataTable, ErrorState, LoadingState, Panel } from '../components/ReceptionistUi';
import { inputClass } from '../../../shared/components/ui';

const rows = (value) => value?.content || value?.items || value || [];

export default function QueuePage() {
  const { selectedBranch } = useSession();
  const [search, setSearch] = useState('');
  const queue = useQuery({
    queryKey: ['opd', 'queue', selectedBranch],
    queryFn: () => opdService.getQueue({ branchId: selectedBranch, status: 'REGISTERED,WAITING,IN_CONSULTATION,COMPLETED', page: 0, size: 100 }),
    enabled: Boolean(selectedBranch),
    refetchInterval: 20_000,
  });
  const records = rows(queue.data);
  const visibleRecords = useMemo(() => {
    const term = search.trim().toLowerCase();
    if (!term) return records;
    return records.filter((record) => [record.visitNumber, record.status, record.patientName, record.patientMrn, record.patientId, record.doctorName]
      .some((value) => String(value || '').toLowerCase().includes(term)));
  }, [records, search]);

  return <Panel title="OPD Queue" description={`${visibleRecords.length} records · assigned branch · refreshes every 20 seconds`}>
    <div className="border-b border-slate-100 p-4">
      <label className="relative block max-w-xl"><span className="sr-only">Search queue</span><input className={inputClass} value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search patient, token, or status…" /></label>
    </div>
    {queue.isLoading ? <LoadingState /> : queue.isError ? <ErrorState message={queue.error.message} onRetry={queue.refetch} /> : !selectedBranch ? <ErrorState message="Select your assigned branch to view its queue." /> : <DataTable rows={visibleRecords} columns={[
      { label: 'Token', render: (record) => record.visitNumber || '—' },
      { label: 'Patient', render: (record) => record.patientName || record.patientMrn || (record.patientId ? 'Patient record' : '—') },
      { label: 'Doctor', render: (record) => record.doctorName || (record.doctorId ? 'Assigned doctor' : '—') },
      { label: 'Department', render: (record) => record.departmentName || '—' },
      { label: 'Status', key: 'status' },
      { label: 'Time', render: (record) => record.checkInAt ? new Date(record.checkInAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : '—' },
    ]} />}
  </Panel>;
}
