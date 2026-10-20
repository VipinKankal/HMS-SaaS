import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ChevronRight, Mail, Plus, X } from 'lucide-react';
import {
  getOnboardingInvitation,
  getOwnerSubscriptions,
  listBranches,
  listOnboardings,
  sendOnboardingInvitation,
} from '../../../../services/owner';
import BranchDetailsDrawer from '../../../../platform/super-admin/components/branch-management/BranchDetailsDrawer';
import BranchFilters from '../../../../platform/super-admin/components/branch-management/BranchFilters';
import BranchStatusBadge, {
  displayStatus,
} from '../../../../platform/super-admin/components/branch-management/BranchStatusBadge';
import BranchSummaryCards from '../../../../platform/super-admin/components/branch-management/BranchSummaryCards';
import BranchTabs from '../../../../platform/super-admin/components/branch-management/BranchTabs';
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

function Card({ item, pending, onDetails, onInvite }) {
  const canInvite = item.status === 'APPROVED' && !item.invitationLocked && !item.invitationId;
  const invitation = useQuery({
    queryKey: ['owner', 'invitation', item.id],
    queryFn: () => getOnboardingInvitation(item.id),
    enabled: Boolean(item.invitationId),
    refetchInterval: (q) => (q.state.data?.invitationStatus === 'ACCEPTED' ? false : 15000),
  });
  const accepted = invitation.data?.invitationStatus === 'ACCEPTED';
  const active = ['APPROVED', 'ACTIVATED', 'INVITED', 'ACCEPTED'].includes(item.status);
  const subscription = item.subscription || {};
  const days = subscription.currentPeriodEnd
    ? Math.max(0, Math.ceil((new Date(subscription.currentPeriodEnd) - Date.now()) / 86400000))
    : null;
  const period = subscription.billingCycle
    ? subscription.billingCycle.replaceAll('_', ' ').toLowerCase()
    : '1 month';
  const location = [item.city, item.state].filter(Boolean).join(', ') || 'Location pending';
  return (
    <article className="flex flex-col rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="truncate font-bold text-slate-900">{item.branchName}</h2>
          <p className="mt-1 truncate text-sm text-slate-500">{location}</p>
        </div>
        <BranchStatusBadge item={item} />
      </div>
      
      {active ? (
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
            <dd className="mt-1 font-semibold text-emerald-700">Active</dd>
          </div>
        </dl>
      ) : (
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
  const [tab, setTab] = useState('ALL');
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
  const invite = useMutation({
    mutationFn: sendOnboardingInvitation,
    onSuccess: () => {
      client.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
      setTarget(null);
    },
  });
  const records = useMemo(() => {
    const plans = new Map(
      (subscriptions.data || []).filter((s) => s.branchId).map((s) => [s.branchId, s]),
    );
    const requests = (onboardings.data || [])
      .filter((x) => x.status !== 'CANCELLED')
      .map((x) => ({ ...x, subscription: plans.get(x.branchId) }));
    const ids = new Set(requests.map((x) => x.branchId));
    const standalone = (branches.data?.content || [])
      .filter((b) => !ids.has(b.id))
      .map((b) => ({
        id: 'branch-' + b.id,
        branchId: b.id,
        branchName: b.name,
        status: b.status,
        planName: plans.get(b.id)?.planName || 'No subscription',
        city: b.city,
        state: b.state,
        createdAt: b.createdAt,
        subscription: plans.get(b.id),
      }));
    return [...requests, ...standalone];
  }, [branches.data, onboardings.data, subscriptions.data]);
  const visible = records.filter(
    (x) =>
      (tab === 'ALL' || displayStatus(x) === tab) &&
      [x.branchName, x.city, x.state, x.planName]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
        .includes(search.trim().toLowerCase()),
  );
  const loading = branches.isLoading || onboardings.isLoading || subscriptions.isLoading;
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
      <BranchSummaryCards items={records} />
      <BranchTabs tab={tab} onChange={setTab} />
      <BranchFilters search={search} onSearch={setSearch} view={view} onView={setView} />
      {loading && <div className="h-56 animate-pulse rounded-2xl bg-slate-200" />}
      {!loading && (
        <div className={view === 'grid' ? 'grid gap-4 md:grid-cols-2 xl:grid-cols-3' : 'space-y-3'}>
          {visible.map((item) => (
            <Card
              key={item.id}
              item={item}
              pending={invite.isPending}
              onDetails={setDetails}
              onInvite={setTarget}
            />
          ))}
        </div>
      )}
      <BranchDetailsDrawer item={details} onClose={() => setDetails(null)} />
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
