import { useQuery } from '@tanstack/react-query';
import { Link, Navigate } from 'react-router-dom';
import { apiClient, unwrapApiResponse } from '../lib/axios';
import { useSession } from '../hooks/useSession';
import { roleConfig } from '../layouts/RoleWorkspaceLayout';

const HOME_SOURCES = {
  owner: [['Organization', '/owner/organization'], ['Subscriptions', '/owner/subscriptions'], ['Alerts', '/owner/alerts']],
  admin: [['Staff overview', '/staff/dashboard'], ['Staff directory', '/staff/directory'], ['Pending invitations', '/staff/invitations']],
  receptionist: [['Reception activity', '/receptionist/dashboard'], ['Reception worklist', '/receptionist/worklist'], ['Reception tasks', '/receptionist-tasks']],
  doctor: [['Appointment schedule', '/appointments'], ['OPD queue', '/opd-queue']],
  laboratory: [['Assigned lab orders', '/lab-orders'], ['Samples', '/lab/samples']],
  radiology: [['Imaging orders', '/radiology/orders'], ['Imaging studies', '/radiology/studies']],
  accountant: [['Patient invoices', '/patient-bills'], ['Patient payments', '/patient-payments'], ['Patient refunds', '/patient-refunds']],
};

function countOf(value) {
  if (Array.isArray(value)) return value.length;
  if (Array.isArray(value?.content)) return value.content.length;
  if (typeof value?.totalElements === 'number') return value.totalElements;
  if (typeof value?.total === 'number') return value.total;
  return null;
}

export default function RoleWorkspaceHome({ roleKey }) {
  const { roles } = useSession();
  const config = roleConfig(roleKey);
  const sources = HOME_SOURCES[roleKey] || [];
  const query = useQuery({
    queryKey: ['role-workspace', roleKey],
    queryFn: async () => Promise.all(sources.map(async ([label, url]) => {
      try { return { label, url, data: unwrapApiResponse(await apiClient.get(url, { params: { page: 0, size: 20 } })) }; }
      catch (error) { return { label, url, error }; }
    })),
    enabled: Boolean(config && roles.includes(config.role)),
    staleTime: 30_000,
  });
  if (!config || !roles.includes(config.role)) return <Navigate to="/access-denied" replace />;
  const results = query.data || [];
  return <section aria-labelledby="role-workspace-heading">
    <div className="mb-6 flex flex-wrap items-end justify-between gap-4"><div><p className="text-sm font-semibold uppercase tracking-wide text-[#2C496A]">{config.label}</p><h1 id="role-workspace-heading" className="mt-1 text-3xl font-bold text-slate-900">Today’s workspace</h1><p className="mt-2 text-slate-600">Live records are loaded only from services your account is allowed to use.</p></div><button type="button" onClick={() => query.refetch()} className="rounded-lg bg-[#17283F] px-4 py-2 text-sm font-semibold text-white hover:bg-[#2C496A]" disabled={query.isFetching}>{query.isFetching ? 'Refreshing…' : 'Refresh'}</button></div>
    {query.isError && <div role="alert" className="mb-4 rounded-lg border border-red-200 bg-red-50 p-4 text-red-800">The workspace could not load. Your session remains active; retry when the backend is available.</div>}
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
      {sources.map(([label, url]) => { const result = results.find((item) => item.url === url); const count = countOf(result?.data); return <article key={url} className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200"><p className="text-sm font-medium text-slate-600">{label}</p>{query.isLoading ? <div className="mt-3 h-9 w-16 animate-pulse rounded bg-slate-200" /> : result?.error ? <p className="mt-3 text-sm text-amber-700">Unavailable for this account</p> : <p className="mt-2 text-3xl font-bold text-slate-900">{count ?? 'Live'}</p>}<p className="mt-3 text-xs text-slate-500">{result?.error ? 'The server did not authorize or provide this resource.' : `Source: GET /api/v1${url}`}</p></article>; })}
    </div>
    <section className="mt-7 rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200"><h2 className="text-lg font-bold text-slate-900">Authorized workflows</h2><div className="mt-4 flex flex-wrap gap-3">{config.items.slice(1).map(([label, href]) => <Link key={href + label} to={href} className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium text-[#17283F] hover:bg-slate-50">{label}</Link>)}</div></section>
  </section>;
}
