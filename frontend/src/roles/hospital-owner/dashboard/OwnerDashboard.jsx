import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Building2,
  CalendarCheck,
  CheckCircle2,
  CreditCard,
  TrendingUp,
  Users,
} from 'lucide-react';
import { useSession } from '../../../shared/hooks/useSession';
import { getOwnerDashboard, getOwnerSubscriptions } from '../../../api/owner.api';
import { notificationApi } from '../../../api/notification.api';
import {
  notificationKeys,
  useNotificationCenter,
} from '../../../shared/notifications/useNotifications';

const number = (value) => Number(value || 0).toLocaleString();
const money = (value, currency = 'INR') =>
  value == null
    ? '—'
    : new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(Number(value));

function Metric({ icon: Icon, label, value, detail, tone = 'blue' }) {
  const tones = {
    blue: 'bg-blue-50 text-blue-700',
    green: 'bg-emerald-50 text-emerald-700',
    amber: 'bg-amber-50 text-amber-700',
    violet: 'bg-violet-50 text-violet-700',
  };
  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex items-center justify-between gap-3">
        <p className="text-sm font-medium text-slate-500">{label}</p>
        <span className={`rounded-xl p-2.5 ${tones[tone]}`}>
          <Icon size={18} />
        </span>
      </div>
      <p className="mt-3 text-3xl font-bold tracking-tight text-slate-950">{value}</p>
      {detail && <p className="mt-1 text-xs text-slate-500">{detail}</p>}
    </section>
  );
}

function SubscriptionBadge({ status }) {
  const pending = status === 'PENDING';
  const live = status === 'ACTIVE' || status === 'TRIAL';
  const style = pending
    ? 'bg-amber-50 text-amber-800'
    : live
      ? 'bg-emerald-50 text-emerald-800'
      : 'bg-slate-100 text-slate-600';
  return (
    <span className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${style}`}>
      {status || 'NONE'}
    </span>
  );
}

export default function OwnerDashboard() {
  const { organization } = useSession();
  const dashboard = useQuery({ queryKey: ['owner', 'dashboard'], queryFn: getOwnerDashboard });
  const notificationCenter = useNotificationCenter();
  const notifications = useQuery({
    queryKey: notificationKeys.list(notificationCenter.scope, 0, false, 4),
    queryFn: () => notificationApi.list({ page: 0, size: 4, unreadOnly: false }),
    enabled: Boolean(
      notificationCenter.scope && notificationCenter.scope !== 'anonymous:platform:ORG',
    ),
  });
  const subscriptions = useQuery({
    queryKey: ['owner', 'subscriptions'],
    queryFn: getOwnerSubscriptions,
  });
  const data = dashboard.data;
  const notificationItems = notifications.data?.content || [];
  const branchSummaries = data?.branchSummaries || [];
  const subscriptionItems = Array.isArray(subscriptions.data)
    ? subscriptions.data
    : subscriptions.data?.content ||
      subscriptions.data?.items ||
      subscriptions.data?.data?.content ||
      [];
  const currentSubscriptions = subscriptionItems.filter((subscription) =>
    ['ACTIVE', 'PENDING', 'TRIAL'].includes(subscription.status),
  );
  const branchRows = branchSummaries.map((branch) => {
    const branchSubscription =
      currentSubscriptions.find((subscription) => subscription.branchId === branch.branchId) ||
      currentSubscriptions.find((subscription) => !subscription.branchId);
    return {
      ...branch,
      subscriptionStatus: branchSubscription?.status || branch.subscriptionStatus,
    };
  });
  const visits = data?.totalVisitsConsumed ?? 0;
  const allowance = data?.totalVisitsAllowance ?? 0;
  const activeSubscriptions = data?.activeSubscriptions ?? 0;
  const pendingSubscriptions = data?.pendingSubscriptions ?? 0;
  const hasPending =
    pendingSubscriptions > 0 ||
    branchRows.some((branch) => branch.subscriptionStatus === 'PENDING');

  return (
    <div className="mx-auto max-w-[1500px] space-y-6 pb-8">
      <header className="flex flex-wrap items-end justify-between gap-4 rounded-2xl bg-gradient-to-r from-blue-700 via-blue-600 to-indigo-600 px-6 py-6 text-white shadow-sm sm:px-8">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-100">
            Owner overview
          </p>
          <h1 className="mt-2 text-2xl font-bold sm:text-3xl">
            Welcome, {organization?.name || 'Hospital Owner'}
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-blue-100">
            Your hospital status, subscription and key activity at a glance.
          </p>
        </div>
        <div className="flex items-center gap-2 text-xs text-blue-100">
          <span
            className={`h-2 w-2 rounded-full ${dashboard.isError ? 'bg-red-300' : 'bg-emerald-300'}`}
          />
          {dashboard.isFetching
            ? 'Refreshing data…'
            : dashboard.isError
              ? 'Data unavailable'
              : 'Live account overview'}
        </div>
      </header>

      {dashboard.isError && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
        >
          Unable to load dashboard data. Please try again.
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Metric
          icon={Building2}
          label="Branches active"
          value={`${data?.activeBranches ?? 0} / ${data?.totalBranches ?? 0}`}
          detail="Admin has logged in / total"
          tone="blue"
        />
        <Metric
          icon={CreditCard}
          label="Active subscriptions"
          value={number(activeSubscriptions)}
          detail={
            hasPending
              ? `${pendingSubscriptions || branchSummaries.filter((b) => b.subscriptionStatus === 'PENDING').length} pending activation`
              : 'Current plans'
          }
          tone={hasPending ? 'amber' : 'green'}
        />
        <Metric
          icon={CalendarCheck}
          label="Visits used"
          value={number(visits)}
          detail={allowance ? `of ${number(allowance)} included` : 'No active allowance'}
          tone="violet"
        />
        <Metric
          icon={TrendingUp}
          label="Revenue · 30 days"
          value={money(data?.totalRevenue, data?.currencyCode || 'INR')}
          detail="Paid invoices"
          tone="green"
        />
      </div>

      <div className="grid gap-6 xl:grid-cols-[minmax(0,1.5fr)_minmax(320px,0.9fr)]">
        <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 px-5 py-4 sm:px-6">
            <div>
              <h2 className="font-semibold text-slate-900">Branch readiness</h2>
              <p className="mt-1 text-xs text-slate-500">
                Branch counts as active after its Hospital Admin logs in.
              </p>
            </div>
            <Link
              to="/hospital-owner/branches"
              className="inline-flex items-center gap-1 text-sm font-semibold text-blue-700 hover:text-blue-900"
            >
              View branches <ArrowRight size={15} />
            </Link>
          </div>
          {dashboard.isLoading ? (
            <p className="p-6 text-sm text-slate-500">Loading branch status…</p>
          ) : branchRows.length ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[560px] text-left text-sm">
                <thead className="bg-slate-50 text-[11px] uppercase tracking-wide text-slate-500">
                  <tr>
                    <th className="px-5 py-3 font-semibold">Branch</th>
                    <th className="px-4 py-3 font-semibold">Admin access</th>
                    <th className="px-4 py-3 font-semibold">Subscription</th>
                    <th className="px-4 py-3 font-semibold">Visits</th>
                    <th className="px-5 py-3 text-right font-semibold">Usage</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {branchRows.map((branch) => {
                    const loggedIn =
                      branch.status === 'ADMIN_LOGGED_IN' || branch.adminLoggedIn === true;
                    return (
                      <tr key={branch.branchId || branch.branchName}>
                        <td className="px-5 py-3.5 font-semibold text-slate-900">
                          {branch.branchName || 'Branch'}
                        </td>
                        <td className="px-4 py-3.5">
                          <span
                            className={`inline-flex items-center gap-1.5 text-xs font-medium ${loggedIn ? 'text-emerald-700' : 'text-slate-500'}`}
                          >
                            {loggedIn ? <CheckCircle2 size={14} /> : <Users size={14} />}
                            {loggedIn ? 'Logged in' : 'Waiting for admin login'}
                          </span>
                        </td>
                        <td className="px-4 py-3.5">
                          <SubscriptionBadge status={branch.subscriptionStatus} />
                        </td>
                        <td className="px-4 py-3.5 text-slate-600">
                          {number(branch.visitsConsumed)}
                          {branch.visitsAllowance ? ` / ${number(branch.visitsAllowance)}` : ''}
                        </td>
                        <td className="px-5 py-3.5 text-right font-medium text-slate-700">
                          {branch.usagePercent ?? 0}%
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="p-6 text-sm text-slate-500">No branches are registered yet.</div>
          )}
        </section>

        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
          <div className="flex items-start justify-between gap-3">
            <div>
              <h2 className="font-semibold text-slate-900">Needs attention</h2>
              <p className="mt-1 text-xs text-slate-500">
                Important subscription and operations updates.
              </p>
            </div>
            <Link
              to="/hospital-owner/notifications"
              className="text-xs font-semibold text-blue-700 hover:text-blue-900"
            >
              All notifications
            </Link>
          </div>
          <div className="mt-4 space-y-3">
            {notifications.isLoading && (
              <p className="text-sm text-slate-500">Loading notifications…</p>
            )}
            {notifications.isError && (
              <p className="text-sm text-red-700">Unable to load notifications.</p>
            )}
            {!notifications.isLoading && !notifications.isError && !notificationItems.length && (
              <div className="flex items-center gap-3 rounded-xl bg-emerald-50 p-4 text-sm text-emerald-800">
                <CheckCircle2 size={18} />
                <span>No notifications right now.</span>
              </div>
            )}
            {notificationItems.map((item) => (
              <div key={item.id} className="rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                <p className="text-sm font-semibold text-slate-900">
                  {item.title || item.eventType}
                </p>
                <p className="mt-1 text-xs leading-5 text-slate-600">{item.body}</p>
              </div>
            ))}
          </div>
        </section>
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <Link
          to="/hospital-owner/hospital-admins"
          className="group flex items-center justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-blue-200 hover:shadow-md"
        >
          <div className="flex items-center gap-3">
            <span className="rounded-xl bg-blue-50 p-3 text-blue-700">
              <Users size={19} />
            </span>
            <div>
              <p className="font-semibold text-slate-900">Hospital Admins</p>
              <p className="mt-1 text-xs text-slate-500">
                {number(data?.activeAdmins)} active across your organization
              </p>
            </div>
          </div>
          <ArrowRight size={17} className="text-slate-400 group-hover:text-blue-700" />
        </Link>
        <Link
          to="/hospital-owner/reports"
          className="group flex items-center justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-blue-200 hover:shadow-md"
        >
          <div className="flex items-center gap-3">
            <span className="rounded-xl bg-violet-50 p-3 text-violet-700">
              <TrendingUp size={19} />
            </span>
            <div>
              <p className="font-semibold text-slate-900">Reports & analytics</p>
              <p className="mt-1 text-xs text-slate-500">
                Review usage, revenue and branch activity
              </p>
            </div>
          </div>
          <ArrowRight size={17} className="text-slate-400 group-hover:text-blue-700" />
        </Link>
      </div>
    </div>
  );
}
