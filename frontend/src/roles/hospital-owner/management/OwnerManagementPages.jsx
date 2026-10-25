import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useLocation, useNavigate } from 'react-router-dom';
import { Building2, CreditCard, FileBarChart, ShieldCheck, Stethoscope, Users } from 'lucide-react';
import {
  cancelOwnerPriceVersion,
  confirmOnboardingPlanRecommendation,
  createOwnerPriceVersion,
  createOwnerPriceVersionsBulk,
  getStaffDirectory,
  getOwnerAlerts,
  getOwnerDashboard,
  getOwnerDoctorMonitoring,
  getOwnerOpdIpdMonitoring,
  getOwnerOrganization,
  getOwnerInvitations,
  getOwnerPendingSubscriptions,
  getOwnerPricingImpact,
  getOwnerPricingCatalog,
  getOwnerPriceVersions,
  getOwnerReports,
  getOwnerSubscriptions,
  inviteHospitalAdmin,
  listBranches,
  listOnboardings,
  renewOwnerSubscription,
  sendOnboardingInvitation,
} from '../../../api/owner.api';
import { listDepartments } from '../../../api/staff.api';
import { invitationService } from '../../../api/invitation.api';
import { getSession } from '../../../auth/session';

const date = (value) => (value ? new Date(value).toLocaleDateString() : '-');
const money = (value, currency = 'INR') =>
  value == null
    ? '-'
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
        Loading...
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
                  <p className="mt-1 break-words font-medium text-slate-900">{value || '-'}</p>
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
                    disabled={renew.isPending || item.status === 'PENDING'}
                    onClick={() => renew.mutate(item.subscriptionId)}
                  >
                    {item.status === 'PENDING' ? 'Pending' : renew.isPending ? 'Renewing...' : 'Renew'}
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
  const navigateDoctorFees = useNavigate();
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
                Rule: <strong>{priceMode.replaceAll('_', ' ')}</strong>.
              </div>
              <button
                disabled={bulkSave.isPending || !scopedItems.length}
                className="sm:col-span-3 rounded bg-blue-600 px-3 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                {bulkSave.isPending
                  ? 'Creating update...'
                  : 'Preview confirmed -'}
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
                    if (value === 'DOCTOR_FEE') { navigateDoctorFees('/hospital-owner/doctor-fees/overview'); return; }
                    if (value === 'LAB_TEST') { navigateDoctorFees('/hospital-owner/laboratory-pricing'); return; }
                    if (value === 'RADIOLOGY_PROCEDURE') { navigateDoctorFees('/hospital-owner/radiology-pricing'); return; }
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
                Rule: <strong>{priceMode.replaceAll('_', ' ')}</strong>. Existing price is never
                edited; a correction/version is created.
              </div>
              <button
                disabled={bulkSave.isPending || !visibleDoctors.length}
                className="sm:col-span-3 rounded-lg bg-blue-600 px-4 py-3 text-sm font-semibold text-white shadow-sm hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {bulkSave.isPending
                  ? 'Creating update...'
                  : 'Preview confirmed -'}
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
                doctors. Manage action below.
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
                    <th className="p-3">Upcoming price</th>
                    <th className="p-3">Effective from</th>
                    <th className="p-3" />
                  </tr>
                </thead>
                <tbody>
                  {(query.data?.items || []).map((item) => (
                    <tr className="border-t border-slate-100" key={item.serviceId}>
                      <td className="p-3">{item.code || '-'}</td>
                      <td className="p-3 font-medium">{item.name}</td>
                      <td className="p-3">{item.pricingStatus || (Number(item.currentPrice) > 0 ? 'CONFIGURED' : 'PRICING_REQUIRED')}</td>
                      <td className="p-3">{money(item.currentPrice, query.data?.currencyCode)}</td>
                      <td className="p-3">{item.upcomingPrice == null ? '—' : <>{money(item.upcomingPrice, query.data?.currencyCode)}<span className="block text-xs text-slate-500">{date(item.upcomingEffectiveFrom)}</span></>}</td>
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
                {save.isPending ? 'Saving...' : 'Save immutable price version'}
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
                        {money(version.price, version.currencyCode)} ·{' '}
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
  const location = useLocation();
  const navigate = useNavigate();
  const notificationBranchId = location.state?.branchId;
  const client = useQueryClient();
  const query = useQuery({
    queryKey: ['owner', 'alerts'],
    queryFn: getOwnerAlerts,
    refetchInterval: 5000,
    refetchOnWindowFocus: true,
  });
  const dashboard = useQuery({ queryKey: ['owner', 'dashboard'], queryFn: getOwnerDashboard });
  const hospitalAdmins = useQuery({
    queryKey: ['owner', 'branch-detail-admins'],
    queryFn: () => getStaffDirectory({ page: 0, size: 100, roleCode: 'HOSPITAL_ADMIN' }),
    refetchOnWindowFocus: true,
  });
  const subscriptions = useQuery({ queryKey: ['owner', 'subscriptions'], queryFn: getOwnerPendingSubscriptions, refetchInterval: 15000, refetchOnWindowFocus: true });
  const branches = useQuery({ queryKey: ['owner', 'branches'], queryFn: () => listBranches({ page: 0, size: 100 }) });
  const onboardings = useQuery({
    queryKey: ['owner', 'onboarding'],
    queryFn: listOnboardings,
    // A Super Admin can schedule a visit in a separate session. Poll this
    // owner-scoped endpoint so the schedule appears without requiring logout.
    refetchInterval: 5000,
    staleTime: 0,
    refetchOnMount: 'always',
    refetchOnWindowFocus: true,
  });
  const organization = useQuery({ queryKey: ['owner', 'organization'], queryFn: getOwnerOrganization });
  const invitations = useQuery({
    queryKey: ['owner', 'invitations', organization.data?.organizationId],
    queryFn: () => getOwnerInvitations(organization.data.organizationId),
    enabled: Boolean(organization.data?.organizationId),
  });
  const [inviteTarget, setInviteTarget] = useState(null);
  const [adminEmail, setAdminEmail] = useState('');
  const [inviteError, setInviteError] = useState('');
  const [filter, setFilter] = useState('ALL');
  const [details, setDetails] = useState(null);
  const [readOverrides, setReadOverrides] = useState({});
  const [resendError, setResendError] = useState('');
  const organizationId = organization.data?.organizationId;
  const readStorageKey = organizationId ? `owner-alert-read:${organizationId}` : null;
  useEffect(() => {
    if (!readStorageKey) return;
    try {
      setReadOverrides(JSON.parse(window.localStorage.getItem(readStorageKey) || '{}'));
    } catch {
      setReadOverrides({});
    }
  }, [readStorageKey]);
  const setAlertRead = (key, read) => {
    setReadOverrides((current) => {
      const next = { ...current, [key]: read };
      if (readStorageKey) window.localStorage.setItem(readStorageKey, JSON.stringify(next));
      return next;
    });
  };
  const invite = useMutation({
    mutationFn: ({ onboardingId, branchId, email }) => onboardingId
      ? sendOnboardingInvitation({ id: onboardingId, email })
      : inviteHospitalAdmin({ organizationId: organization.data?.organizationId, branchId, email }),
    onSuccess: () => {
      setInviteTarget(null);
      setAdminEmail('');
      setInviteError('');
      client.invalidateQueries({ queryKey: ['owner', 'alerts'] });
      client.invalidateQueries({ queryKey: ['owner', 'subscriptions'] });
      client.invalidateQueries({ queryKey: ['owner', 'branch-detail-admins'] });
      client.invalidateQueries({ queryKey: ['owner', 'staff'] });
      client.invalidateQueries({ queryKey: ['owner', 'invitations', organization.data?.organizationId] });
      client.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
    },
    onError: (error) => setInviteError(error?.message || 'Could not send Hospital Admin invitation.'),
  });
  const resend = useMutation({
    mutationFn: (invitationId) => invitationService.resend(invitationId),
    onSuccess: () => {
      setResendError('');
      client.invalidateQueries({ queryKey: ['owner', 'invitations', organization.data?.organizationId] });
    },
    onError: (error) => setResendError(error?.message || 'Could not resend Hospital Admin invitation.'),
  });
  const planDecision = useMutation({
    mutationFn: ({ onboardingId, accepted }) => confirmOnboardingPlanRecommendation({ id: onboardingId, accepted }),
    onSuccess: () => {
      client.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
      client.invalidateQueries({ queryKey: ['owner', 'subscriptions'] });
      client.invalidateQueries({ queryKey: ['owner', 'dashboard'] });
      setDetails(null);
    },
  });
  const branchItems = branches.data?.content || branches.data?.items || branches.data?.data?.content || [];
  const adminItems = hospitalAdmins.data?.content || hospitalAdmins.data?.items || hospitalAdmins.data?.data?.content || [];
  const loggedInAdminBranchIds = new Set([
    ...(dashboard.data?.branchSummaries || []).filter((branch) => branch.adminLoggedIn).map((branch) => branch.branchId),
    ...adminItems.filter((admin) => admin.lastLoginAt).flatMap((admin) => admin.branchIds || []),
  ]);
  const invitationItems = invitations.data?.content || invitations.data?.items || invitations.data?.data?.content || [];
  const alerts = query.data?.alerts || [];
  const activeAlerts = alerts.filter((alert) => alert.status !== 'RESOLVED' && alert.status !== 'DISMISSED');
  const onboardingPayload = onboardings.data?.data ?? onboardings.data;
  const onboardingItems = Array.isArray(onboardingPayload)
    ? onboardingPayload
    : onboardingPayload?.content || onboardingPayload?.items || onboardingPayload?.data?.content || [];
  const onboardingBranchIds = new Set(onboardingItems.map((item) => item.branchId).filter(Boolean));
  // Super Admin approval unlocks the invitation step. The backend flag remains
  // authoritative and hides stale payment alerts for the approved branch.
  const isInvitationAvailable = (item) => item.invitationEligible === true
    || (item.invitationLocked === false
      && ['APPROVED', 'ACTIVATED', 'INVITED', 'ACCEPTED'].includes(String(item.status || '').toUpperCase())
      && item.clientInterestStatus !== 'NOT_INTERESTED'
      && item.onboardingStatus !== 'INCOMPLETE'
      && (!item.visitRequired || String(item.visitStatus || '').toUpperCase() === 'COMPLETED'));
  const backendInvitationAlerts = activeAlerts
    .filter((alert) => alert.type === 'INVITE_ADMIN')
    .map((alert) => {
      const onboarding = onboardingItems.find((item) => item.id === alert.id || item.branchId === alert.branchId);
      return {
        ...alert,
        onboardingId: onboarding?.id || alert.id,
        invitationEligible: true,
      };
    });
  const backendInviteBranchIds = new Set(backendInvitationAlerts.map((alert) => alert.branchId).filter(Boolean));
  const invitationAvailableBranchIds = new Set(onboardingItems
    .filter(isInvitationAvailable)
    .map((item) => item.branchId)
    .filter(Boolean));
  const occupiedAdminBranchIds = new Set(invitationItems
    .filter((item) => item.roleCode === 'HOSPITAL_ADMIN' && ['PENDING', 'ACCEPTED'].includes(item.status))
    .map((item) => item.branchId)
    .filter(Boolean));
  const adminInviteBranchIds = new Set((subscriptions.data || [])
    .filter((subscription) => subscription.adminInvitationAvailable === true && subscription.status === 'PENDING')
    .flatMap((subscription) => subscription.branchId
      ? [subscription.branchId]
      : branchItems.map((branch) => branch.id)));
  const activeSubscriptionInviteAlerts = branchItems
    .filter((branch) => adminInviteBranchIds.has(branch.id)
      && !onboardingBranchIds.has(branch.id)
      && !occupiedAdminBranchIds.has(branch.id)
      && !loggedInAdminBranchIds.has(branch.id))
    .map((branch) => ({
      id: `active-subscription-invite-${branch.id}`,
      type: 'INVITE_ADMIN',
      severity: 'INFO',
      title: `Hospital Admin invitation available - ${branch.name || 'Branch'}`,
      message: "This hospital was provisioned by Super Admin. Invite its Hospital Admin; the subscription will start on the Admin's first successful login.",
      createdAt: (subscriptions.data || []).find((subscription) => subscription.adminInvitationAvailable === true
        && (subscription.branchId === branch.id || !subscription.branchId))?.createdAt,
      branchId: branch.id,
      organizationId: organization.data?.organizationId,
      invitationEligible: true,
    }));
  const visitRequestAlerts = onboardingItems
    .filter((item) => item.visitRequired && !['SCHEDULED', 'IN_PROGRESS', 'COMPLETED'].includes(String(item.visitStatus || '').toUpperCase())
      && !['CANCELLED', 'REJECTED'].includes(item.status)
      && item.onboardingStatus !== 'INCOMPLETE')
    .map((item) => ({
      id: `visit-request-${item.id}`,
      onboardingId: item.id,
      type: 'VISIT_REQUEST',
      severity: 'MEDIUM',
      title: `Visit Request - ${item.branchName || 'New Branch'}`,
      message: 'A branch setup visit has been requested. Open Details to review its visit timeline.',
      createdAt: item.updatedAt || item.createdAt,
      branchId: item.branchId,
      preferredVisitDate: item.preferredVisitDate,
      scheduledVisitDate: item.scheduledVisitDate,
      visitStatus: String(item.visitStatus || '').toUpperCase(),
      visitCompletedAt: item.visitCompletedAt,
      assignedVerificationPerson: item.assignedVerificationPerson,
    }));
  // Eligibility is returned by the owner-scoped onboarding API and refreshed
  // every five seconds. Build the invite action from that fresh state so an
  // approval made in the Super Admin's separate session appears without
  // relying on the alerts query cache being refreshed.
  const invitationAvailableAlerts = onboardingItems
    .filter((item) => isInvitationAvailable(item) && !item.invitationId && !backendInviteBranchIds.has(item.branchId))
    .map((item) => ({
      id: `invite-admin-${item.id}`,
      onboardingId: item.id,
      branchId: item.branchId,
      type: 'INVITE_ADMIN',
      severity: 'INFO',
      title: `Hospital Admin invitation available - ${item.branchName || 'Branch'}`,
      message: "Super Admin approved this branch. Invite its Hospital Admin here; the subscription starts on the Admin's first successful login.",
      createdAt: item.updatedAt || item.reviewedAt || item.createdAt,
      invitationEligible: true,
    }));
  const onboardingAlerts = onboardingItems.flatMap((item) => {
    // Onboarding milestones are derived from the durable onboarding record,
    // not stored as separate notification rows. Once the first Admin login
    // completes the process, keep the inbox focused on actionable alerts.
    if (item.onboardingStatus === 'COMPLETED'
      || item.status === 'ACTIVATED'
      || loggedInAdminBranchIds.has(item.branchId)) return [];
    const events = [];
    const visitStatus = String(item.visitStatus || '').toUpperCase();
    if (visitStatus === 'SCHEDULED') events.push({ id: `visit-scheduled-${item.id}`, onboardingId: item.id, branchId: item.branchId, type: 'VISIT_SCHEDULED', severity: 'INFO', title: `Site visit scheduled - ${item.branchName || 'Branch'}`, message: `Your site visit is scheduled for ${item.scheduledVisitDate || 'the date shown in details'}${item.assignedVerificationPerson ? ` with ${item.assignedVerificationPerson}` : ''}. Keep the branch contact available for the visit.`, createdAt: item.updatedAt || item.createdAt, scheduledVisitDate: item.scheduledVisitDate, assignedVerificationPerson: item.assignedVerificationPerson, visitStatus });
    if (visitStatus === 'IN_PROGRESS') events.push({ id: `visit-progress-${item.id}`, onboardingId: item.id, branchId: item.branchId, type: 'VISIT_IN_PROGRESS', severity: 'INFO', title: `Verification in progress - ${item.branchName || 'Branch'}`, message: 'The site verification is in progress. The Super Admin will share the verified capacity and report here after the visit.', createdAt: item.updatedAt || item.createdAt, visitStatus });
    if (item.recommendedPlanId && item.planRecommendationStatus === 'PENDING_OWNER_CONFIRMATION') events.push({ id: `plan-recommendation-${item.id}`, onboardingId: item.id, branchId: item.branchId, type: 'PLAN_RECOMMENDATION', severity: 'INFO', title: `Plan recommendation - ${item.branchName || 'Branch'}`, message: 'Super Admin suggested a plan after reviewing this branch. Your current plan stays selected until you confirm.', createdAt: item.visitCompletedAt || item.updatedAt, recommendedPlanId: item.recommendedPlanId, recommendedPlanName: item.recommendedPlanName, recommendedPlanCode: item.recommendedPlanCode, recommendedPlanDescription: item.recommendedPlanDescription, recommendedPlanPrice: item.recommendedPlanPrice, recommendedPlanCurrencyCode: item.recommendedPlanCurrencyCode, recommendedPlanBillingCycle: item.recommendedPlanBillingCycle, recommendedPlanTrialDays: item.recommendedPlanTrialDays, recommendedPlanMonthlyVisitLimit: item.recommendedPlanMonthlyVisitLimit, recommendedPlanUserLimit: item.recommendedPlanUserLimit, recommendedPlanBedCapacity: item.recommendedPlanBedCapacity, recommendedPlanStatus: item.recommendedPlanStatus, recommendedPlanCompanyName: item.recommendedPlanCompanyName, planName: item.planName, planCode: item.planCode, planDescription: item.planDescription, planPrice: item.planPrice, planCurrencyCode: item.planCurrencyCode, planBillingCycle: item.planBillingCycle, planTrialDays: item.planTrialDays, planMonthlyVisitLimit: item.planMonthlyVisitLimit, planUserLimit: item.planUserLimit, planBedCapacity: item.planBedCapacity, planStatus: item.planStatus, planCompanyName: item.planCompanyName, monthlyVisitsEstimate: item.monthlyVisitsEstimate, systemUsersEstimate: item.systemUsersEstimate, planRecommendationStatus: item.planRecommendationStatus, verifiedCapacity: item.verifiedCapacity, bedCapacity: item.bedCapacity });
    if (item.invitationId && item.invitedAt) events.push({ id: `invitation-sent-${item.id}`, onboardingId: item.id, branchId: item.branchId, type: 'INVITATION_SENT', severity: 'INFO', title: `Hospital Admin invitation sent - ${item.branchName || 'Branch'}`, message: `Invitation sent to ${item.adminEmail || 'the assigned Hospital Admin'}.`, createdAt: item.invitedAt, invitationId: item.invitationId });
    if (loggedInAdminBranchIds.has(item.branchId)) events.push({ id: `admin-login-${item.id}`, onboardingId: item.id, branchId: item.branchId, type: 'ADMIN_FIRST_LOGIN', severity: 'INFO', title: `Hospital Admin logged in - ${item.branchName || 'Branch'}`, message: 'The Hospital Admin has successfully logged in for this branch.', createdAt: adminItems.find((admin) => (admin.branchIds || []).includes(item.branchId))?.lastLoginAt || item.activatedAt || item.updatedAt });
    if (item.onboardingStatus === 'COMPLETED') events.push({ id: `started-${item.id}`, onboardingId: item.id, branchId: item.branchId, type: 'SUBSCRIPTION_STARTED', severity: 'INFO', title: `Subscription started - ${item.branchName || 'Branch'}`, message: 'The subscription started after the Hospital Admin first logged in.', createdAt: item.activatedAt || item.updatedAt });
    return events;
  });
  const allAlerts = [...visitRequestAlerts, ...invitationAvailableAlerts, ...backendInvitationAlerts, ...onboardingAlerts, ...activeSubscriptionInviteAlerts, ...activeAlerts.filter((alert) =>
    alert.type !== 'SUBSCRIPTION_PENDING'
    && !['BRANCH_VISIT_SCHEDULED', 'BRANCH_PLAN_RECOMMENDED', 'BRANCH_ADMIN_INVITED', 'BRANCH_ADMIN_INVITE_AVAILABLE', 'BRANCH_SUBSCRIPTION_STARTED'].includes(alert.type)
    && alert.type !== 'VISIT_REQUEST'
      && alert.type !== 'CAPACITY_VERIFIED'
      && alert.type !== 'INVITE_ADMIN'
      && !((invitationAvailableBranchIds.has(alert.branchId) || adminInviteBranchIds.has(alert.branchId))
      && ['PAYMENT_PENDING', 'SUBSCRIPTION_PENDING'].includes(alert.type))
    && !(alert.type === 'INVITATION_PENDING' && loggedInAdminBranchIds.has(alert.branchId)))]
    .map((alert, index) => {
      // Some computed alerts (for example visit usage thresholds) have no DB ID.
      // Keep their key stable so read state survives refreshes and reordering.
      const alertKey = String(alert.id || `${alert.type}-${alert.branchId || 'org'}-${alert.thresholdPercent ?? alert.currentUsagePercent ?? ''}`);
      const legacyAlertKey = String(alert.id || `${alert.type}-${alert.branchId || 'org'}-${index}`);
      return {
        ...alert,
        key: alertKey,
        read: readOverrides[alertKey] ?? readOverrides[legacyAlertKey] ?? Boolean(alert.readAt),
      };
    });
  const visibleAlerts = allAlerts.filter((alert) => filter === 'ALL' || (filter === 'READ' ? alert.read : !alert.read));
  useEffect(() => {
    if (!notificationBranchId || !visibleAlerts.length) return;
    const alert = allAlerts.find((item) => item.branchId === notificationBranchId);
    if (!alert) return;
    setDetails(alert);
    navigate(location.pathname, { replace: true, state: null });
  }, [allAlerts, location.pathname, navigate, notificationBranchId, visibleAlerts.length]);
  const groupedAlerts = useMemo(() => {
    const today = new Date();
    const yesterday = new Date(today);
    yesterday.setDate(today.getDate() - 1);
    const groups = new Map();
    for (const alert of visibleAlerts) {
      const dateValue = alert.createdAt ? new Date(alert.createdAt) : today;
      const dayKey = dateValue.toDateString();
      const title = dayKey === today.toDateString() ? 'Today' : dayKey === yesterday.toDateString() ? 'Yesterday' : dateValue.toLocaleDateString();
      if (!groups.has(title)) groups.set(title, []);
      groups.get(title).push(alert);
    }
    return [...groups.entries()];
  }, [visibleAlerts]);
  return (
    <Page
      title="Alerts & Notifications"
      description="Subscription, payment and operational alerts for your organization."
      icon={ShieldCheck}
    >
      <LoadingOrError query={query}>
        {() => (
          <div className="space-y-4">
            {onboardings.isError && <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900"><span>Branch visit updates could not be loaded, so a newly scheduled visit may not appear yet. {onboardings.error?.message}</span><button type="button" onClick={() => onboardings.refetch()} className="rounded-lg border border-amber-300 bg-white px-3 py-1.5 font-semibold">Retry</button></div>}
            <section className="flex justify-end rounded-xl border border-slate-200 bg-white p-3 shadow-sm">
              <label className="flex items-center gap-2 text-sm text-slate-600">Show
                <select value={filter} onChange={(event) => setFilter(event.target.value)} className="rounded-lg border border-slate-200 bg-white px-3 py-2"><option value="ALL">All</option><option value="READ">Read</option><option value="UNREAD">Unread</option></select>
              </label>
            </section>
            {groupedAlerts.length ? groupedAlerts.map(([group, items]) => (
              <section key={group}>
                <h2 className="mb-2 px-1 text-sm font-semibold text-slate-500">{group}</h2>
                <ul className="divide-y divide-slate-100 overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
                  {items.map((alert) => {
                    return <li key={alert.key} className={`flex flex-wrap items-center gap-3 px-4 py-3.5 ${alert.read ? 'bg-white' : 'bg-blue-50/30'}`}>
                      <div className="min-w-0 flex-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <h3 className={`text-sm ${alert.read ? 'font-medium text-slate-700' : 'font-bold text-slate-900'}`}>{alert.title}</h3>
                        </div>
                      </div>
                      <time className="text-xs text-slate-400">{alert.createdAt ? new Date(alert.createdAt).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) : ''}</time>
                      <button type="button" onClick={() => setDetails(alert)} className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">Details</button>
                    </li>;
                  })}
                </ul>
              </section>
            )) : <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500">No {filter === 'ALL' ? 'active' : filter.toLowerCase()} notifications.</div>}
          </div>
        )}
      </LoadingOrError>
      {details && (() => {
        const detailInvitations = invitationItems.filter((item) => item.branchId === details.branchId && item.roleCode === 'HOSPITAL_ADMIN');
        const detailInvitation = detailInvitations.find((item) => ['PENDING', 'ACCEPTED'].includes(String(item.status || '').toUpperCase()));
        const needsInvite = details.type === 'INVITE_ADMIN' && details.invitationEligible && !detailInvitation;
        const awaitingPlanDecision = details.type === 'PLAN_RECOMMENDATION' && details.planRecommendationStatus === 'PENDING_OWNER_CONFIRMATION';
        const isRead = readOverrides[details.key] ?? Boolean(details.readAt);
        const planCards = [
          {
            title: 'Current plan',
            name: details.planName,
            code: details.planCode,
            description: details.planDescription,
            price: details.planPrice ?? details.amountDue,
            currency: details.planCurrencyCode || details.currencyCode,
            billingCycle: details.planBillingCycle,
            trialDays: details.planTrialDays,
            monthlyVisitLimit: details.planMonthlyVisitLimit,
            userLimit: details.planUserLimit,
            bedCapacity: details.planBedCapacity,
            status: details.planStatus,
            company: details.planCompanyName,
          },
          {
            title: 'Recommended plan',
            name: details.recommendedPlanName,
            code: details.recommendedPlanCode,
            description: details.recommendedPlanDescription,
            price: details.recommendedPlanPrice,
            currency: details.recommendedPlanCurrencyCode,
            billingCycle: details.recommendedPlanBillingCycle,
            trialDays: details.recommendedPlanTrialDays,
            monthlyVisitLimit: details.recommendedPlanMonthlyVisitLimit,
            userLimit: details.recommendedPlanUserLimit,
            bedCapacity: details.recommendedPlanBedCapacity,
            status: details.recommendedPlanStatus,
            company: details.recommendedPlanCompanyName,
          },
        ];
        const formatLimit = (value) => value == null ? 'Unlimited' : Number(value).toLocaleString();
        const recommendationPanel = details.type === 'PLAN_RECOMMENDATION' ? (
          <section className="mt-5 rounded-2xl border border-blue-200 bg-blue-50/70 p-4 sm:p-5">
            <div>
              <h3 className="text-base font-semibold text-slate-900">Plan comparison</h3>
            </div>
            <div className="mt-4 grid gap-3 lg:grid-cols-2">
              {planCards.map((plan, index) => (
                <article key={plan.title} className={`rounded-xl border bg-white p-4 ${index === 1 ? 'border-blue-300 shadow-sm' : 'border-slate-200'}`}>
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <p className={`text-xs font-semibold uppercase tracking-wide ${index === 1 ? 'text-blue-700' : 'text-slate-500'}`}>{plan.title}</p>
                      <h4 className="mt-1 text-lg font-bold text-slate-900">{plan.name || 'Plan details unavailable'}</h4>
                    </div>
                  </div>
                  <dl className="mt-4 grid grid-cols-2 gap-x-4 gap-y-3 border-t border-slate-100 pt-3 text-sm">
                    <div><dt className="text-xs text-slate-500">Authorized company</dt><dd className="mt-0.5 font-semibold text-slate-900">{plan.company || 'Not provided'}</dd></div>
                    <div><dt className="text-xs text-slate-500">Plan code</dt><dd className="mt-0.5 break-all font-semibold text-slate-900">{plan.code || 'Not provided'}</dd></div>
                    <div><dt className="text-xs text-slate-500">Plan status</dt><dd className="mt-0.5 font-semibold capitalize text-slate-900">{plan.status ? plan.status.toLowerCase() : 'Not provided'}</dd></div>
                    <div><dt className="text-xs text-slate-500">Price</dt><dd className="mt-0.5 font-semibold text-slate-900">{plan.price == null ? 'Price on request' : `${plan.currency || 'INR'} ${Number(plan.price).toLocaleString()}`}</dd></div>
                    <div><dt className="text-xs text-slate-500">Billing cycle</dt><dd className="mt-0.5 font-semibold text-slate-900">{plan.billingCycle ? plan.billingCycle.replaceAll('_', ' ').toLowerCase() : 'Not specified'}</dd></div>
                    <div><dt className="text-xs text-slate-500">Free trial</dt><dd className="mt-0.5 font-semibold text-slate-900">{plan.trialDays == null ? 'Not specified' : `${plan.trialDays} days`}</dd></div>
                    <div><dt className="text-xs text-slate-500">Monthly visits</dt><dd className="mt-0.5 font-semibold text-slate-900">{formatLimit(plan.monthlyVisitLimit)}</dd></div>
                    <div><dt className="text-xs text-slate-500">System users</dt><dd className="mt-0.5 font-semibold text-slate-900">{formatLimit(plan.userLimit)}</dd></div>
                  </dl>
                  <p className="mt-3 border-t border-slate-100 pt-3 text-xs leading-5 text-slate-600">{plan.description || 'No additional plan description provided.'}</p>
                </article>
              ))}
            </div>
          </section>
        ) : null;
        const showsVisitTimeline = ['VISIT_REQUEST', 'VISIT_SCHEDULED', 'VISIT_IN_PROGRESS', 'CAPACITY_VERIFIED'].includes(details.type);
        const showsScheduledVisit = ['VISIT_SCHEDULED', 'VISIT_IN_PROGRESS', 'CAPACITY_VERIFIED'].includes(details.type);
        return (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/50 p-3 sm:p-5">
            <section
              role="dialog"
              aria-modal="true"
              aria-labelledby="owner-alert-detail-title"
              className="flex max-h-[92vh] w-full max-w-4xl flex-col overflow-hidden rounded-2xl bg-white shadow-2xl"
            >
              <header className="flex shrink-0 items-start justify-between gap-4 border-b border-slate-200 px-5 py-4 sm:px-7">
                <div className="min-w-0">
                  <p className="text-xs font-semibold uppercase tracking-wide text-blue-700">Notification details</p>
                  <h2 id="owner-alert-detail-title" className="mt-1 text-lg font-bold text-slate-900">{details.title}</h2>
                </div>
                <button type="button" onClick={() => { setAlertRead(details.key, true); setDetails(null); }} className="shrink-0 rounded-lg border border-slate-200 px-3 py-1.5 text-sm font-medium text-slate-600 hover:bg-slate-50">Close</button>
              </header>
              <div className="min-h-0 flex-1 overflow-y-auto px-5 py-4 sm:px-7 sm:py-5">
                <p className="text-sm leading-6 text-slate-600">{details.message}</p>
                {recommendationPanel}
                {details.branchId && details.type !== 'PLAN_RECOMMENDATION' && <p className="mt-4 text-sm text-slate-600">Branch: <strong>{branchItems.find((branch) => branch.id === details.branchId)?.name || 'Main Branch'}</strong></p>}
                {showsVisitTimeline && <section className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-4"><h3 className="text-sm font-semibold text-slate-900">Visit details</h3><dl className="mt-3 space-y-2 text-sm"><div className="flex justify-between gap-4"><dt className="text-slate-500">Preferred date</dt><dd className="font-medium text-slate-800">{details.preferredVisitDate ? date(details.preferredVisitDate) : 'Not provided'}</dd></div><div className="flex justify-between gap-4"><dt className="text-slate-500">Scheduled visit</dt><dd className="font-medium text-slate-800">{details.scheduledVisitDate ? date(details.scheduledVisitDate) : 'Awaiting Super Admin schedule'}</dd></div><div className="flex justify-between gap-4"><dt className="text-slate-500">Verification person</dt><dd className="font-medium text-slate-800">{details.assignedVerificationPerson || 'Not assigned'}</dd></div><div className="flex justify-between gap-4"><dt className="text-slate-500">Visit status</dt><dd className="font-medium text-slate-800">{(details.visitStatus || (showsScheduledVisit ? details.type.replaceAll('VISIT_', '') : 'NOT SCHEDULED')).replaceAll('_', ' ')}</dd></div><div className="flex justify-between gap-4"><dt className="text-slate-500">Completed</dt><dd className="font-medium text-slate-800">{details.visitCompletedAt ? `${date(details.visitCompletedAt)} ${new Date(details.visitCompletedAt).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}` : 'Not completed'}</dd></div></dl>{showsScheduledVisit && <div className="mt-4 rounded-lg border border-blue-100 bg-white p-3 text-sm leading-6 text-slate-700"><h4 className="font-semibold text-slate-900">What happens next</h4><ol className="mt-2 list-decimal space-y-1 pl-5"><li>Keep the branch visit contact available on the scheduled date.</li><li>The Super Admin records the visit report and reviews the plan.</li><li>If a plan is recommended, accept or decline it here.</li><li>After required steps are complete, the Super Admin approves the branch and you can invite its Hospital Admin.</li></ol></div>}</section>}
                <p className="mt-4 border-t border-slate-100 pt-3 text-xs text-slate-400">{date(details.createdAt)}{details.createdAt ? ` - ${new Date(details.createdAt).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}` : ''}</p>
                {detailInvitation && <div className="mt-4 rounded-lg bg-slate-50 p-3 text-sm text-slate-700"><p>Hospital Admin invitation: <strong>{detailInvitation.status}</strong></p><p className="mt-1">Email: {detailInvitation.email}</p><p className="mt-1">Resent: {detailInvitation.resendCount || 0} {detailInvitation.resendCount === 1 ? 'time' : 'times'}</p>{detailInvitation.expiresAt && <p className="mt-1 text-xs text-slate-500">Expires {date(detailInvitation.expiresAt)}</p>}</div>}
                {resendError && <p role="alert" className="mt-3 text-sm text-red-700">{resendError}</p>}
              </div>
              {(awaitingPlanDecision || needsInvite || detailInvitation?.status === 'PENDING') && (
                <footer className="flex shrink-0 flex-wrap justify-end gap-2 border-t border-slate-200 bg-white px-5 py-4 sm:px-7">
                  {awaitingPlanDecision && <><button type="button" onClick={() => planDecision.mutate({ onboardingId: details.onboardingId, accepted: false })} disabled={planDecision.isPending} className="rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 disabled:opacity-50">Decline recommendation</button><button type="button" onClick={() => planDecision.mutate({ onboardingId: details.onboardingId, accepted: true })} disabled={planDecision.isPending} className="rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50">{planDecision.isPending ? 'Saving...' : 'Accept recommended plan'}</button></>}
                  {needsInvite && <button type="button" onClick={() => { setInviteTarget(details); setInviteError(''); }} disabled={!branchItems.length || branches.isLoading || organization.isLoading} className="rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50">Invite Hospital Admin</button>}
                  {detailInvitation?.status === 'PENDING' && <button type="button" onClick={() => { setResendError(''); resend.mutate(detailInvitation.id); }} disabled={resend.isPending} className="rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50">{resend.isPending ? 'Resending...' : 'Resend invitation'}</button>}
                </footer>
              )}
            </section>
          </div>
        );
      })()}
      {inviteTarget !== null && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/40 p-4">
          <form
            role="dialog"
            aria-modal="true"
            onSubmit={(event) => { event.preventDefault(); invite.mutate({ onboardingId: inviteTarget.onboardingId, branchId: inviteTarget.branchId, email: adminEmail }); }}
            className="w-full max-w-md space-y-4 rounded-2xl bg-white p-6 shadow-xl"
          >
            <div>
              <h2 className="text-lg font-bold">Invite Hospital Admin</h2>
              <p className="mt-1 text-sm text-slate-500">Branch: <strong>{branchItems.find((branch) => branch.id === inviteTarget?.branchId)?.name || 'Main Branch'}</strong></p>
            </div>
            <label className="block text-sm font-medium">Hospital Admin email
              <input required type="email" value={adminEmail} onChange={(event) => setAdminEmail(event.target.value)} className="mt-1 w-full rounded-lg border p-2" />
            </label>
            {inviteError && <p role="alert" className="text-sm text-red-700">{inviteError}</p>}
            <div className="flex justify-end gap-3">
              <button type="button" onClick={() => setInviteTarget(null)} className="rounded-lg border px-4 py-2 text-sm">Cancel</button>
              <button disabled={invite.isPending} className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{invite.isPending ? 'Sending...' : 'Send invitation'}</button>
            </div>
          </form>
        </div>
      )}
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
            Use &quot;Forgot password&quot; from the sign-in page to reset your password. Signing out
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
                    <td className="p-3">{doctor.specialization || '-'}</td>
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
