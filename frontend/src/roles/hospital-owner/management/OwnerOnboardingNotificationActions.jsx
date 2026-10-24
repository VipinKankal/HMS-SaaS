import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Check, Mail, Trash2, X } from 'lucide-react';
import {
  confirmOnboardingPlanRecommendation,
  listOnboardings,
  sendOnboardingInvitation,
} from '../../../api/owner.api';

function onboardingItems(response) {
  const payload = response?.data ?? response;
  if (Array.isArray(payload)) return payload;
  return payload?.content || payload?.items || payload?.data?.content || [];
}

export default function OwnerOnboardingNotificationActions({ notifications = [], onActionCountChange, onMarkRead, onClear }) {
  const client = useQueryClient();
  const [inviteTarget, setInviteTarget] = useState(null);
  const [email, setEmail] = useState('');
  const [error, setError] = useState('');
  const onboarding = useQuery({
    queryKey: ['owner', 'onboarding'],
    queryFn: listOnboardings,
    refetchInterval: 10_000,
    refetchOnWindowFocus: true,
  });
  const refresh = () => {
    client.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
    client.invalidateQueries({ queryKey: ['notifications'] });
  };
  const planDecision = useMutation({
    mutationFn: ({ id, accepted }) => confirmOnboardingPlanRecommendation({ id, accepted }),
    onSuccess: (_result, variables) => {
      if (variables.notificationId) onMarkRead?.(variables.notificationId);
      refresh();
    },
  });
  const invite = useMutation({
    mutationFn: ({ id, email: address }) => sendOnboardingInvitation({ id, email: address }),
    onSuccess: (_result, variables) => {
      if (variables.notificationId) onMarkRead?.(variables.notificationId);
      setInviteTarget(null);
      setEmail('');
      setError('');
      refresh();
    },
    onError: (cause) => setError(cause?.message || 'Could not send the Hospital Admin invitation.'),
  });

  const actions = onboardingItems(onboarding.data).flatMap((item) => {
    if (item.clientInterestStatus === 'NOT_INTERESTED') return [];
    // Keep both lifecycle events as separate notification cards. A scheduled
    // event remains useful history after the visit has subsequently completed.
    const visitCards = notifications
      .filter((entry) => entry.branchId === item.branchId
        && ['BRANCH_VISIT_REQUIRED', 'BRANCH_VISIT_SCHEDULED', 'BRANCH_VISIT_COMPLETED'].includes(entry.eventType))
      .map((notification) => ({
        ...item,
        notification,
        requiredVisit: notification.eventType === 'BRANCH_VISIT_REQUIRED',
        scheduledVisit: notification.eventType === 'BRANCH_VISIT_SCHEDULED',
        completedVisit: notification.eventType === 'BRANCH_VISIT_COMPLETED',
      }));
    if (item.onboardingStatus === 'COMPLETED' || item.status === 'ACTIVATED') return visitCards;
    const pendingPlan = Boolean(item.recommendedPlanId
      && item.planRecommendationStatus === 'PENDING_OWNER_CONFIRMATION');
    const canInvite = item.invitationEligible === true && !item.invitationId;
    const eventType = pendingPlan ? 'BRANCH_PLAN_RECOMMENDED' : 'BRANCH_ADMIN_INVITE_AVAILABLE';
    const notification = pendingPlan || canInvite
      ? notifications.find((entry) => entry.branchId === item.branchId && entry.eventType === eventType)
      : null;
    // Action cards are enhancements to durable notification records. A cleared or
    // missing notification must not be recreated from onboarding state on page load.
    const actionCard = notification ? [{ ...item, pendingPlan, canInvite, notification }] : [];
    return [...visitCards, ...actionCard];
  });

  const actionNotificationIds = actions.map((item) => item.notification.id);
  const actionNotificationKey = actionNotificationIds.join(',');
  useEffect(() => onActionCountChange?.(actionNotificationIds), [actionNotificationKey, onActionCountChange]);
  if (!actions.length) return inviteTarget ? null : null;

  return <>
    {actions.map((item) => {
      const title = item.pendingPlan ? 'Plan recommendation'
        : item.canInvite ? 'Hospital Admin invitation available'
          : item.requiredVisit ? 'Branch site visit required'
            : item.completedVisit ? 'Site visit completed' : 'Site visit scheduled';
      const description = item.pendingPlan
        ? `Review the recommended plan: ${item.recommendedPlanName || item.planName || 'Custom plan'}.`
        : item.canInvite ? 'A Hospital Admin invitation is available for this approved branch.'
          : item.requiredVisit ? 'A site visit is required before this branch request can be approved.'
            : item.completedVisit ? 'The Super Admin completed the site verification. Review the verified capacity and visit report.'
              : 'The Super Admin has scheduled a site visit for this branch.';
      const branchAddress = [item.addressLine1, item.city, item.state, item.postalCode].filter(Boolean).join(', ');
      const visitReason = item.admitsPatients
        ? 'Patient admissions require an in-person verification visit.'
        : [
          item.planMonthlyVisitLimit != null && item.monthlyVisitsEstimate > item.planMonthlyVisitLimit
            ? 'Monthly visit estimate exceeds the selected plan limit.' : null,
          item.planUserLimit != null && item.systemUsersEstimate > item.planUserLimit
            ? 'System user estimate exceeds the selected plan limit.' : null,
        ].filter(Boolean).join(' ') || 'A verification visit is required before approval.';
      return <article key={item.notification.id} className={`border-b border-slate-100 p-4 sm:p-5 ${item.notification.readAt ? '' : 'bg-blue-50/40'}`}>
        <div className="flex items-start gap-3">
          <span aria-hidden="true" className={`mt-1.5 h-2.5 w-2.5 shrink-0 rounded-full ${item.notification.readAt ? 'bg-slate-200' : 'bg-blue-600'}`} />
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1">
              <Link to="/hospital-owner/branches" className="font-semibold text-blue-700 hover:underline">{item.notification.title || `${title} — ${item.branchName || 'Branch'}`}</Link>
              <div className="flex items-center gap-2">
                <time className="text-xs text-slate-500" dateTime={item.notification.createdAt}>{item.notification.createdAt ? new Date(item.notification.createdAt).toLocaleString() : 'Recently'}</time>
                <button type="button" onClick={() => onClear?.(item.notification.id)} aria-label="Clear notification" title="Clear notification" className="rounded-lg p-2 text-slate-500 hover:bg-red-50 hover:text-red-700"><Trash2 size={16}/></button>
              </div>
            </div>
            <p className="mt-1 whitespace-pre-wrap text-sm leading-6 text-slate-600">{item.notification.body || description}</p>
            {item.requiredVisit && <dl className="mt-3 grid gap-x-5 gap-y-2 rounded-lg bg-slate-50 p-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
              <div><dt className="text-xs text-slate-500">Request status</dt><dd className="font-medium text-slate-800">{item.status?.replaceAll('_', ' ') || 'Pending Super Admin review'}</dd></div>
              <div><dt className="text-xs text-slate-500">Visit status</dt><dd className="font-medium text-slate-800">{item.visitStatus?.replaceAll('_', ' ') || 'Not scheduled'}</dd></div>
              <div><dt className="text-xs text-slate-500">Reason</dt><dd className="font-medium text-slate-800">{visitReason}</dd></div>
              <div><dt className="text-xs text-slate-500">Selected plan</dt><dd className="font-medium text-slate-800">{item.planName || 'Not provided'}</dd></div>
              <div><dt className="text-xs text-slate-500">Estimated monthly visits</dt><dd className="font-medium text-slate-800">{item.monthlyVisitsEstimate ?? 'Not provided'}</dd></div>
              <div><dt className="text-xs text-slate-500">Estimated system users</dt><dd className="font-medium text-slate-800">{item.systemUsersEstimate ?? 'Not provided'}</dd></div>
              <div><dt className="text-xs text-slate-500">Branch contact</dt><dd className="font-medium text-slate-800">{item.visitContactName || 'Not provided'}{item.visitContactMobile ? ` · ${item.visitContactMobile}` : ''}</dd></div>
              {branchAddress && <div className="lg:col-span-2"><dt className="text-xs text-slate-500">Branch location</dt><dd className="font-medium text-slate-800">{branchAddress}</dd></div>}
            </dl>}
            {item.completedVisit && <dl className="mt-3 grid gap-x-5 gap-y-2 rounded-lg bg-slate-50 p-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
              <div><dt className="text-xs text-slate-500">Completed at</dt><dd className="font-medium text-slate-800">{item.visitCompletedAt ? new Date(item.visitCompletedAt).toLocaleString() : 'Not provided'}</dd></div>
              <div><dt className="text-xs text-slate-500">Verification person</dt><dd className="font-medium text-slate-800">{item.assignedVerificationPerson || 'Not assigned'}</dd></div>
              <div><dt className="text-xs text-slate-500">Verified capacity</dt><dd className="font-medium text-slate-800">{item.verifiedCapacity == null ? 'Not recorded' : Number(item.verifiedCapacity).toLocaleString()}</dd></div>
              {item.verificationReport && <div className="sm:col-span-2 lg:col-span-3"><dt className="text-xs text-slate-500">Verification report</dt><dd className="whitespace-pre-wrap font-medium text-slate-800">{item.verificationReport}</dd></div>}
            </dl>}
            {item.scheduledVisit && <dl className="mt-3 grid gap-x-5 gap-y-2 rounded-lg bg-slate-50 p-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
              <div><dt className="text-xs text-slate-500">Scheduled date</dt><dd className="font-medium text-slate-800">{item.scheduledVisitDate ? new Date(`${item.scheduledVisitDate}T00:00:00`).toLocaleDateString() : 'Not provided'}</dd></div>
              <div><dt className="text-xs text-slate-500">Verification person</dt><dd className="font-medium text-slate-800">{item.assignedVerificationPerson || 'Not assigned'}</dd></div>
              <div><dt className="text-xs text-slate-500">Branch contact</dt><dd className="font-medium text-slate-800">{item.visitContactName || 'Not provided'}</dd></div>
              <div><dt className="text-xs text-slate-500">Contact mobile</dt><dd className="font-medium text-slate-800">{item.visitContactMobile || 'Not provided'}</dd></div>
              {branchAddress && <div className="lg:col-span-2"><dt className="text-xs text-slate-500">Branch location</dt><dd className="font-medium text-slate-800">{branchAddress}</dd></div>}
              {item.mapsLink && <div><dt className="text-xs text-slate-500">Map</dt><dd><a href={item.mapsLink} target="_blank" rel="noreferrer" className="font-medium text-blue-700 hover:underline">Open branch map</a></dd></div>}
              {item.superAdminNotes && <div className="sm:col-span-2 lg:col-span-3"><dt className="text-xs text-slate-500">Visit instructions</dt><dd className="whitespace-pre-wrap font-medium text-slate-800">{item.superAdminNotes}</dd></div>}
            </dl>}
            {item.pendingPlan && <dl className="mt-3 grid gap-x-5 gap-y-2 rounded-lg bg-slate-50 p-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
              <div><dt className="text-xs text-slate-500">Plan code</dt><dd className="font-medium text-slate-800">{item.recommendedPlanCode || item.planCode || 'Not provided'}</dd></div>
              <div><dt className="text-xs text-slate-500">Price</dt><dd className="font-medium text-slate-800">{item.recommendedPlanPrice == null ? 'Price on request' : `${item.recommendedPlanCurrencyCode || 'INR'} ${Number(item.recommendedPlanPrice).toLocaleString()}`}</dd></div>
              <div><dt className="text-xs text-slate-500">Billing cycle</dt><dd className="font-medium text-slate-800">{item.recommendedPlanBillingCycle?.replaceAll('_', ' ').toLowerCase() || 'Not specified'}</dd></div>
              <div><dt className="text-xs text-slate-500">Free trial</dt><dd className="font-medium text-slate-800">{item.recommendedPlanTrialDays == null ? 'Not specified' : `${item.recommendedPlanTrialDays} days`}</dd></div>
              <div><dt className="text-xs text-slate-500">Monthly visits</dt><dd className="font-medium text-slate-800">{item.recommendedPlanMonthlyVisitLimit == null ? 'Unlimited' : Number(item.recommendedPlanMonthlyVisitLimit).toLocaleString()}</dd></div>
              <div><dt className="text-xs text-slate-500">System users</dt><dd className="font-medium text-slate-800">{item.recommendedPlanUserLimit == null ? 'Unlimited' : Number(item.recommendedPlanUserLimit).toLocaleString()}</dd></div>
              <div><dt className="text-xs text-slate-500">Bed capacity</dt><dd className="font-medium text-slate-800">{item.recommendedPlanBedCapacity == null ? 'Unlimited' : Number(item.recommendedPlanBedCapacity).toLocaleString()}</dd></div>
              {item.recommendedPlanDescription && <div className="sm:col-span-2 lg:col-span-4"><dt className="text-xs text-slate-500">Description</dt><dd className="font-medium text-slate-800">{item.recommendedPlanDescription}</dd></div>}
            </dl>}
            <p className="mt-2 text-xs text-slate-400">{item.notification.eventType} · {item.notification.readAt ? 'Read' : 'Unread'}{item.requiredVisit ? ' · Visit required' : item.completedVisit ? ' · Visit completed' : item.scheduledVisit ? ' · Visit scheduled' : ' · Action required'}</p>
            {!item.notification.readAt && <button type="button" onClick={() => onMarkRead?.(item.notification.id)} className="mt-2 text-xs font-semibold text-blue-700">Mark as read</button>}
            <div className="mt-3 flex flex-wrap gap-2">
              {item.pendingPlan && <>
                <button type="button" onClick={() => planDecision.mutate({ id: item.id, accepted: false, notificationId: item.notification.id })} disabled={planDecision.isPending} className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 disabled:opacity-50"><X size={15}/>Decline</button>
                <button type="button" onClick={() => planDecision.mutate({ id: item.id, accepted: true, notificationId: item.notification.id })} disabled={planDecision.isPending} className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-3 py-2 text-sm font-semibold text-white disabled:opacity-50"><Check size={15}/>Accept plan</button>
              </>}
              {item.canInvite && <button type="button" onClick={() => { setInviteTarget({ ...item, notificationId: item.notification.id }); setError(''); }} className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-3 py-2 text-sm font-semibold text-white"><Mail size={15}/>Invite Hospital Admin</button>}
            </div>
          </div>
        </div>
      </article>;
    })}
    {inviteTarget && <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/50 p-4">
      <form role="dialog" aria-modal="true" aria-labelledby="onboarding-admin-invite-title" onSubmit={(event) => { event.preventDefault(); invite.mutate({ id: inviteTarget.id, email, notificationId: inviteTarget.notificationId }); }} className="w-full max-w-md space-y-4 rounded-2xl bg-white p-6 shadow-xl">
        <div><h2 id="onboarding-admin-invite-title" className="text-lg font-bold text-slate-900">Invite Hospital Admin</h2><p className="mt-1 text-sm text-slate-600">Branch: {inviteTarget.branchName || 'Branch'}</p></div>
        <label className="block text-sm font-medium text-slate-700">Admin email<input required type="email" value={email} onChange={(event) => setEmail(event.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"/></label>
        {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
        <div className="flex justify-end gap-2"><button type="button" onClick={() => setInviteTarget(null)} className="rounded-lg border border-slate-300 px-4 py-2 text-sm">Cancel</button><button type="submit" disabled={invite.isPending} className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{invite.isPending ? 'Sending…' : 'Send invitation'}</button></div>
      </form>
    </div>}
  </>;
}
