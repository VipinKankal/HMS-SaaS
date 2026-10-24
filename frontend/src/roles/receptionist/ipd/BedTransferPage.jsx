import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { receptionistService } from '../../../api/receptionist.api';
import { DataTable, ErrorState, LoadingState, PageIntro, Panel } from '../components/ReceptionistUi';
import { inputClass } from '../../../shared/components/ui';

const pageRows = (data) => data?.content || [];

export default function BedTransferPage() {
  const client = useQueryClient();
  const [form, setForm] = useState({ admissionId: '', toBedId: '', reason: '' });
  const admissions = useQuery({ queryKey: ['receptionist', 'ipd', 'transfer-admissions'], queryFn: () => receptionistService.canonicalAdmissions({ status: 'ADMITTED', page: 0, size: 100 }) });
  const beds = useQuery({ queryKey: ['receptionist', 'ipd', 'available-beds'], queryFn: () => receptionistService.beds({ status: 'AVAILABLE', page: 0, size: 100 }) });
  const requests = useQuery({ queryKey: ['receptionist', 'bed-transfers'], queryFn: () => receptionistService.transfers({ page: 0, size: 50 }) });
  const create = useMutation({ mutationFn: receptionistService.createTransfer, onSuccess: () => { setForm({ admissionId: '', toBedId: '', reason: '' }); client.invalidateQueries({ queryKey: ['receptionist', 'bed-transfers'] }); } });
  const submit = (event) => { event.preventDefault(); create.mutate(form); };
  return <div className="space-y-6"><PageIntro title="Patient transfer / bed change" description="Submit an authorized branch transfer request. A privileged user must approve it before any bed changes."/>
    <Panel title="Request a transfer"><form onSubmit={submit} className="grid gap-4 p-4 md:grid-cols-3">
      <label className="text-sm font-medium">Active admission<select required className={inputClass} value={form.admissionId} onChange={(event) => setForm({ ...form, admissionId: event.target.value })}><option value="">Select admission</option>{pageRows(admissions.data).map((row) => <option key={row.id} value={row.id}>{row.admissionNumber || 'Admission'} · {row.status}</option>)}</select></label>
      <label className="text-sm font-medium">Available destination bed<select required className={inputClass} value={form.toBedId} onChange={(event) => setForm({ ...form, toBedId: event.target.value })}><option value="">Select bed</option>{pageRows(beds.data).map((row) => <option key={row.id} value={row.id}>{row.bedNumber} · {row.bedType || 'Bed'}</option>)}</select></label>
      <label className="text-sm font-medium">Reason<textarea required maxLength={1000} className={inputClass} value={form.reason} onChange={(event) => setForm({ ...form, reason: event.target.value })}/></label>
      {(admissions.isError || beds.isError) && <div className="md:col-span-3"><ErrorState message={admissions.error?.message || beds.error?.message} onRetry={() => { admissions.refetch(); beds.refetch(); }}/></div>}
      {create.isError && <div className="md:col-span-3"><ErrorState message={create.error.message}/></div>}{create.isSuccess && <p role="status" className="md:col-span-3 text-sm text-emerald-700">Transfer request submitted. Bed assignments remain unchanged until approval.</p>}
      <button className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50" disabled={create.isPending || admissions.isLoading || beds.isLoading}>{create.isPending ? 'Submitting…' : 'Submit transfer request'}</button>
    </form></Panel>
    <Panel title="Transfer requests">{requests.isLoading ? <LoadingState/> : requests.isError ? <ErrorState message={requests.error.message} onRetry={requests.refetch}/> : <DataTable rows={pageRows(requests.data)} empty="No transfer requests for this branch." columns={[{ label: 'Admission', render: () => 'Admission record' }, { label: 'From bed', render: () => 'Current bed' }, { label: 'To bed', render: () => 'Requested bed' }, { label: 'Reason', key: 'transferReason' }, { label: 'Status', key: 'status' }, { label: 'Requested', render: (row) => row.requestedAt ? new Date(row.requestedAt).toLocaleString() : '—' }]}/>}</Panel>
  </div>;
}
