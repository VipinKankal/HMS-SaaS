import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useLocation } from 'react-router-dom';
import { Search } from 'lucide-react';
import { patientService } from '../../../api/patient.api';
import { masterService } from '../../../api/master.api';
import { ActionLink, ErrorState, LoadingState, Panel } from '../components/ReceptionistUi';

export default function PatientsPage() {
  const location = useLocation();
  const [search, setSearch] = useState(() => location.state?.search || '');
  const [page, setPage] = useState(0);
  const pageSize = 25;
  const query = useQuery({ queryKey: ['patients', { search, page, pageSize }], queryFn: () => patientService.receptionistDirectory({ q: search, page, size: pageSize }) });
  const genders = useQuery({ queryKey: ['gender-masters'], queryFn: () => masterService.genders({ size: 100 }) });
  const rows = query.data?.content || [];
  const totalElements = query.data?.totalElements ?? 0;
  const totalPages = query.data?.totalPages ?? 0;
  const genderRows = genders.data?.content || genders.data || [];
  const genderNames = new Map(genderRows.map((gender) => [gender.id, gender.name || gender.code]));
  return <div className="space-y-4">
    <Panel className="overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 px-4 py-3">
        <div><h2 className="text-sm font-semibold text-slate-900">Patient Records</h2><p className="mt-0.5 text-xs text-slate-500">{query.isLoading ? 'Loading branch records…' : `${totalElements} ${totalElements === 1 ? 'record' : 'records'} · Branch scoped`}</p></div>
        <ActionLink to="/receptionist/registration/new-patient" className="px-3 py-1.5">Register patient</ActionLink>
      </div>
      <div className="border-b border-slate-100 p-3">
        <label className="flex max-w-xl items-center gap-2 rounded-lg border border-slate-300 bg-white px-3"><Search size={15} className="shrink-0 text-slate-400"/><input aria-label="Search patients" value={search} onChange={(event) => { setSearch(event.target.value); setPage(0); }} placeholder="Search patient, UHID, token..." className="w-full py-2 text-sm outline-none"/></label>
      </div>
      {query.isLoading ? <div className="p-4"><LoadingState label="Loading patient records…"/></div> : query.isError ? <div className="p-4"><ErrorState message={query.error.message} onRetry={query.refetch}/></div> : <>
        <div className="overflow-x-auto">
          <table className="min-w-full text-left text-sm">
            <thead className="border-b border-slate-100 bg-slate-50 text-xs text-slate-500"><tr>{['UHID','Patient','Age','Gender','Phone','Status','Actions'].map((label)=><th key={label} className="whitespace-nowrap px-4 py-2.5 font-semibold">{label}</th>)}</tr></thead>
            <tbody className="divide-y divide-slate-100">
              {rows.map((row) => <tr key={row.id} className="text-slate-700">
                <td className="whitespace-nowrap px-4 py-2.5">{row.uhid || '—'}</td>
                <td className="whitespace-nowrap px-4 py-2.5"><Link className="font-semibold text-blue-700 hover:underline" to="/receptionist/patients/patient-profile" state={{ patientId: row.id }}>{[row.firstName, row.middleName, row.lastName].filter(Boolean).join(' ') || 'Unnamed patient'}</Link></td>
                <td className="whitespace-nowrap px-4 py-2.5">{ageFromDob(row.dateOfBirth) ?? '—'}</td>
                <td className="whitespace-nowrap px-4 py-2.5">{genderNames.get(row.genderId) || '—'}</td>
                <td className="whitespace-nowrap px-4 py-2.5">{row.phone || '—'}</td>
                <td className="whitespace-nowrap px-4 py-2.5"><span className={`rounded-full px-2 py-1 text-xs font-medium ${row.status === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-600'}`}>{row.status || '—'}</span></td>
                <td className="whitespace-nowrap px-4 py-2.5"><Link className="font-semibold text-blue-700 hover:underline" to="/receptionist/patients/patient-profile" state={{ patientId: row.id }}>View →</Link></td>
              </tr>)}
              {!rows.length && <tr><td colSpan={7} className="px-4 py-12 text-center text-sm text-slate-500">{search ? 'No matching patients found.' : 'No patient records found for this branch.'}</td></tr>}
            </tbody>
          </table>
        </div>
        <div className="flex items-center justify-between border-t border-slate-100 px-4 py-3 text-xs text-slate-500"><span>Page {totalPages ? page + 1 : 0} of {totalPages}</span><div className="flex gap-2"><button type="button" onClick={() => setPage((value) => Math.max(0, value - 1))} disabled={page === 0} className="rounded-md border border-slate-200 px-3 py-1.5 disabled:opacity-40">Previous</button><button type="button" onClick={() => setPage((value) => Math.min(totalPages - 1, value + 1))} disabled={page + 1 >= totalPages} className="rounded-md border border-slate-200 px-3 py-1.5 disabled:opacity-40">Next</button></div></div>
      </>}
    </Panel>
  </div>;
}

function ageFromDob(dateOfBirth) {
  if (!dateOfBirth) return null;
  const birth = new Date(`${dateOfBirth}T00:00:00`);
  if (Number.isNaN(birth.getTime())) return null;
  const today = new Date();
  let age = today.getFullYear() - birth.getFullYear();
  if (today.getMonth() < birth.getMonth() || (today.getMonth() === birth.getMonth() && today.getDate() < birth.getDate())) age -= 1;
  return age >= 0 ? age : null;
}
