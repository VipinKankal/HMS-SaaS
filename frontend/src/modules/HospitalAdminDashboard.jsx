import { useQuery } from '@tanstack/react-query';
import { Link, Navigate } from 'react-router-dom';
import { useSession } from '../hooks/useSession';
import { subscriptionService } from '../services/subscription';
import { userService } from '../services/user';

export default function HospitalAdminDashboard() {
  const { roles, organization, branches, selectedBranch, accessToken } = useSession();

  const isAdmin = roles.includes('HOSPITAL_ADMIN');
  const assignedBranchId = selectedBranch?.id || (branches || [])[0]?.id;
  const assignedBranch = (branches || []).find((branch) => branch.id === assignedBranchId) || null;

  const subscriptionsQuery = useQuery({
    queryKey: ['subscriptions', organization?.id],
    queryFn: () => subscriptionService.list({ organizationId: organization?.id }),
    enabled: !!accessToken && !!organization?.id,
  });
  const subscriptions = subscriptionsQuery.data?.content || [];

  const staffQuery = useQuery({
    queryKey: ['staff', organization?.id, 'summary'],
    queryFn: () => userService.list({ organizationId: organization?.id, page: 0, size: 1 }),
    enabled: !!accessToken && !!organization?.id,
  });
  const staffTotal = staffQuery.data?.totalElements ?? 0;

  if (!isAdmin) return <Navigate to="/login" replace />;

  return (
    <div className="max-w-7xl mx-auto">
      <header className="mb-6">
        <h1 className="text-2xl font-bold text-slate-900">
          Hospital Admin Dashboard{assignedBranch ? ` — ${assignedBranch.name}` : ''}
        </h1>
        <p className="text-slate-600 mt-1">
          Branch-scoped view for {organization?.name || 'your hospital'}.
        </p>
      </header>

      {!assignedBranch ? (
        <div className="rounded-md border border-dashed border-slate-300 p-6 text-center">
          <p className="text-slate-700 font-medium">No assigned branch</p>
          <p className="text-sm text-slate-500 mt-1">
            Your assigned branch has not been configured. Please contact the hospital owner to
            complete the branch setup.
          </p>
          <div className="mt-4">
            <Link to="/internal/dashboard" className="text-brand-600 hover:underline text-sm">
              Return to Dashboard
            </Link>
          </div>
        </div>
      ) : (
        <>
          <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3 mb-8">
            <div className="rounded-xl border border-slate-200 p-6">
              <h2 className="text-lg font-semibold text-slate-900 mb-4">Branch Overview</h2>
              <dl className="grid grid-cols-1 gap-2 text-sm">
                <Field label="Branch name" value={assignedBranch.name} />
                <Field label="Branch code" value={assignedBranch.code} />
                <Field label="Hospital" value={organization?.name} />
                <Field label="Role" value="HOSPITAL_ADMIN" />
              </dl>
            </div>

            <div className="rounded-xl border border-slate-200 p-6">
              <h2 className="text-lg font-semibold text-slate-900 mb-4">Subscription</h2>
              {subscriptions.length > 0 ? (
                <ul className="space-y-2 text-sm text-slate-700">
                  {subscriptions.map((subscription) => (
                    <li key={subscription.id} className="flex items-center gap-3">
                      <span className="rounded bg-slate-100 px-2 py-0.5 text-xs">
                        {subscription.status}
                      </span>
                      <span>{subscription.planName || subscription.planCode || 'Plan'}</span>
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="text-slate-500">
                  {subscriptionsQuery.isLoading ? 'Loading…' : 'No active subscription.'}
                </p>
              )}
            </div>

            <div className="rounded-xl border border-slate-200 p-6">
              <h2 className="text-lg font-semibold text-slate-900 mb-4">Branch Summary</h2>
              <dl className="grid grid-cols-1 gap-2 text-sm">
                <Field
                  label="Staff accounts"
                  value={staffQuery.isLoading ? '…' : staffTotal}
                />
                <Field label="Scope" value="Assigned branch only" />
              </dl>
              <div className="mt-4">
                <Link
                  to="/internal/users"
                  className="text-brand-600 hover:underline text-sm"
                >
                  Manage staff
                </Link>
              </div>
            </div>
          </div>

          <nav className="rounded-xl border border-slate-200 p-6">
            <h2 className="text-lg font-semibold text-slate-900 mb-3">Hospital Operations</h2>
            <ul className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-sm">
              {[
                { to: '/internal/patients', label: 'Patients' },
                { to: '/internal/appointments', label: 'Appointments' },
                { to: '/internal/opd/queue', label: 'OPD Queue' },
                { to: '/internal/ipd', label: 'IPD' },
                { to: '/internal/laboratory', label: 'Laboratory' },
                { to: '/internal/radiology', label: 'Radiology' },
                { to: '/internal/billing', label: 'Billing' },
              ].map((item) => (
                <li key={item.to}>
                  <Link to={item.to} className="text-brand-600 hover:underline">
                    {item.label}
                  </Link>
                </li>
              ))}
            </ul>
          </nav>
        </>
      )}
    </div>
  );
}

function Field({ label, value }) {
  return (
    <div>
      <dt className="text-slate-500 text-sm">{label}</dt>
      <dd className="text-slate-900 text-sm font-medium">{value || '—'}</dd>
    </div>
  );
}
