import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Building2, CreditCard, FileBarChart, ShieldCheck, Stethoscope, Users } from 'lucide-react';
import {
  cancelOwnerPriceVersion,
  createOwnerPriceVersion,
  createOwnerPriceVersionsBulk,
  getStaffDirectory,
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
import { listDepartments } from '../../../../services/staff';
import { getSession } from '../../../../lib/session';

const date = (value) => (value ? new Date(value).toLocaleDateString() : '—');
const money = (value, currency = 'INR') =>
  value == null
    ? '—'
    : new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(value);

function Page({ title, description, icon: Icon, children }) {
  return (
    <div className="space-y-6">
      <div className="flex items-start gap-3">
        <span className="rounded-xl bg-blue-50 p-3 text-blue-700">
          <Icon size={24} />
        </span>
        <div>
          <h1 className="text-2xl font-bold text-slate-900">{title}</h1>
          <p className="mt-1 text-sm text-slate-600">{description}</p>
        </div>
      </div>
      {children}
    </div>
  );
}

function LoadingOrError({ query, children }) {
  if (query.isLoading)
    return (
      <p className="rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-500">
        Loading…
      </p>
    );
  if (query.isError)
    return (
      <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800">
        {query.error?.message || 'Unable to load this page.'}
        <button className="ml-3 underline" onClick={() => query.refetch()}>
          Try again
        </button>
      </div>
    );
  return typeof children === 'function' ? children() : children;
}

export function OwnerOrganizationPage() {
  const query = useQuery({ queryKey: ['owner', 'organization'], queryFn: getOwnerOrganization });
  return (
    <Page
      title="My Organization"
      description="Organization profile and subscription scope."
      icon={Building2}
    >
      <LoadingOrError query={query}>
        {() => {
          const item = query.data;
          return (
            <div className="grid gap-4 sm:grid-cols-2">
              <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm sm:col-span-2">
                <h2 className="text-lg font-semibold">{item?.organizationName}</h2>
                <p className="mt-1 text-sm text-slate-500">
                  {item?.organizationCode} · {item?.status}
                </p>
              </section>
              {[
                ['Owner', item?.ownerName],
                ['Owner email', item?.ownerEmail],
                ['Organization email', item?.organizationEmail],
                ['Company', item?.companyName],
                ['Branches', `${item?.activeBranchCount ?? 0} active of ${item?.branchCount ?? 0}`],
                ['Subscription model', item?.subscriptionModel],
                ['Currency', item?.currencyCode],
                ['Time zone', item?.timezone],
              ].map(([label, value]) => (
                <section className="rounded-xl border border-slate-200 bg-white p-4" key={label}>
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    {label}
                  </p>
                  <p className="mt-1 break-words font-medium text-slate-900">{value || '—'}</p>
                </section>
              ))}
            </div>
          );
        }}
      </LoadingOrError>
    </Page>
  );
}

export function OwnerSubscriptionsPage() {
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: ['owner', 'subscriptions'], queryFn: getOwnerSubscriptions });
  const renew = useMutation({
    mutationFn: renewOwnerSubscription,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['owner', 'subscriptions'] }),
  });
  return (
    <Page
      title="Subscriptions"
      description="Branch-level plans, usage and renewal dates."
      icon={CreditCard}
    >
      <LoadingOrError query={query}>
        {() => (
          <div className="space-y-4">
            {(query.data || []).map((item) => (
              <section
                className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
                key={item.subscriptionId}
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h2 className="font-semibold text-slate-900">
                      {item.branchName || 'Organization subscription'}
                    </h2>
                    <p className="text-sm text-slate-500">
                      {item.planName || 'Plan unavailable'} · {item.status}
                    </p>
                  </div>
                  <button
                    className="rounded-lg border border-blue-200 px-3 py-2 text-sm font-medium text-blue-700 disabled:opacity-50"
                    disabled={renew.isPending}
                    onClick={() => renew.mutate(item.subscriptionId)}
                  >
                    {renew.isPending ? 'Renewing…' : 'Renew'}
                  </button>
                </div>
                <div className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-4">
                  <p>
                    Visits
                    <strong className="block text-slate-900">
                      {item.visitsConsumed} / {item.visitsAllowance}
                    </strong>
                  </p>
                  <p>
                    Remaining
                    <strong className="block text-slate-900">{item.visitsRemaining}</strong>
                  </p>
                  <p>
                    Renews
                    <strong className="block text-slate-900">
                      {date(item.renewalDate || item.currentPeriodEnd)}
                    </strong>
                  </p>
                  <p>
                    Price
                    <strong className="block text-slate-900">
                      {money(item.price, item.currencyCode)}
                    </strong>
                  </p>
                </div>
              </section>
            ))}
            {!query.data?.length && (
              <p className="rounded-lg border border-slate-200 bg-white p-5 text-sm text-slate-500">
                No subscriptions are available for this organization.
              </p>
            )}
            {renew.isError && (
              <p className="text-sm text-red-700">
                {renew.error?.message || 'Unable to renew the subscription.'}
              </p>
            )}
          </div>
        )}
      </LoadingOrError>
    </Page>
  );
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
  const [departmentId, setDepartmentId] = useState('');
  const [doctorId, setDoctorId] = useState('');
  const [scopeMode, setScopeMode] = useState('ALL_DOCTORS');
  const [priceMode, setPriceMode] = useState('PERCENT_INCREASE');
  const [priceValue, setPriceValue] = useState('');
  const [applicability, setApplicability] = useState('CURRENT');
  const [scheduledAt, setScheduledAt] = useState('');
  const [bulkReason, setBulkReason] = useState('');
  const [doctorSearch, setDoctorSearch] = useState('');
  const [historyStatus, setHistoryStatus] = useState('ALL');
  const [notifyBeforeEffective, setNotifyBeforeEffective] = useState(true);
  const branches = useQuery({
    queryKey: ['owner', 'pricing-branches'],
    queryFn: () => listBranches({ page: 0, size: 100 }),
  });
  const query = useQuery({
    queryKey: ['owner', 'pricing', kind, branchId],
    enabled: kind !== 'DOCTOR_FEE' || Boolean(branchId),
    queryFn: () => getOwnerPricingCatalog({ kind, ...(branchId ? { branchId } : {}) }),
  });
  const departments = useQuery({
    queryKey: ['owner', 'pricing-departments', branchId],
    enabled: kind === 'DOCTOR_FEE' && Boolean(branchId),
    queryFn: () => listDepartments({ branchId, status: 'ACTIVE', page: 0, size: 100 }),
  });
  const doctors = useQuery({
    queryKey: ['owner', 'pricing-doctors', branchId, departmentId],
    enabled: kind === 'DOCTOR_FEE' && Boolean(branchId),
    queryFn: () =>
      getStaffDirectory({
        page: 0,
        size: 100,
        branchId,
        roleCode: 'DOCTOR',
        ...(departmentId ? { departmentId } : {}),
      }),
  });
  const versions = useQuery({
    queryKey: ['owner', 'pricing-versions', kind, selected?.serviceId, branchId],
    enabled: Boolean(selected),
    queryFn: () =>
      getOwnerPriceVersions({
        kind,
        serviceId: selected.serviceId,
        ...(branchId ? { branchId } : {}),
      }),
  });
  const save = useMutation({
    mutationFn: () =>
      createOwnerPriceVersion({
        serviceKind: kind,
        serviceId: selected.serviceId,
        ...(branchId ? { branchId } : {}),
        price: Number(price),
        effectiveFrom: effectiveFrom ? new Date(effectiveFrom).toISOString() : undefined,
        changeReason: reason || undefined,
      }),
    onSuccess: () => {
      client.invalidateQueries({ queryKey: ['owner', 'pricing'] });
      client.invalidateQueries({ queryKey: ['owner', 'pricing-versions'] });
      setPrice('');
      setEffectiveFrom('');
      setReason('');
    },
  });
  const cancel = useMutation({
    mutationFn: cancelOwnerPriceVersion,
    onSuccess: () => client.invalidateQueries({ queryKey: ['owner', 'pricing-versions'] }),
  });
  const directoryDoctors = doctors.data?.content || [];
  const visibleDoctors = (query.data?.items || []).filter(
    (item) =>
      !departmentId ||
      directoryDoctors.some((doctor) => doctor.id === item.doctorUserId),
  );
  const scopedItems =
    kind === 'DOCTOR_FEE'
      ? visibleDoctors
      : (query.data?.items || []).filter(
          (item) => !doctorSearch || item.name?.toLowerCase().includes(doctorSearch.toLowerCase()),
        );
  const bulkSave = useMutation({
    mutationFn: async () => {
      const targets =
        scopeMode === 'ALL_DOCTORS'
          ? scopedItems
          : scopedItems.filter((item) => item.serviceId === doctorId);
      if (!targets.length) throw new Error('No services match the selected scope.');
      const amount = Number(priceValue);
      if (!Number.isFinite(amount) || amount < 0)
        throw new Error('Enter a valid price or percentage.');
      if (scopeMode === 'ALL_DOCTORS' && !bulkReason.trim())
        throw new Error('Owner remark is required for a bulk update.');
      await createOwnerPriceVersionsBulk(
        targets.map((service) => {
          const current = Number(service.currentPrice || 0);
          const next =
            priceMode === 'SET_PRICE'
              ? amount
              : priceMode === 'FIXED_INCREASE'
                ? current + amount
                : priceMode === 'FIXED_DECREASE'
                  ? Math.max(0, current - amount)
                  : priceMode === 'PERCENT_DECREASE'
                    ? Math.max(0, current * (1 - amount / 100))
                    : current * (1 + amount / 100);
          return {
            serviceKind: kind,
            serviceId: service.serviceId,
            ...(kind === 'DOCTOR_FEE' ? { branchId } : {}),
            price: Number(next.toFixed(2)),
            effectiveFrom:
              applicability === 'UPCOMING' ? new Date(scheduledAt).toISOString() : undefined,
            changeReason: bulkReason || undefined,
          };
        }),
      );
    },
    onSuccess: () => {
      client.invalidateQueries({ queryKey: ['owner', 'pricing'] });
      client.invalidateQueries({ queryKey: ['owner', 'pricing-versions'] });
      setPriceValue('');
      setBulkReason('');
    },
  });
  const loadImpact = async (id) => setImpact(await getOwnerPricingImpact(id));
  const catalogLabel =
    kind === 'DOCTOR_FEE' ? 'Doctor' : kind === 'LAB_TEST' ? 'Lab Test' : 'Radiology';
  const catalogPlural = kind === 'DOCTOR_FEE' ? 'doctors' : 'services';
  return (
    <Page
      title="Service & Pricing"
      description="Every change creates an immutable price version; invoices retain their applied price."
      icon={CreditCard}
    >
      <div className="flex flex-col gap-6">
        {kind !== 'DOCTOR_FEE' && scopedItems.length > 0 && (
          <section className="order-last space-y-5 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wide text-blue-700">
                  Bulk update
                </p>
                <h2 className="mt-1 text-lg font-bold text-slate-900">
                  Update {catalogLabel.toLowerCase()} prices
                </h2>
                <p className="mt-1 text-sm text-slate-500">
                  Create a new price version now or schedule it for later.
                </p>
              </div>
              <span className="rounded-full bg-blue-50 px-3 py-1.5 text-sm font-semibold text-blue-700">
                {scopedItems.length} available
              </span>
            </div>
            <div className="grid gap-3 sm:grid-cols-3">
              <article className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
                  Priced services
                </p>
                <strong className="mt-1 block text-2xl text-slate-900">
                  {scopedItems.filter((item) => Number(item.currentPrice) > 0).length}
                </strong>
              </article>
              <article className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
                  Needs a price
                </p>
                <strong className="mt-1 block text-2xl text-slate-900">
                  {scopedItems.filter((item) => !Number(item.currentPrice)).length}
                </strong>
              </article>
              <article className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
                  In this catalog
                </p>
                <strong className="mt-1 block text-2xl text-slate-900">{scopedItems.length}</strong>
              </article>
            </div>
            <form
              className="grid gap-3 sm:grid-cols-3"
              onSubmit={(event) => {
                event.preventDefault();
                bulkSave.mutate();
              }}
            >
              <label className="text-sm font-medium">
                Scope
                <select
                  value={scopeMode}
                  onChange={(event) => {
                    setScopeMode(event.target.value);
                    setDoctorId('');
                  }}
                  className="mt-1 w-full rounded border p-2"
                >
                  <option value="ALL_DOCTORS">All matching services</option>
                  <option value="SELECTED_DOCTOR">Selected service</option>
                </select>
              </label>
              <label className="text-sm font-medium">
                Search {catalogLabel.toLowerCase()}
                <input
                  value={doctorSearch}
                  onChange={(event) => setDoctorSearch(event.target.value)}
                  placeholder="Service name"
                  className="mt-1 w-full rounded border p-2"
                />
              </label>
              {scopeMode === 'SELECTED_DOCTOR' && (
                <label className="text-sm font-medium">
                  Service
                  <select
                    required
                    value={doctorId}
                    onChange={(event) => setDoctorId(event.target.value)}
                    className="mt-1 w-full rounded border p-2"
                  >
                    <option value="">Select service</option>
                    {scopedItems.map((item) => (
                      <option key={item.serviceId} value={item.serviceId}>
                        {item.name}
                      </option>
                    ))}
                  </select>
                </label>
              )}
              <label className="text-sm font-medium">
                Pricing rule
                <select
                  value={priceMode}
                  onChange={(event) => setPriceMode(event.target.value)}
                  className="mt-1 w-full rounded border p-2"
                >
                  <option value="PERCENT_INCREASE">Increase by %</option>
                  <option value="PERCENT_DECREASE">Decrease by %</option>
                  <option value="FIXED_INCREASE">Increase fixed amount</option>
                  <option value="FIXED_DECREASE">Decrease fixed amount</option>
                  <option value="SET_PRICE">Set exact price</option>
                </select>
              </label>
              <label className="text-sm font-medium">
                Amount
                <input
                  required
                  min="0"
                  step="0.01"
                  type="number"
                  value={priceValue}
                  onChange={(event) => setPriceValue(event.target.value)}
                  className="mt-1 w-full rounded border p-2"
                  placeholder="e.g. 10"
                />
              </label>
              <label className="text-sm font-medium">
                Effective date
                <select
                  value={applicability}
                  onChange={(event) => setApplicability(event.target.value)}
                  className="mt-1 w-full rounded border p-2"
                >
                  <option value="CURRENT">Apply now</option>
                  <option value="UPCOMING">Schedule for later</option>
                </select>
              </label>
              {applicability === 'UPCOMING' && (
                <label className="text-sm font-medium">
                  Schedule date &amp; time
                  <input
                    required
                    type="datetime-local"
                    value={scheduledAt}
                    onChange={(event) => setScheduledAt(event.target.value)}
                    className="mt-1 w-full rounded border p-2"
                  />
                </label>
              )}
              <label className="flex items-center gap-2 text-sm font-medium">
                <input
                  type="checkbox"
                  checked={notifyBeforeEffective}
                  onChange={(event) => setNotifyBeforeEffective(event.target.checked)}
                />
                Alert before scheduled change
              </label>
              <label className="text-sm font-medium sm:col-span-3">
                Owner remark <span className="text-red-600">*</span>
                <input
                  required
                  value={bulkReason}
                  onChange={(event) => setBulkReason(event.target.value)}
                  placeholder="Reason / approval note"
                  className="mt-1 w-full rounded border p-2"
                />
              </label>
              <div className="sm:col-span-3 rounded border border-blue-100 bg-blue-50 p-3 text-sm text-blue-900">
                Live preview:{' '}
                <strong>
                  {scopeMode === 'ALL_DOCTORS' ? scopedItems.length : doctorId ? 1 : 0}
                </strong>{' '}
                services affected · Current total price:{' '}
                <strong>
                  {money(
                    scopedItems.reduce((sum, item) => sum + Number(item.currentPrice || 0), 0),
                    query.data?.currencyCode,
                  )}
                </strong>{' '}
                · Rule: <strong>{priceMode.replaceAll('_', ' ')}</strong>.
              </div>
              <button
                disabled={bulkSave.isPending || !scopedItems.length}
                className="sm:col-span-3 rounded bg-blue-600 px-3 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                {bulkSave.isPending
                  ? 'Creating update…'
                  : 'Preview confirmed — create price version(s)'}
              </button>
            </form>
            {bulkSave.isError && (
              <p className="text-sm text-red-700">
                {bulkSave.error?.message || 'Could not update prices.'}
              </p>
            )}
          </section>
        )}
        <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-5 border-b border-slate-100 pb-5">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.14em] text-blue-700">
                Price catalog
              </p>
              <h2 className="mt-1 text-xl font-bold text-slate-900">Manage service prices</h2>
              <p className="mt-1 text-sm text-slate-500">
                Review current rates and manage version history by service type.
              </p>
            </div>
            <div className="inline-flex flex-wrap gap-1 rounded-lg border border-slate-200 bg-slate-50 p-1">
              {[
                ['DOCTOR_FEE', 'Doctor Fees'],
                ['LAB_TEST', 'Lab Tests'],
                ['RADIOLOGY_PROCEDURE', 'Radiology'],
              ].map(([value, label]) => (
                <button
                  key={value}
                  type="button"
                  onClick={() => {
                    setKind(value);
                    setSelected(null);
                    setDepartmentId('');
                    setDoctorId('');
                  }}
                  className={`rounded-md px-4 py-2 text-sm font-semibold transition ${kind === value ? 'bg-blue-600 text-white shadow-sm' : 'text-slate-600 hover:bg-white hover:text-slate-900'}`}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>
          {kind === 'DOCTOR_FEE' && (
            <label className="block max-w-sm text-sm font-medium text-slate-700">
              Branch
              <select
                required
                className="mt-1 w-full rounded-lg border border-slate-300 p-2"
                value={branchId}
                onChange={(event) => {
                  setBranchId(event.target.value);
                  setSelected(null);
                  setDepartmentId('');
                  setDoctorId('');
                }}
              >
                <option value="">Select branch</option>
                {(branches.data?.content || []).map((branch) => (
                  <option key={branch.id} value={branch.id}>
                    {branch.name}
                  </option>
                ))}
              </select>
            </label>
          )}
        </section>
        {kind === 'DOCTOR_FEE' && branchId && (
          <section className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 pb-5">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.14em] text-blue-700">
                  Doctor fees
                </p>
                <h2 className="mt-1 text-xl font-bold text-slate-900">Create a fee update</h2>
                <p className="mt-1 text-sm text-slate-500">
                  Choose doctors, define the adjustment, then review before creating an immutable
                  price version.
                </p>
              </div>
              <span className="rounded-full bg-slate-100 px-3 py-1.5 text-sm font-semibold text-slate-700">
                {visibleDoctors.length} matching doctors
              </span>
            </div>
            <form
              className="grid gap-4 rounded-xl border border-slate-200 bg-slate-50 p-4 sm:grid-cols-3"
              onSubmit={(event) => {
                event.preventDefault();
                bulkSave.mutate();
              }}
            >
              <label className="text-sm font-medium">
                Scope
                <select
                  value={scopeMode}
                  onChange={(event) => {
                    setScopeMode(event.target.value);
                    setDoctorId('');
                  }}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                >
                  <option value="ALL_DOCTORS">All matching doctors</option>
                  <option value="SELECTED_DOCTOR">Selected doctor</option>
                </select>
              </label>
              <label className="text-sm font-medium">
                Department
                <select
                  value={departmentId}
                  onChange={(event) => {
                    setDepartmentId(event.target.value);
                    setDoctorId('');
                  }}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                >
                  <option value="">All departments</option>
                  {(departments.data?.content || []).map((department) => (
                    <option key={department.id} value={department.id}>
                      {department.name}
                    </option>
                  ))}
                </select>
              </label>
              {scopeMode === 'SELECTED_DOCTOR' && (
                <label className="text-sm font-medium">
                  Doctor
                  <select
                    required
                    value={doctorId}
                    onChange={(event) => setDoctorId(event.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                  >
                    <option value="">Select doctor</option>
                    {visibleDoctors.map((doctor) => (
                      <option key={doctor.serviceId} value={doctor.serviceId}>
                        {doctor.name}
                      </option>
                    ))}
                  </select>
                </label>
              )}
              <label className="text-sm font-medium">
                Pricing rule
                <select
                  value={priceMode}
                  onChange={(event) => setPriceMode(event.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                >
                  <option value="PERCENT_INCREASE">Increase by %</option>
                  <option value="PERCENT_DECREASE">Decrease by %</option>
                  <option value="FIXED_INCREASE">Increase fixed amount</option>
                  <option value="FIXED_DECREASE">Decrease fixed amount</option>
                  <option value="SET_PRICE">Set exact fee</option>
                </select>
              </label>
              <label className="text-sm font-medium">
                Amount
                <input
                  required
                  min="0"
                  step="0.01"
                  type="number"
                  value={priceValue}
                  onChange={(event) => setPriceValue(event.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                  placeholder="e.g. 10"
                />
              </label>
              <label className="text-sm font-medium">
                Effective date
                <select
                  value={applicability}
                  onChange={(event) => setApplicability(event.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                >
                  <option value="CURRENT">Apply now</option>
                  <option value="UPCOMING">Schedule for later</option>
                </select>
              </label>
              {applicability === 'UPCOMING' && (
                <label className="text-sm font-medium">
                  Schedule date &amp; time
                  <input
                    required
                    type="datetime-local"
                    value={scheduledAt}
                    onChange={(event) => setScheduledAt(event.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                  />
                </label>
              )}
              <label className="flex items-center gap-2 text-sm font-medium">
                <input
                  type="checkbox"
                  checked={notifyBeforeEffective}
                  onChange={(event) => setNotifyBeforeEffective(event.target.checked)}
                />
                Alert before scheduled change
              </label>
              <label className="text-sm font-medium sm:col-span-3">
                Owner remark{' '}
                {scopeMode === 'ALL_DOCTORS' && <span className="text-red-600">*</span>}
                <input
                  required={scopeMode === 'ALL_DOCTORS'}
                  value={bulkReason}
                  onChange={(event) => setBulkReason(event.target.value)}
                  placeholder="Reason / approval note"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5"
                />
              </label>
              <div className="sm:col-span-3 rounded-xl border border-blue-100 bg-blue-50 p-4 text-sm text-blue-900">
                Live preview:{' '}
                <strong>
                  {scopeMode === 'ALL_DOCTORS' ? visibleDoctors.length : doctorId ? 1 : 0}
                </strong>{' '}
                doctors affected · Current total fees:{' '}
                <strong>
                  {money(
                    visibleDoctors.reduce(
                      (sum, doctor) => sum + Number(doctor.currentPrice || 0),
                      0,
                    ),
                    query.data?.currencyCode,
                  )}
                </strong>{' '}
                · Rule: <strong>{priceMode.replaceAll('_', ' ')}</strong>. Existing price is never
                edited; a correction/version is created.
              </div>
              <button
                disabled={bulkSave.isPending || !visibleDoctors.length}
                className="sm:col-span-3 rounded-lg bg-blue-600 px-4 py-3 text-sm font-semibold text-white shadow-sm hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {bulkSave.isPending
                  ? 'Creating update…'
                  : 'Preview confirmed — create price version(s)'}
              </button>
            </form>
            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-5">
              <label className="text-sm font-medium">
                Price history status filter
                <select
                  value={historyStatus}
                  onChange={(event) => setHistoryStatus(event.target.value)}
                  className="ml-2 rounded-lg border border-slate-300 bg-white p-2"
                >
                  <option value="ALL">All</option>
                  <option value="ACTIVE">Active</option>
                  <option value="SCHEDULED">Upcoming</option>
                  <option value="SUPERSEDED">Superseded</option>
                </select>
              </label>
              <p className="text-xs text-slate-500">
                History, audit remark, and rollback-safe correction are available through each
                doctor’s Manage action below.
              </p>
            </div>
            {bulkSave.isError && (
              <p className="text-sm text-red-700">
                {bulkSave.error?.message || 'Could not update consultation fees.'}
              </p>
            )}
          </section>
        )}
        {kind === 'DOCTOR_FEE' && !branchId && (
          <p className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800">
            Select a branch to view and manage its consultation fees.
          </p>
        )}
        <LoadingOrError query={query}>
          {() => (
            <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
              <table
                className={`min-w-full text-left text-sm ${!query.data?.items?.length ? 'hidden' : ''}`}
              >
                <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                  <tr>
                    <th className="p-3">Code</th>
                    <th className="p-3">Service</th>
                    <th className="p-3">Status</th>
                    <th className="p-3">Current price</th>
                    <th className="p-3">Effective from</th>
                    <th className="p-3" />
                  </tr>
                </thead>
                <tbody>
                  {(query.data?.items || []).map((item) => (
                    <tr className="border-t border-slate-100" key={item.serviceId}>
                      <td className="p-3">{item.code || '—'}</td>
                      <td className="p-3 font-medium">{item.name}</td>
                      <td className="p-3">{item.status}</td>
                      <td className="p-3">{money(item.currentPrice, query.data?.currencyCode)}</td>
                      <td className="p-3">{date(item.priceEffectiveFrom)}</td>
                      <td className="p-3">
                        <button
                          onClick={() => setSelected(item)}
                          className="text-blue-700 underline"
                        >
                          Manage
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {!query.data?.items?.length && (
                <div className="px-6 py-16 text-center">
                  <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-blue-50 text-blue-700">
                    <CreditCard size={22} />
                  </span>
                  <p className="mt-4 text-base font-semibold text-slate-900">
                    No {catalogPlural} in this catalog
                  </p>
                  <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-slate-500">
                    Add and activate {catalogPlural} in the service catalog before setting their
                    prices. Price updates will appear here once services are available.
                  </p>
                </div>
              )}
            </div>
          )}
        </LoadingOrError>
        {selected && (
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold">{selected.name}: price versions</h2>
            <form
              className="mt-4 grid gap-3 sm:grid-cols-3"
              onSubmit={(e) => {
                e.preventDefault();
                save.mutate();
              }}
            >
              <input
                required
                min="0"
                step="0.01"
                value={price}
                onChange={(e) => setPrice(e.target.value)}
                placeholder="New price"
                type="number"
                className="rounded border p-2"
              />
              <input
                value={effectiveFrom}
                onChange={(e) => setEffectiveFrom(e.target.value)}
                type="datetime-local"
                className="rounded border p-2"
              />
              <input
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Reason (optional)"
                className="rounded border p-2"
              />
              <button
                disabled={save.isPending}
                className="sm:col-span-3 rounded bg-blue-600 px-3 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                {save.isPending ? 'Saving…' : 'Save immutable price version'}
              </button>
            </form>
            {save.isError && (
              <p className="mt-2 text-sm text-red-700">
                {save.error?.message || 'Could not save price version.'}
              </p>
            )}
            <LoadingOrError query={versions}>
              {() => (
                <div className="mt-4 space-y-2">
                  {(versions.data || []).map((version) => (
                    <div
                      className="flex flex-wrap justify-between gap-2 rounded border p-3 text-sm"
                      key={version.versionId}
                    >
                      <span>
                        {money(version.price, version.currencyCode)} · {version.status} ·{' '}
                        {date(version.effectiveFrom)}
                      </span>
                      <span className="flex gap-3">
                        <button
                          onClick={() => loadImpact(version.versionId)}
                          className="text-blue-700 underline"
                        >
                          Impact
                        </button>
                        {version.status === 'SCHEDULED' && (
                          <button
                            onClick={() => cancel.mutate(version.versionId)}
                            className="text-red-700 underline"
                          >
                            Cancel
                          </button>
                        )}
                      </span>
                    </div>
                  ))}
                  {!versions.data?.length && (
                    <p className="text-sm text-slate-500">No version history yet.</p>
                  )}
                </div>
              )}
            </LoadingOrError>
            {impact && (
              <pre className="mt-4 overflow-auto rounded bg-slate-50 p-3 text-xs">
                {JSON.stringify(impact, null, 2)}
              </pre>
            )}
          </section>
        )}
      </div>
    </Page>
  );
}

export function OwnerReportsPage() {
  const [range, setRange] = useState({ periodStart: '', periodEnd: '' });
  const query = useQuery({
    queryKey: ['owner', 'reports', range],
    queryFn: () =>
      getOwnerReports({
        ...(range.periodStart ? { periodStart: range.periodStart } : {}),
        ...(range.periodEnd ? { periodEnd: range.periodEnd } : {}),
      }),
  });
  return (
    <Page
      title="Reports & Analytics"
      description="Organization performance and branch comparisons from persisted operational records."
      icon={FileBarChart}
    >
      <form className="flex flex-wrap gap-2" onSubmit={(e) => e.preventDefault()}>
        <input
          type="date"
          value={range.periodStart}
          onChange={(e) => setRange((v) => ({ ...v, periodStart: e.target.value }))}
          className="rounded border p-2 text-sm"
        />
        <input
          type="date"
          value={range.periodEnd}
          onChange={(e) => setRange((v) => ({ ...v, periodEnd: e.target.value }))}
          className="rounded border p-2 text-sm"
        />
      </form>
      <LoadingOrError query={query}>
        {() => {
          const d = query.data || {};
          return (
            <div className="space-y-4">
              <div className="grid gap-3 sm:grid-cols-4">
                {[
                  ['Visits', d.totalPatientVisits],
                  ['Consultations', d.totalConsultations],
                  ['Revenue', money(d.totalRevenue, d.currencyCode)],
                  ['Subscription use', `${d.subscriptionUtilizationPercent ?? 0}%`],
                ].map(([l, v]) => (
                  <section key={l} className="rounded border bg-white p-4">
                    <p className="text-xs text-slate-500">{l}</p>
                    <p className="mt-1 text-xl font-bold">{v}</p>
                  </section>
                ))}
              </div>
              <div className="overflow-x-auto rounded border bg-white">
                <table className="min-w-full text-sm">
                  <thead className="bg-slate-50">
                    <tr>
                      <th className="p-3 text-left">Branch</th>
                      <th className="p-3">Visits</th>
                      <th className="p-3">Consultations</th>
                      <th className="p-3">Revenue</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(d.branchComparisons || []).map((r) => (
                      <tr key={r.branchId} className="border-t">
                        <td className="p-3">{r.branchName}</td>
                        <td className="p-3 text-center">{r.visits}</td>
                        <td className="p-3 text-center">{r.consultations}</td>
                        <td className="p-3 text-center">{money(r.revenue, d.currencyCode)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          );
        }}
      </LoadingOrError>
    </Page>
  );
}

export function OwnerAlertsPage() {
  const query = useQuery({ queryKey: ['owner', 'alerts'], queryFn: getOwnerAlerts });
  return (
    <Page
      title="Alerts & Notifications"
      description="Subscription, payment and operational alerts for your organization."
      icon={ShieldCheck}
    >
      <LoadingOrError query={query}>
        {() => (
          <div className="space-y-3">
            {(query.data?.alerts || []).map((a) => (
              <section key={a.id} className="rounded-xl border border-slate-200 bg-white p-4">
                <div className="flex justify-between gap-3">
                  <div>
                    <h2 className="font-semibold">{a.title}</h2>
                    <p className="mt-1 text-sm text-slate-600">{a.message}</p>
                  </div>
                  <span className="text-xs font-semibold text-slate-500">{a.severity}</span>
                </div>
                <p className="mt-2 text-xs text-slate-400">{date(a.createdAt)}</p>
              </section>
            ))}
            {!query.data?.alerts?.length && (
              <p className="rounded border bg-white p-5 text-sm text-slate-500">
                No active alerts.
              </p>
            )}
          </div>
        )}
      </LoadingOrError>
    </Page>
  );
}

export function OwnerProfileSecurityPage() {
  const { auth } = getSession();
  const user = auth?.user || {};
  return (
    <Page
      title="Profile & Security"
      description="Your authenticated account and session controls."
      icon={ShieldCheck}
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <section className="rounded-xl border bg-white p-5">
          <p className="text-xs text-slate-500">Signed in as</p>
          <p className="mt-1 font-semibold">
            {[user.firstName, user.lastName].filter(Boolean).join(' ') ||
              user.email ||
              'Hospital Owner'}
          </p>
          <p className="text-sm text-slate-500">{user.email}</p>
        </section>
        <section className="rounded-xl border bg-white p-5">
          <p className="font-semibold">Password & sessions</p>
          <p className="mt-1 text-sm text-slate-600">
            Use “Forgot password” from the sign-in page to reset your password. Signing out
            terminates this local session.
          </p>
        </section>
      </div>
    </Page>
  );
}

export function OwnerOpdIpdMonitoringPage() {
  const query = useQuery({
    queryKey: ['owner', 'monitoring', 'opd-ipd'],
    queryFn: getOwnerOpdIpdMonitoring,
  });
  return (
    <Page
      title="OPD & IPD Monitoring"
      description="View-only operational snapshot across the organization."
      icon={Stethoscope}
    >
      <LoadingOrError query={query}>
        {() => {
          const data = query.data || {};
          const opd = data.opd || {};
          const ipd = data.ipd || {};
          return (
            <div className="grid gap-4 lg:grid-cols-2">
              <MonitorCard
                title="OPD today"
                values={[
                  ['Registered', opd.registered],
                  ['Waiting', opd.waiting],
                  ['In consultation', opd.inConsultation],
                  ['Completed', opd.completedToday],
                ]}
              />
              <MonitorCard
                title="IPD today"
                values={[
                  ['Active admissions', ipd.activeAdmissions],
                  ['Admitted', ipd.admittedToday],
                  ['Discharged', ipd.dischargedToday],
                  ['Bed occupancy', `${ipd.occupiedBeds ?? 0} / ${ipd.totalBeds ?? 0}`],
                ]}
              />
            </div>
          );
        }}
      </LoadingOrError>
    </Page>
  );
}

export function OwnerDoctorMonitoringPage() {
  const query = useQuery({
    queryKey: ['owner', 'monitoring', 'doctors'],
    queryFn: getOwnerDoctorMonitoring,
  });
  return (
    <Page
      title="Doctor Monitoring"
      description="View-only daily workload and queue status."
      icon={Users}
    >
      <LoadingOrError query={query}>
        {() => (
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="min-w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="p-3">Doctor</th>
                  <th className="p-3">Specialization</th>
                  <th className="p-3">Appointments</th>
                  <th className="p-3">Open queue</th>
                  <th className="p-3">Completed</th>
                  <th className="p-3">Admissions</th>
                </tr>
              </thead>
              <tbody>
                {(query.data?.doctors || []).map((doctor) => (
                  <tr className="border-t border-slate-100" key={doctor.doctorId}>
                    <td className="p-3 font-medium">
                      {doctor.name}
                      <span className="block text-xs font-normal text-slate-500">
                        {doctor.email}
                      </span>
                    </td>
                    <td className="p-3">{doctor.specialization || '—'}</td>
                    <td className="p-3">{doctor.appointmentsToday}</td>
                    <td className="p-3">{doctor.openQueueToday}</td>
                    <td className="p-3">{doctor.completedToday}</td>
                    <td className="p-3">{doctor.activeAdmissions}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!query.data?.doctors?.length && (
              <p className="p-5 text-sm text-slate-500">
                No doctor monitoring records are available.
              </p>
            )}
          </div>
        )}
      </LoadingOrError>
    </Page>
  );
}

function MonitorCard({ title, values }) {
  return (
    <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="font-semibold text-slate-900">{title}</h2>
      <dl className="mt-4 grid grid-cols-2 gap-4">
        {values.map(([label, value]) => (
          <div key={label}>
            <dt className="text-xs uppercase tracking-wide text-slate-500">{label}</dt>
            <dd className="mt-1 text-xl font-bold text-slate-900">{value ?? 0}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}
