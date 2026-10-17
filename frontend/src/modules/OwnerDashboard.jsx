import { useMemo, useState, useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, Navigate } from 'react-router-dom';
import { useSession } from '../hooks/useSession';
import { Button } from '../components/Button';
import { branchService } from '../services/branch';
import { subscriptionService } from '../services/subscription';
import { invitationService } from '../services/invitation';

export default function OwnerDashboard() {
  const { roles, organization, branches, accessToken } = useSession();
  const isOwner = roles.includes('HOSPITAL_OWNER');

  const ownerQuery = useQuery({
    queryKey: ['owner', 'dashboard', organization?.id],
    queryFn: () => branchService.list({ organizationId: organization?.id, status: 'ACTIVE' }),
    enabled: !!organization?.id && !!accessToken && isOwner,
  });
  const ownerBranches = useMemo(() => ownerQuery.data?.content || [], [ownerQuery.data]);

  const subscriptionsQuery = useQuery({
    queryKey: ['subscriptions', organization?.id],
    queryFn: () => subscriptionService.list({ organizationId: organization?.id }),
    enabled: !!organization?.id && !!accessToken && isOwner,
  });
  const subscriptions = subscriptionsQuery.data?.content || [];

  const pendingInvitationsQuery = useQuery({
    queryKey: ['invitations', 'pending', organization?.id],
    queryFn: () => invitationService.list({ organizationId: organization?.id, status: 'PENDING' }),
    enabled: !!organization?.id && !!accessToken && isOwner,
  });
  const pendingInvitations = pendingInvitationsQuery.data?.content || [];

  const [selectedBranchId, setSelectedBranchId] = useState(null);

  useEffect(() => {
    if (ownerBranches.length > 0 && !ownerBranches.some((branch) => branch.id === selectedBranchId)) {
      setSelectedBranchId(ownerBranches[0].id);
    }
  }, [ownerBranches, selectedBranchId]);

  if (!isOwner) return <Navigate to="/login" replace />;

  if (!accessToken) return <Navigate to="/login" replace />;

  const selectedBranch = ownerBranches.find((branch) => branch.id === selectedBranchId) || null;

  return (
    <div className="max-w-7xl mx-auto">
      <header className="mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Hospital Owner Dashboard</h1>
        <p className="text-slate-600 mt-1">
          Manage {organization?.name || 'your hospital'}, its branches and administrators.
        </p>
      </header>

      <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3 mb-8">
        <div className="rounded-xl border border-slate-200 p-6">
          <h2 className="text-lg font-semibold text-slate-900 mb-4">
            {organization?.name || 'Hospital Organization'}
          </h2>
          <dl className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-sm">
            <Field label="Organization Code" value={organization?.code} />
            <Field label="Status" value={organization?.status} />
            <Field label="Total Branches" value={ownerBranches.length} />
          </dl>
        </div>

        <div className="rounded-xl border border-slate-200 p-6">
          <h2 className="text-lg font-semibold text-slate-900 mb-4">Subscription Status</h2>
          {subscriptions.length > 0 ? (
            <ul className="space-y-2 text-sm text-slate-700">
              {subscriptions.map((subscription) => (
                <li key={subscription.id} className="flex items-center gap-3">
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-xs">
                    {subscription.status}
                  </span>
                  <span>{subscription.planName || subscription.planCode || 'Plan'}</span>
                  {subscription.branchId ? ' (Branch-level)' : ' (Organization-level)'}
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-slate-500">
              {subscriptionsQuery.isLoading ? 'Loading…' : 'No subscriptions found.'}
            </p>
          )}
        </div>

        <div className="rounded-xl border border-slate-200 p-6">
          <h2 className="text-lg font-semibold text-slate-900 mb-4">Branches</h2>
          {ownerBranches.length === 0 ? (
            <p className="text-slate-500">
              {ownerQuery.isLoading ? 'Loading…' : 'No branches configured.'}
            </p>
          ) : (
            <ul className="space-y-3 text-sm text-slate-700">
              {ownerBranches.map((branch) => (
                <li key={branch.id} className="flex items-center gap-2">
                  <input
                    type="radio"
                    name="ownerBranchSelect"
                    checked={selectedBranchId === branch.id}
                    onChange={() => setSelectedBranchId(branch.id)}
                    className="mt-1"
                  />
                  <span>
                    {branch.name} <span className="text-slate-500">({branch.code})</span>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="rounded-xl border border-slate-200 p-6">
          <h2 className="text-lg font-semibold text-slate-900 mb-4">Pending Invitations</h2>
          {pendingInvitations.length === 0 ? (
            <p className="text-slate-500">
              {pendingInvitationsQuery.isLoading ? 'Loading…' : 'No pending invitations.'}
            </p>
          ) : (
            <ul className="space-y-2 text-sm text-slate-700">
              {pendingInvitations.map((invitation) => (
                <li key={invitation.id} className="flex items-center gap-2">
                  <span className="font-medium text-slate-900">{invitation.email}</span>
                  <span className="text-slate-500">({invitation.roleCode})</span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>

      <div className="mt-8 rounded-xl border border-slate-200 p-6">
        <h2 className="text-lg font-semibold text-slate-900 mb-4">Branch Management</h2>
        {selectedBranch ? (
          <p className="text-slate-600 mb-4">
            Selected branch:{' '}
            <span className="font-medium text-slate-900">{selectedBranch.name}</span>
          </p>
        ) : (
          <p className="text-slate-600 mb-4">No branch selected.</p>
        )}

        <Link to="/internal/owner/invite-admin">
          <Button variant="primary">Invite Hospital Admin</Button>
        </Link>
      </div>

      <div className="mt-6">
        <Link to="/internal/dashboard" className="text-slate-600 hover:underline text-sm">
          Return to main dashboard
        </Link>
      </div>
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
