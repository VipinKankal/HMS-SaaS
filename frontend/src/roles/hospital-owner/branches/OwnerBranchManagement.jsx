import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ChevronRight, Mail, Plus, X } from 'lucide-react';
import {
  getOnboardingInvitation,
  getOwnerDashboard,
  getOwnerSubscriptions,
  getStaffDirectory,
  listBranches,
  listOnboardings,
  sendOnboardingInvitation,
} from '../../../api/owner.api';
import BranchDetailsDrawer from '../../super-admin/branches/components/BranchDetailsDrawer';
import BranchFilters from '../../super-admin/branches/components/BranchFilters';
import BranchStatusBadge, {
  displayStatus,
} from '../../super-admin/branches/components/BranchStatusBadge';
import BranchSummaryCards from '../../super-admin/branches/components/BranchSummaryCards';
import BranchTabs from '../../super-admin/branches/components/BranchTabs';
import { Wizard } from './OwnerBranches';

function InviteDialog({ item, pending, error, onClose, onSend }) {
  const [email, setEmail] = useState(item.adminEmail || '');
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/40 p-4">
      <div
        role="dialog"
        aria-modal="true"
        className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl"
      >
        <div className="flex justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold">Invite Hospital Admin</h2>
            <p className="mt-1 text-sm text-slate-500">
              Send a secure account-setup link for {item.branchName}.
            </p>
          </div>
          <button onClick={onClose} aria-label="Close">
            <X size={20} />
          </button>
        </div>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            onSend(email);
          }}
          className="mt-5 space-y-4"
        >
          <label className="block text-sm font-medium">
            Hospital Admin email
            <input
              required
              autoFocus
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="mt-1 w-full rounded-lg border p-2"
            />
          </label>
          {error && <p className="text-sm text-red-700">{error}</p>}
          <div className="flex justify-end gap-3">
            <button type="button" onClick={onClose} className="rounded-lg border px-4 py-2 text-sm">
              Cancel
            </button>
            <button
              disabled={pending}
              className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white"
            >
              {pending ? 'Sending…' : 'Send invitation'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function Card({ item, pending, hospitalAdmins = [], onDetails, onInvite }) {
  const visitComplete = !item.visitRequired || item.visitStatus === 'COMPLETED';
  const canInvite = ['APPROVED', 'ACTIVATED'].includes(item.status) && visitComplete
    && !item.invitationLocked && !item.invitationId;
  const invitation = useQuery({
    queryKey: ['owner', 'invitation', item.id],
    queryFn: () => getOnboardingInvitation(item.id),
    enabled: Boolean(item.invitationId),
    refetchInterval: (q) => (q.state.data?.invitationStatus === 'ACCEPTED' ? false : 15000),
  });
  const accepted = invitation.data?.invitationStatus === 'ACCEPTED';
  const adminLoggedIn = Boolean(item.adminLoggedIn) || hospitalAdmins.some((admin) =>
    admin.lastLoginAt && (admin.branchIds?.includes?.(item.branchId) || admin.branchId === item.branchId));
  const subscription = item.subscription || {};
  const subscriptionActive = subscription.status === 'ACTIVE';
  const days = subscription.currentPeriodEnd
    ? Math.max(0, Math.ceil((new Date(subscription.currentPeriodEnd) - Date.now()) / 86400000))
    : null;
  const period = subscription.billingCycle
    ? subscription.billingCycle.replaceAll('_', ' ').toLowerCase()
    : '1 month';
  const location = [item.city, item.state].filter(Boolean).join(', ') || 'Location pending';
  const standaloneBranch = String(item.id).startsWith('branch-');
  return (
    <article className="flex flex-col rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="truncate font-bold text-slate-900">{item.branchName}</h2>
          <p className="mt-1 truncate text-sm text-slate-500">{location}</p>
        </div>
        <div className="flex flex-col items-end gap-1">
          <span className="text-[9px] font-semibold uppercase tracking-wide text-slate-400">Branch status</span>
          <BranchStatusBadge item={item} />
        </div>
      </div>
      
      {adminLoggedIn && subscriptionActive ? (
<dl className="mt-5 grid grid-cols-2  gap-4 border-y border-slate-100 py-4 text-sm">
          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-400">Plan</dt>
            <dd className="mt-1 font-semibold text-slate-800">
              {item.planName || subscription.planName || 'Basic'} · {period} plan
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-400">
              Remaining
            </dt>
            <dd className="mt-1 font-semibold text-emerald-700">
              {days == null ? '—' : days + ' days'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-400">
              Patient visits
            </dt>
            <dd className="mt-1 font-semibold text-slate-800">
              {subscription.visitsConsumed ?? 0} / {subscription.visitsAllowance ?? '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-400">
              Subscription
            </dt>
            <dd className={`mt-1 font-semibold ${subscription.status === 'ACTIVE' ? 'text-emerald-700' : 'text-amber-700'}`}>
              {subscription.status || 'No subscription'}
            </dd>
          </div>
        </dl>
      ) : adminLoggedIn || standaloneBranch ? null : (
        <p className="mt-5 border-y border-slate-100 py-4 text-sm text-slate-600">
          Visit: {item.scheduledVisitDate || 'Awaiting Super Admin schedule'} ·{' '}
          {(item.visitStatus || 'NOT SCHEDULED').replaceAll('_', ' ')}
        </p>
      )}
      
      <div className="flex items-start justify-between gap-3 mt-1">
        <button
          onClick={() => onDetails(item)}
          className="inline-flex items-center gap-1 rounded-lg px-2 py-2 text-xs font-semibold text-slate-600 hover:bg-slate-100"
        >
          Details <ChevronRight size={15} />
        </button>
        {canInvite && (
          <button
            onClick={() => onInvite(item)}
            disabled={pending}
            className="inline-flex items-center gap-1 rounded-lg bg-blue-600 px-3 py-2 text-xs font-semibold text-white"
          >
            <Mail size={14} />
            Invite Hospital Admin
          </button>
        )}
        {item.invitationId && !accepted && (
          <p className="ml-auto text-right text-xs text-blue-700">
            Invitation sent
            <br />
            <span className="font-medium">{item.adminEmail}</span>
          </p>
        )}
        {accepted && (
          <p className="ml-auto text-right text-xs leading-5 text-slate-500 dark:text-slate-400">
            Hospital Admin
            <br />
            <span className="font-semibold text-emerald-700">{item.adminEmail}</span>
          </p>
        )}
      </div>
    </article>
  );
}

export default function OwnerBranchManagement() {
  const client = useQueryClient();
  const [open, setOpen] = useState(false);
  const [tab, setTab] = useState('ACTIVE');
  const [search, setSearch] = useState('');
  const [view, setView] = useState('grid');
  const [details, setDetails] = useState(null);
  const [target, setTarget] = useState(null);
  const branches = useQuery({
    queryKey: ['owner', 'branches'],
    queryFn: () => listBranches({ page: 0, size: 100 }),
  });
  const onboardings = useQuery({ queryKey: ['owner', 'onboarding'], queryFn: listOnboardings });
  const subscriptions = useQuery({
    queryKey: ['owner', 'subscriptions'],
    queryFn: getOwnerSubscriptions,
  });
  const hospitalAdmins = useQuery({
    queryKey: ['owner', 'branch-detail-admins'],
    queryFn: () => getStaffDirectory({ page: 0, size: 100, roleCode: 'HOSPITAL_ADMIN' }),
  });
  const dashboard = useQuery({
    queryKey: ['owner', 'dashboard'],
    queryFn: getOwnerDashboard,
  });
  const invite = useMutation({
    mutationFn: sendOnboardingInvitation,
    onSuccess: () => {
      client.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
      setTarget(null);
    },
  });
  const records = useMemo(() => {
    const subscriptionList = Array.isArray(subscriptions.data)
      ? subscriptions.data
      : subscriptions.data?.content || subscriptions.data?.items || subscriptions.data?.data?.content || [];
    const allSubscriptions = subscriptionList.filter((s) => ['ACTIVE', 'PENDING', 'TRIAL'].includes(s.status));
    const rank = (subscription) => subscription.status === 'ACTIVE' ? 0 : subscription.status === 'PENDING' ? 1 : 2;
    const plans = new Map();
    allSubscriptions.filter((s) => s.branchId).forEach((subscription) => {
      const current = plans.get(subscription.branchId);
      if (!current || rank(subscription) < rank(current)) plans.set(subscription.branchId, subscription);
    });
    const organizationSubscription = allSubscriptions.filter((s) => !s.branchId).sort((a, b) => rank(a) - rank(b))[0];
    const subscriptionFor = (branchId) => plans.get(branchId)
      || organizationSubscription
      || null;
    const onboardingList = Array.isArray(onboardings.data)
      ? onboardings.data
      : onboardings.data?.content || onboardings.data?.items || onboardings.data?.data?.content || [];
    const branchList = Array.isArray(branches.data)
      ? branches.data
      : branches.data?.content || branches.data?.items || branches.data?.data?.content || [];
    const requests = onboardingList
      .filter((x) => x.status !== 'CANCELLED')
      .map((x) => ({ ...x, subscription: subscriptionFor(x.branchId) }));
    const ids = new Set(requests.map((x) => x.branchId));
    const standalone = branchList
      .filter((b) => !ids.has(b.id))
      .map((b) => ({
        id: 'branch-' + b.id,
        branchId: b.id,
        branchName: b.name,
        status: b.status,
        planName: subscriptionFor(b.id)?.planName || 'No subscription',
        city: b.city,
        state: b.state,
        createdAt: b.createdAt,
        subscription: subscriptionFor(b.id),
      }));
    return [...requests, ...standalone];
  }, [branches.data, onboardings.data, subscriptions.data]);
  const adminList = Array.isArray(hospitalAdmins.data)
    ? hospitalAdmins.data
    : hospitalAdmins.data?.content || hospitalAdmins.data?.items || hospitalAdmins.data?.data?.content || [];
  const dashboardBranchSummaries = dashboard.data?.branchSummaries || dashboard.data?.branches || [];
  const adminLoggedInBranchIds = new Set([
    ...adminList.flatMap((admin) => admin.lastLoginAt
      ? [...(admin.branchIds || []), ...(admin.branchId ? [admin.branchId] : [])]
      : []),
    ...dashboardBranchSummaries.filter((branch) => branch.adminLoggedIn).map((branch) => branch.branchId),
  ]);
  const ownerRecords = records.map((item) => {
    const adminLoggedIn = adminLoggedInBranchIds.has(item.branchId);
    const subscriptionActive = item.subscription?.status === 'ACTIVE';
    return {
      ...item,
      adminLoggedIn,
      status: adminLoggedIn && subscriptionActive ? 'ACTIVE' : 'INACTIVE',
    };
  }).filter((item) => item.adminLoggedIn && item.subscription?.status === 'ACTIVE');
  const loading = branches.isLoading || onboardings.isLoading || subscriptions.isLoading || hospitalAdmins.isLoading || dashboard.isLoading;
  // Keep onboarding cards visible before an Admin logs in so Owners can follow
  // visit, recommendation, approval and invitation steps. Only operational
  // summary metrics are restricted to branches with an active Admin session.
  const visibleRequests = records
    .map((item) => {
      const adminLoggedIn = adminLoggedInBranchIds.has(item.branchId);
      return {
        ...item,
        adminLoggedIn,
        status: adminLoggedIn && item.subscription?.status === 'ACTIVE' ? 'ACTIVE' : item.status,
      };
    })
    .filter((item) =>
      displayStatus(item) === tab &&
      [item.branchName, item.city, item.state, item.planName]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
        .includes(search.trim().toLowerCase()),
    );
  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Branch Management</h1>
          <p className="mt-1 text-sm text-slate-500">Track your branches and setup requests.</p>
        </div>
        <button
          onClick={() => setOpen(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white"
        >
          <Plus size={16} />
          Add branch
        </button>
      </div>
      <BranchSummaryCards items={ownerRecords} ownerOperational />
      <BranchTabs tab={tab} onChange={setTab} visibleTabs={['ACTIVE', 'INACTIVE']} />
      <BranchFilters search={search} onSearch={setSearch} view={view} onView={setView} />
      {loading && <div className="h-56 animate-pulse rounded-2xl bg-slate-200" />}
      {!loading && (
        <div className={view === 'grid' ? 'grid gap-4 md:grid-cols-2 xl:grid-cols-3' : 'space-y-3'}>
          {visibleRequests.map((item) => (
            <Card
              key={item.id}
              item={item}
              pending={invite.isPending}
              hospitalAdmins={adminList}
              onDetails={setDetails}
              onInvite={setTarget}
            />
          ))}
        </div>
      )}
      {details && <BranchDetailsDrawer item={details} onClose={() => setDetails(null)} ownerView={String(details?.id).startsWith('branch-')} hospitalAdmins={adminList} />}
      {open && <Wizard onClose={() => setOpen(false)} />}{' '}
      {target && (
        <InviteDialog
          item={target}
          pending={invite.isPending}
          error={invite.error?.message}
          onClose={() => setTarget(null)}
          onSend={(email) => invite.mutate({ id: target.id, email })}
        />
      )}
    </div>
  );
}
