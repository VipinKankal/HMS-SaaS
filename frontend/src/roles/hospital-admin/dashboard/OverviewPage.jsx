import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  Mail,
  RefreshCw,
  ShieldCheck,
  UserCheck,
  Users,
  UserX,
} from 'lucide-react';
import { getStaffDashboard, getRecentStaffAudit } from '../../../api/staff.api';
import { formatDateTime } from '../../../shared/utils/utils';
import {
  EmptyState,
  ErrorState,
  LoadingState,
  PageHead,
  Panel,
  Stat,
} from '../../../shared/components/ui';

function StatGrid({ dashboard }) {
  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
      <Stat label="Total staff" value={dashboard.totalStaff} hint={`${dashboard.activeStaff} employed`} tone="blue" icon={Users} />
      <Stat
        label="Active logins"
        value={dashboard.activeLoginAccounts}
        hint={`${dashboard.pendingActivationAccounts} awaiting activation`}
        tone="emerald"
        icon={ShieldCheck}
      />
      <Stat
        label="Pending invitations"
        value={dashboard.pendingInvitations}
        hint={`${dashboard.expiredInvitations} expired · ${dashboard.failedInvitations} failed`}
        tone="amber"
        icon={Mail}
      />
      <Stat
        label="Incomplete onboarding"
        value={dashboard.incompleteOnboarding}
        hint={`${dashboard.pendingDocumentVerifications} documents to verify`}
        tone="red"
        icon={UserX}
      />
    </div>
  );
}

function AccountHealth({ dashboard }) {
  const rows = [
    { label: 'Suspended accounts', value: dashboard.suspendedAccounts },
    { label: 'Disabled accounts', value: dashboard.disabledAccounts },
    { label: 'Inactive staff (no login)', value: dashboard.inactiveStaff },
    { label: 'Active login accounts', value: dashboard.activeLoginAccounts },
  ];
  return (
    <Panel title="Account health" description="Login account state across your assigned branches">
      <ul className="divide-y divide-slate-100">
        {rows.map((row) => (
          <li key={row.label} className="flex items-center justify-between px-4 py-3 text-sm">
            <span className="text-slate-600">{row.label}</span>
            <span className="font-semibold tabular-nums text-slate-900">{row.value}</span>
          </li>
        ))}
      </ul>
    </Panel>
  );
}

function Distribution({ title, description, items, emptyLabel }) {
  const max = Math.max(1, ...items.map((item) => item.count));
  return (
    <Panel title={title} description={description}>
      {items.length === 0 ? (
        <EmptyState title={emptyLabel} />
      ) : (
        <ul className="space-y-3 px-4 py-4">
          {items.map((item) => (
            <li key={item.key}>
              <div className="flex items-center justify-between text-sm">
                <span className="text-slate-700">{item.label}</span>
                <span className="font-semibold tabular-nums text-slate-900">{item.count}</span>
              </div>
              <div className="mt-1 h-2 overflow-hidden rounded-full bg-slate-100">
                <div
                  className="h-2 rounded-full bg-blue-600"
                  style={{ width: `${Math.round((item.count / max) * 100)}%` }}
                />
              </div>
            </li>
          ))}
        </ul>
      )}
    </Panel>
  );
}

function RecentActivity({ events }) {
  if (!events || events.length === 0) {
    return <EmptyState title="No recent activity" hint="Staff actions will appear here as they happen." />;
  }
  return (
    <ul className="divide-y divide-slate-100">
      {events.map((event) => (
        <li key={event.auditId} className="flex flex-wrap items-center justify-between gap-2 px-4 py-3">
          <div className="min-w-0">
            <p className="truncate text-sm font-medium text-slate-800">{event.action}</p>
            <p className="text-xs text-slate-500">Module: {event.module || '—'}</p>
          </div>
          <span className="text-xs text-slate-400">{formatDateTime(event.createdAt)}</span>
        </li>
      ))}
    </ul>
  );
}

export default function OverviewPage() {
  const dashboard = useQuery({ queryKey: ['hospital-admin', 'staff-dashboard'], queryFn: getStaffDashboard });
  const recent = useQuery({
    queryKey: ['hospital-admin', 'recent-audit'],
    queryFn: () => getRecentStaffAudit(10),
  });

  if (dashboard.isLoading) return <LoadingState label="Loading dashboard…" />;
  if (dashboard.isError) {
    return <ErrorState message={dashboard.error?.message || 'Unable to load the staff dashboard.'} onRetry={() => dashboard.refetch()} />;
  }

  const data = dashboard.data;
  const roleDistribution = (data.roleDistribution || []).map((item) => ({
    key: item.roleCode,
    label: item.roleCode.replaceAll('_', ' '),
    count: item.count,
  }));
  const shiftDistribution = (data.shiftDistribution || []).map((item) => ({
    key: item.shiftCode,
    label: item.shiftName || item.shiftCode,
    count: item.count,
  }));

  return (
    <div className="space-y-6">
      <PageHead
        title="Staff Overview"
        subtitle="Branch-scoped staffing, invitations and onboarding at a glance."
        actions={
          <button
            type="button"
            onClick={() => { dashboard.refetch(); recent.refetch(); }}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw size={15} className={dashboard.isFetching ? 'animate-spin' : ''} />
            Refresh
          </button>
        }
      />

      <StatGrid dashboard={data} />

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Distribution title="Role distribution" description="Staff grouped by assigned role" items={roleDistribution} emptyLabel="No role distribution yet" />
        <Distribution title="Shift distribution" description="Duty assignments grouped by shift" items={shiftDistribution} emptyLabel="No shifts assigned yet" />
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <AccountHealth dashboard={data} />
        <Panel
          title="Recent activity"
          description="Latest audited staff actions"
          actions={
            <Link to="/hospital-admin/audit" className="text-xs font-semibold text-blue-600 hover:underline">
              View all
            </Link>
          }
        >
          <RecentActivity events={data.recentActivity} />
        </Panel>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <Link to="/hospital-admin/directory" className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm hover:border-blue-300">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-50 text-blue-600"><Users size={18} /></span>
          <span className="text-sm font-semibold text-slate-800">Browse directory</span>
        </Link>
        <Link to="/hospital-admin/onboarding" className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm hover:border-blue-300">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-50 text-emerald-600"><UserCheck size={18} /></span>
          <span className="text-sm font-semibold text-slate-800">Add staff member</span>
        </Link>
        <Link to="/hospital-admin/access" className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm hover:border-blue-300">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-amber-50 text-amber-600"><Activity size={18} /></span>
          <span className="text-sm font-semibold text-slate-800">Manage login access</span>
        </Link>
      </div>
    </div>
  );
}
