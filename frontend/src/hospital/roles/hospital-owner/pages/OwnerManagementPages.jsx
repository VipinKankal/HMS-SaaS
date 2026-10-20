import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Building2, CreditCard, FileBarChart, ShieldCheck, Stethoscope, Users } from 'lucide-react';
import {
  cancelOwnerPriceVersion,
  createOwnerPriceVersion,
  getOwnerAlerts,
  getOwnerDoctorMonitoring,
  getOwnerOpdIpdMonitoring,
  getOwnerOrganization,
  getOwnerPricingImpact,
  getOwnerPricingCatalog,
  getOwnerPriceVersions,
  getOwnerReports,
  getOwnerSubscriptions,
  listBranches,
  renewOwnerSubscription,
} from '../../../../services/owner';
import { getSession } from '../../../../lib/session';

const date = (value) => value ? new Date(value).toLocaleDateString() : '—';
const money = (value, currency = 'INR') => value == null ? '—' : new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(value);

function Page({ title, description, icon: Icon, children }) {
  return <div className="space-y-6"><div className="flex items-start gap-3"><span className="rounded-xl bg-blue-50 p-3 text-blue-700"><Icon size={24}/></span><div><h1 className="text-2xl font-bold text-slate-900">{title}</h1><p className="mt-1 text-sm text-slate-600">{description}</p></div></div>{children}</div>;
}

function LoadingOrError({ query, children }) {
  if (query.isLoading) return <p className="rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-500">Loading…</p>;
  if (query.isError) return <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800">{query.error?.message || 'Unable to load this page.'}<button className="ml-3 underline" onClick={() => query.refetch()}>Try again</button></div>;
  return typeof children === 'function' ? children() : children;
}

export function OwnerOrganizationPage() {
  const query = useQuery({ queryKey: ['owner', 'organization'], queryFn: getOwnerOrganization });
  return <Page title="My Organization" description="Organization profile and subscription scope." icon={Building2}><LoadingOrError query={query}>{() => { const item = query.data; return <div className="grid gap-4 sm:grid-cols-2"><section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm sm:col-span-2"><h2 className="text-lg font-semibold">{item?.organizationName}</h2><p className="mt-1 text-sm text-slate-500">{item?.organizationCode} · {item?.status}</p></section>{[['Owner', item?.ownerName], ['Owner email', item?.ownerEmail], ['Organization email', item?.organizationEmail], ['Company', item?.companyName], ['Branches', `${item?.activeBranchCount ?? 0} active of ${item?.branchCount ?? 0}`], ['Subscription model', item?.subscriptionModel], ['Currency', item?.currencyCode], ['Time zone', item?.timezone]].map(([label, value]) => <section className="rounded-xl border border-slate-200 bg-white p-4" key={label}><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p><p className="mt-1 break-words font-medium text-slate-900">{value || '—'}</p></section>)}</div>;}}</LoadingOrError></Page>;
}

export function OwnerSubscriptionsPage() {
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: ['owner', 'subscriptions'], queryFn: getOwnerSubscriptions });
  const renew = useMutation({ mutationFn: renewOwnerSubscription, onSuccess: () => queryClient.invalidateQueries({ queryKey: ['owner', 'subscriptions'] }) });
  return <Page title="Subscriptions" description="Branch-level plans, usage and renewal dates." icon={CreditCard}><LoadingOrError query={query}>{() => <div className="space-y-4">{(query.data || []).map((item) => <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm" key={item.subscriptionId}><div className="flex flex-wrap items-start justify-between gap-3"><div><h2 className="font-semibold text-slate-900">{item.branchName || 'Organization subscription'}</h2><p className="text-sm text-slate-500">{item.planName || 'Plan unavailable'} · {item.status}</p></div><button className="rounded-lg border border-blue-200 px-3 py-2 text-sm font-medium text-blue-700 disabled:opacity-50" disabled={renew.isPending} onClick={() => renew.mutate(item.subscriptionId)}>{renew.isPending ? 'Renewing…' : 'Renew'}</button></div><div className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-4"><p>Visits<strong className="block text-slate-900">{item.visitsConsumed} / {item.visitsAllowance}</strong></p><p>Remaining<strong className="block text-slate-900">{item.visitsRemaining}</strong></p><p>Renews<strong className="block text-slate-900">{date(item.renewalDate || item.currentPeriodEnd)}</strong></p><p>Price<strong className="block text-slate-900">{money(item.price, item.currencyCode)}</strong></p></div></section>)}{!query.data?.length && <p className="rounded-lg border border-slate-200 bg-white p-5 text-sm text-slate-500">No subscriptions are available for this organization.</p>}{renew.isError && <p className="text-sm text-red-700">{renew.error?.message || 'Unable to renew the subscription.'}</p>}</div>}</LoadingOrError></Page>;
}

export function OwnerPricingPage() {
  const client = useQueryClient();
  const [kind, setKind] = useState('LAB_TEST');
  const [branchId, setBranchId] = useState('');
  const [selected, setSelected] = useState(null);
  const [price, setPrice] = useState('');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [reason, setReason] = useState('');
  const [impact, setImpact] = useState(null);
  const branches = useQuery({ queryKey: ['owner', 'pricing-branches'], queryFn: () => listBranches({ page: 0, size: 100 }) });
  const query = useQuery({ queryKey: ['owner', 'pricing', kind, branchId], enabled: kind !== 'DOCTOR_FEE' || Boolean(branchId), queryFn: () => getOwnerPricingCatalog({ kind, ...(branchId ? { branchId } : {}) }) });
  const versions = useQuery({ queryKey: ['owner', 'pricing-versions', kind, selected?.serviceId, branchId], enabled: Boolean(selected), queryFn: () => getOwnerPriceVersions({ kind, serviceId: selected.serviceId, ...(branchId ? { branchId } : {}) }) });
  const save = useMutation({ mutationFn: () => createOwnerPriceVersion({ serviceKind: kind, serviceId: selected.serviceId, ...(branchId ? { branchId } : {}), price: Number(price), effectiveFrom: effectiveFrom ? new Date(effectiveFrom).toISOString() : undefined, changeReason: reason || undefined }), onSuccess: () => { client.invalidateQueries({ queryKey: ['owner', 'pricing'] }); client.invalidateQueries({ queryKey: ['owner', 'pricing-versions'] }); setPrice(''); setEffectiveFrom(''); setReason(''); } });
  const cancel = useMutation({ mutationFn: cancelOwnerPriceVersion, onSuccess: () => client.invalidateQueries({ queryKey: ['owner', 'pricing-versions'] }) });
  const loadImpact = async (id) => setImpact(await getOwnerPricingImpact(id));
  return <Page title="Service & Pricing" description="Every change creates an immutable price version; invoices retain their applied price." icon={CreditCard}>
    <div className="flex flex-wrap gap-3"><label className="text-sm font-medium">Catalog <select className="ml-2 rounded border border-slate-300 p-2" value={kind} onChange={(event) => { setKind(event.target.value); setSelected(null); }}><option value="DOCTOR_FEE">Doctor consultations</option><option value="LAB_TEST">Lab tests</option><option value="RADIOLOGY_PROCEDURE">Radiology procedures</option></select></label>{kind === 'DOCTOR_FEE' && <label className="text-sm font-medium">Branch <select required className="ml-2 rounded border border-slate-300 p-2" value={branchId} onChange={(event) => { setBranchId(event.target.value); setSelected(null); }}><option value="">Select branch</option>{(branches.data?.content || []).map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>}</div>
    {kind === 'DOCTOR_FEE' && !branchId && <p className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800">Select a branch to view and manage its consultation fees.</p>}
    <LoadingOrError query={query}>{() => <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white"><table className="min-w-full text-left text-sm"><thead className="bg-slate-50 text-xs uppercase text-slate-500"><tr><th className="p-3">Code</th><th className="p-3">Service</th><th className="p-3">Status</th><th className="p-3">Current price</th><th className="p-3">Effective from</th><th className="p-3" /></tr></thead><tbody>{(query.data?.items || []).map((item) => <tr className="border-t border-slate-100" key={item.serviceId}><td className="p-3">{item.code || '—'}</td><td className="p-3 font-medium">{item.name}</td><td className="p-3">{item.status}</td><td className="p-3">{money(item.currentPrice, query.data?.currencyCode)}</td><td className="p-3">{date(item.priceEffectiveFrom)}</td><td className="p-3"><button onClick={() => setSelected(item)} className="text-blue-700 underline">Manage</button></td></tr>)}</tbody></table>{!query.data?.items?.length && <p className="p-5 text-sm text-slate-500">No services found in this catalog.</p>}</div>}</LoadingOrError>
    {selected && <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"><h2 className="font-semibold">{selected.name}: price versions</h2><form className="mt-4 grid gap-3 sm:grid-cols-3" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}><input required min="0" step="0.01" value={price} onChange={(e) => setPrice(e.target.value)} placeholder="New price" type="number" className="rounded border p-2" /><input value={effectiveFrom} onChange={(e) => setEffectiveFrom(e.target.value)} type="datetime-local" className="rounded border p-2" /><input value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Reason (optional)" className="rounded border p-2" /><button disabled={save.isPending} className="sm:col-span-3 rounded bg-blue-600 px-3 py-2 text-sm font-semibold text-white disabled:opacity-50">{save.isPending ? 'Saving…' : 'Save immutable price version'}</button></form>{save.isError && <p className="mt-2 text-sm text-red-700">{save.error?.message || 'Could not save price version.'}</p>}<LoadingOrError query={versions}>{() => <div className="mt-4 space-y-2">{(versions.data || []).map((version) => <div className="flex flex-wrap justify-between gap-2 rounded border p-3 text-sm" key={version.versionId}><span>{money(version.price, version.currencyCode)} · {version.status} · {date(version.effectiveFrom)}</span><span className="flex gap-3"><button onClick={() => loadImpact(version.versionId)} className="text-blue-700 underline">Impact</button>{version.status === 'SCHEDULED' && <button onClick={() => cancel.mutate(version.versionId)} className="text-red-700 underline">Cancel</button>}</span></div>)}{!versions.data?.length && <p className="text-sm text-slate-500">No version history yet.</p>}</div>}</LoadingOrError>{impact && <pre className="mt-4 overflow-auto rounded bg-slate-50 p-3 text-xs">{JSON.stringify(impact, null, 2)}</pre>}</section>}
  </Page>;
}

export function OwnerReportsPage() {
  const [range, setRange] = useState({ periodStart: '', periodEnd: '' });
  const query = useQuery({ queryKey: ['owner', 'reports', range], queryFn: () => getOwnerReports({ ...(range.periodStart ? { periodStart: range.periodStart } : {}), ...(range.periodEnd ? { periodEnd: range.periodEnd } : {}) }) });
  return <Page title="Reports & Analytics" description="Organization performance and branch comparisons from persisted operational records." icon={FileBarChart}><form className="flex flex-wrap gap-2" onSubmit={(e) => e.preventDefault()}><input type="date" value={range.periodStart} onChange={(e) => setRange((v) => ({ ...v, periodStart: e.target.value }))} className="rounded border p-2 text-sm" /><input type="date" value={range.periodEnd} onChange={(e) => setRange((v) => ({ ...v, periodEnd: e.target.value }))} className="rounded border p-2 text-sm" /></form><LoadingOrError query={query}>{() => { const d = query.data || {}; return <div className="space-y-4"><div className="grid gap-3 sm:grid-cols-4">{[['Visits', d.totalPatientVisits], ['Consultations', d.totalConsultations], ['Revenue', money(d.totalRevenue, d.currencyCode)], ['Subscription use', `${d.subscriptionUtilizationPercent ?? 0}%`]].map(([l, v]) => <section key={l} className="rounded border bg-white p-4"><p className="text-xs text-slate-500">{l}</p><p className="mt-1 text-xl font-bold">{v}</p></section>)}</div><div className="overflow-x-auto rounded border bg-white"><table className="min-w-full text-sm"><thead className="bg-slate-50"><tr><th className="p-3 text-left">Branch</th><th className="p-3">Visits</th><th className="p-3">Consultations</th><th className="p-3">Revenue</th></tr></thead><tbody>{(d.branchComparisons || []).map((r) => <tr key={r.branchId} className="border-t"><td className="p-3">{r.branchName}</td><td className="p-3 text-center">{r.visits}</td><td className="p-3 text-center">{r.consultations}</td><td className="p-3 text-center">{money(r.revenue, d.currencyCode)}</td></tr>)}</tbody></table></div></div>;}}</LoadingOrError></Page>;
}

export function OwnerAlertsPage() {
  const query = useQuery({ queryKey: ['owner', 'alerts'], queryFn: getOwnerAlerts });
  return <Page title="Alerts & Notifications" description="Subscription, payment and operational alerts for your organization." icon={ShieldCheck}><LoadingOrError query={query}>{() => <div className="space-y-3">{(query.data?.alerts || []).map((a) => <section key={a.id} className="rounded-xl border border-slate-200 bg-white p-4"><div className="flex justify-between gap-3"><div><h2 className="font-semibold">{a.title}</h2><p className="mt-1 text-sm text-slate-600">{a.message}</p></div><span className="text-xs font-semibold text-slate-500">{a.severity}</span></div><p className="mt-2 text-xs text-slate-400">{date(a.createdAt)}</p></section>)}{!query.data?.alerts?.length && <p className="rounded border bg-white p-5 text-sm text-slate-500">No active alerts.</p>}</div>}</LoadingOrError></Page>;
}

export function OwnerProfileSecurityPage() {
  const { auth } = getSession(); const user = auth?.user || {};
  return <Page title="Profile & Security" description="Your authenticated account and session controls." icon={ShieldCheck}><div className="grid gap-4 sm:grid-cols-2"><section className="rounded-xl border bg-white p-5"><p className="text-xs text-slate-500">Signed in as</p><p className="mt-1 font-semibold">{[user.firstName, user.lastName].filter(Boolean).join(' ') || user.email || 'Hospital Owner'}</p><p className="text-sm text-slate-500">{user.email}</p></section><section className="rounded-xl border bg-white p-5"><p className="font-semibold">Password & sessions</p><p className="mt-1 text-sm text-slate-600">Use “Forgot password” from the sign-in page to reset your password. Signing out terminates this local session.</p></section></div></Page>;
}

export function OwnerOpdIpdMonitoringPage() {
  const query = useQuery({ queryKey: ['owner', 'monitoring', 'opd-ipd'], queryFn: getOwnerOpdIpdMonitoring });
  return <Page title="OPD & IPD Monitoring" description="View-only operational snapshot across the organization." icon={Stethoscope}><LoadingOrError query={query}>{() => { const data = query.data || {}; const opd = data.opd || {}; const ipd = data.ipd || {}; return <div className="grid gap-4 lg:grid-cols-2"><MonitorCard title="OPD today" values={[['Registered', opd.registered], ['Waiting', opd.waiting], ['In consultation', opd.inConsultation], ['Completed', opd.completedToday]]}/><MonitorCard title="IPD today" values={[['Active admissions', ipd.activeAdmissions], ['Admitted', ipd.admittedToday], ['Discharged', ipd.dischargedToday], ['Bed occupancy', `${ipd.occupiedBeds ?? 0} / ${ipd.totalBeds ?? 0}`]]}/></div>;}}</LoadingOrError></Page>;
}

export function OwnerDoctorMonitoringPage() {
  const query = useQuery({ queryKey: ['owner', 'monitoring', 'doctors'], queryFn: getOwnerDoctorMonitoring });
  return <Page title="Doctor Monitoring" description="View-only daily workload and queue status." icon={Users}><LoadingOrError query={query}>{() => <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white"><table className="min-w-full text-left text-sm"><thead className="bg-slate-50 text-xs uppercase text-slate-500"><tr><th className="p-3">Doctor</th><th className="p-3">Specialization</th><th className="p-3">Appointments</th><th className="p-3">Open queue</th><th className="p-3">Completed</th><th className="p-3">Admissions</th></tr></thead><tbody>{(query.data?.doctors || []).map((doctor) => <tr className="border-t border-slate-100" key={doctor.doctorId}><td className="p-3 font-medium">{doctor.name}<span className="block text-xs font-normal text-slate-500">{doctor.email}</span></td><td className="p-3">{doctor.specialization || '—'}</td><td className="p-3">{doctor.appointmentsToday}</td><td className="p-3">{doctor.openQueueToday}</td><td className="p-3">{doctor.completedToday}</td><td className="p-3">{doctor.activeAdmissions}</td></tr>)}</tbody></table>{!query.data?.doctors?.length && <p className="p-5 text-sm text-slate-500">No doctor monitoring records are available.</p>}</div>}</LoadingOrError></Page>;
}

function MonitorCard({ title, values }) { return <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"><h2 className="font-semibold text-slate-900">{title}</h2><dl className="mt-4 grid grid-cols-2 gap-4">{values.map(([label, value]) => <div key={label}><dt className="text-xs uppercase tracking-wide text-slate-500">{label}</dt><dd className="mt-1 text-xl font-bold text-slate-900">{value ?? 0}</dd></div>)}</dl></section>; }
