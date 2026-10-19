import { useQuery } from '@tanstack/react-query';
import {
  AlertTriangle,
  AlertOctagon,
  Building2,
  CalendarCheck,
  CreditCard,
  Info,
  TrendingUp,
  Users,
} from 'lucide-react';
import { useSession } from '../../../../hooks/useSession';
import { getOwnerAlerts, getOwnerDashboard } from '../../../../services/owner';

function StatCard({ icon: Icon, label, value, hint }) {
  return (
    <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-slate-500">
        <Icon size={14} />
        {label}
      </div>
      <p className="mt-2 text-2xl font-bold text-slate-900">{value ?? '—'}</p>
      {hint && <p className="mt-1 text-xs text-slate-500">{hint}</p>}
    </div>
  );
}

function AlertItem({ alert }) {
  const high = (alert.severity || '').toUpperCase() === 'HIGH';
  return (
    <div className={`flex items-start gap-3 rounded-lg border p-3 ${high ? 'border-red-200 bg-red-50' : 'border-amber-200 bg-amber-50'}`}>
      {high
        ? <AlertOctagon size={17} className="mt-0.5 shrink-0 text-red-600" />
        : <AlertTriangle size={17} className="mt-0.5 shrink-0 text-amber-600" />}
      <div className="min-w-0">
        <p className={`text-sm font-medium ${high ? 'text-red-900' : 'text-amber-900'}`}>{alert.title || alert.type}</p>
        {alert.message && <p className={`mt-0.5 text-xs ${high ? 'text-red-700' : 'text-amber-700'}`}>{alert.message}</p>}
      </div>
    </div>
  );
}

export default function OwnerDashboard() {
  const { organization } = useSession();
  const hospitalName = organization?.name || 'Your hospital';

  const dashboard = useQuery({ queryKey: ['owner', 'dashboard'], queryFn: getOwnerDashboard });
  const alerts = useQuery({ queryKey: ['owner', 'alerts'], queryFn: getOwnerAlerts });

  const data = dashboard.data;
  const alertItems = alerts.data?.alerts || [];
  const usageTrend = data?.usageTrend || [];
  const branchSummaries = data?.branchSummaries || [];
  const maxTrend = Math.max(...usageTrend.map((d) => Number(d.count ?? d.visits ?? 0)), 1);

  return (
    <div>
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <span className="inline-flex items-center gap-2 rounded-full bg-blue-50 px-3 py-1 text-xs font-semibold uppercase tracking-wide text-blue-700">
            <span className="h-1.5 w-1.5 rounded-full bg-blue-600" aria-hidden="true" />
            Overview
          </span>
          <h1 className="mt-3 text-2xl font-bold text-slate-900 sm:text-3xl">
            Welcome to Hospital Owner Dashboard
          </h1>
          <p className="mt-2 text-slate-600">{hospitalName} · Your hospital management overview</p>
        </div>
        {dashboard.isFetching && <p className="text-xs text-slate-400">Refreshing…</p>}
      </div>

      {dashboard.isError && (
        <div className="mt-6 rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          Unable to load dashboard data. Please try again.
        </div>
      )}

      <dl className="mt-8 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard icon={Building2} label="Branches" value={data ? `${data.activeBranches ?? 0} / ${data.totalBranches ?? 0}` : '—'} hint="Active of total" />
        <StatCard icon={CreditCard} label="Active subscriptions" value={data?.activeSubscriptions ?? '—'} hint={data?.pendingSubscriptions ? `${data.pendingSubscriptions} pending` : undefined} />
        <StatCard icon={CalendarCheck} label="Visits (30 days)" value={data?.visitsConsumed ?? '—'} hint={data?.visitsAllowance != null ? `Allowance ${data.visitsAllowance}` : undefined} />
        <StatCard icon={TrendingUp} label="Revenue (30 days)" value={data?.revenue != null ? `${data.revenueCurrency || ''} ${data.revenue}`.trim() : '—'} hint="Paid invoices" />
      </dl>

      <div className="mt-6 grid grid-cols-1 gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-sm font-semibold text-slate-900">Visits trend (last 4 weeks)</h2>
          {usageTrend.length === 0 ? (
            <p className="mt-4 text-sm text-slate-500">No usage recorded yet.</p>
          ) : (
            <div className="mt-4 flex h-36 items-end gap-3">
              {usageTrend.map((point, index) => {
                const count = Number(point.count ?? point.visits ?? 0);
                const label = point.week || point.label || `W${index + 1}`;
                return (
                  <div key={index} className="flex flex-1 flex-col items-center gap-1">
                    <span className="text-xs font-medium text-slate-600">{count}</span>
                    <div
                      className="w-full rounded-t bg-blue-500"
                      style={{ height: `${Math.max(6, Math.round((count / maxTrend) * 100))}%` }}
                    />
                    <span className="text-[10px] text-slate-400">{label}</span>
                  </div>
                );
              })}
            </div>
          )}
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-sm font-semibold text-slate-900">Alerts</h2>
          <div className="mt-4 space-y-2">
            {alerts.isLoading && <p className="text-sm text-slate-500">Loading alerts…</p>}
            {alerts.isError && <p className="text-sm text-red-600">Unable to load alerts.</p>}
            {!alerts.isLoading && !alerts.isError && alertItems.length === 0 && (
              <p className="text-sm text-slate-500">No alerts. Everything looks healthy.</p>
            )}
            {alertItems.slice(0, 6).map((alert, index) => (
              <AlertItem key={alert.id || index} alert={alert} />
            ))}
          </div>
        </section>
      </div>

      {branchSummaries.length > 0 && (
        <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-sm font-semibold text-slate-900">Branches</h2>
          <div className="mt-4 overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500">
                  <th className="py-2 pr-4">Branch</th>
                  <th className="py-2 pr-4">Plan</th>
                  <th className="py-2 pr-4">Subscription</th>
                  <th className="py-2 pr-4">Usage</th>
                  <th className="py-2">Revenue</th>
                </tr>
              </thead>
              <tbody>
                {branchSummaries.map((branch) => (
                  <tr key={branch.branchId || branch.name} className="border-b border-slate-100 text-slate-700">
                    <td className="py-2.5 pr-4 font-medium text-slate-900">{branch.branchName || branch.name}</td>
                    <td className="py-2.5 pr-4">{branch.planName || '—'}</td>
                    <td className="py-2.5 pr-4">
                      <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                        {branch.subscriptionStatus || '—'}
                      </span>
                    </td>
                    <td className="py-2.5 pr-4">{branch.usagePercent != null ? `${branch.usagePercent}%` : '—'}</td>
                    <td className="py-2.5">{branch.revenue != null ? branch.revenue : '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {data?.activeAdmins != null && (
        <p className="mt-6 flex items-center gap-2 text-xs text-slate-500">
          <Users size={13} />
          {data.activeAdmins} active administrator{data.activeAdmins === 1 ? '' : 's'} · Full organization scope
        </p>
      )}
      {!dashboard.isLoading && !dashboard.isError && (
        <p className="mt-2 flex items-center gap-2 text-xs text-slate-400">
          <Info size={12} />
          Detailed branch operations, staff management and subscription controls are available in the sidebar.
        </p>
      )}
    </div>
  );
}
