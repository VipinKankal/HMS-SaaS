import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ChevronLeft, ChevronRight, RefreshCw, Search, ShieldCheck } from 'lucide-react';
import { getStaffDirectory } from '../../../../services/owner';

const statusStyle = (status) => ({
  ACTIVE: 'border-emerald-200 bg-emerald-50 text-emerald-700',
  PENDING_ACTIVATION: 'border-amber-200 bg-amber-50 text-amber-700',
  SUSPENDED: 'border-orange-200 bg-orange-50 text-orange-700',
}[status] || 'border-slate-200 bg-slate-50 text-slate-600');

/** Hospital owners may view their branch administrators but cannot manage staff here. */
export default function OwnerHospitalAdmins() {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const size = 10;
  const directory = useQuery({
    queryKey: ['owner', 'hospital-admins', page, search],
    queryFn: () => getStaffDirectory({ page, size, roleCode: 'HOSPITAL_ADMIN', query: search || undefined }),
  });
  const data = directory.data;
  const rows = data?.content || [];
  const totalPages = Math.max(1, data?.totalPages || 1);

  return <div>
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div><h1 className="text-2xl font-bold text-slate-900">Hospital Admins</h1><p className="mt-1 text-sm text-slate-500">View Hospital Admin accounts assigned to your organization&apos;s branches.</p></div>
      <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-600"><ShieldCheck size={14}/> VIEW ONLY</span>
    </div>
    <div className="mt-6 flex max-w-md items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 shadow-sm"><Search size={16} className="text-slate-400" /><input value={search} onChange={(event) => { setSearch(event.target.value); setPage(0); }} placeholder="Search Hospital Admins" className="w-full bg-transparent text-sm focus:outline-none" /><button onClick={() => directory.refetch()} aria-label="Refresh" className="p-1 text-slate-400"><RefreshCw size={16} className={directory.isFetching ? 'animate-spin' : ''} /></button></div>
    <section className="mt-4 overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">{directory.isLoading && <p className="p-5 text-sm text-slate-500">Loading Hospital Admins…</p>}{directory.isError && <p className="p-5 text-sm text-red-700">Unable to load Hospital Admins.</p>}{!directory.isLoading && !directory.isError && !rows.length && <p className="p-5 text-sm text-slate-500">No Hospital Admins found.</p>}{Boolean(rows.length) && <div className="overflow-x-auto"><table className="min-w-full text-left text-sm"><thead className="bg-slate-50 text-xs uppercase text-slate-500"><tr><th className="p-3">Hospital Admin</th><th className="p-3">Assigned Branches</th><th className="p-3">Account</th></tr></thead><tbody>{rows.map((admin) => <tr key={admin.id} className="border-t"><td className="p-3"><p className="font-medium text-slate-900">{admin.firstName} {admin.lastName}</p><p className="text-xs text-slate-500">{admin.email}</p></td><td className="p-3 text-slate-700">{admin.branchIds?.length || 0}</td><td className="p-3"><span className={`inline-flex rounded-full border px-2 py-0.5 text-xs font-medium ${statusStyle(admin.accountStatus)}`}>{(admin.accountStatus || 'UNKNOWN').replaceAll('_', ' ')}</span></td></tr>)}</tbody></table></div>}</section>
    {totalPages > 1 && <div className="mt-4 flex items-center justify-between text-sm"><span>Page {page + 1} of {totalPages}</span><div className="flex gap-2"><button disabled={!page} onClick={() => setPage((value) => value - 1)} className="rounded border p-1 disabled:opacity-40"><ChevronLeft size={16} /></button><button disabled={page >= totalPages - 1} onClick={() => setPage((value) => value + 1)} className="rounded border p-1 disabled:opacity-40"><ChevronRight size={16} /></button></div></div>}
  </div>;
}
