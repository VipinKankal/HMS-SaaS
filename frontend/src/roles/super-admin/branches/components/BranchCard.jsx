import { CalendarDays, MapPin } from 'lucide-react';
import BranchStatusBadge from './BranchStatusBadge';

const format = (value) => (value ? new Date(value).toLocaleDateString() : 'Not scheduled');

export default function BranchCard({ item, onDetails, onSchedule, onComplete, onActivate, onClientInterest }) {
  const status = String(item.status || '').toUpperCase();
  const visitStatus = String(item.visitStatus || '').toUpperCase();
  const pending = status === 'PENDING_APPROVAL';
  const canSchedule = pending
    && item.onboardingStatus !== 'INCOMPLETE'
    && !['COMPLETED', 'IN_PROGRESS'].includes(visitStatus);

  // A saved schedule means a verification is expected, including legacy rows
  // where visitRequired was not set when the visit was scheduled.
  const canComplete = ['PENDING_APPROVAL', 'PENDING_PAYMENT'].includes(status)
    && visitStatus === 'SCHEDULED'
    && !item.paymentId
    && !item.paymentSubmittedAt
    && !item.paymentVerifiedAt
    && item.onboardingStatus !== 'INCOMPLETE';
  const verificationPending = ['SCHEDULED', 'IN_PROGRESS'].includes(visitStatus)
    || (item.visitRequired && visitStatus !== 'COMPLETED');
  const canApprove = pending
    && !verificationPending
    && item.planRecommendationStatus !== 'PENDING_OWNER_CONFIRMATION';
  const canMarkInterest = item.onboardingStatus !== 'INCOMPLETE' && item.onboardingStatus !== 'COMPLETED';
  const visitSummary = ['SCHEDULED', 'IN_PROGRESS', 'COMPLETED'].includes(visitStatus)
    ? `${format(item.scheduledVisitDate)} · ${visitStatus.replaceAll('_', ' ')}`
    : `${item.visitRequired ? 'Required' : 'Optional'} · not scheduled`;

  return (
    <article className="flex flex-col rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:-translate-y-0.5 hover:shadow-md">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h3 className="font-bold text-slate-900">{item.branchName}</h3>
          <p className="mt-1 text-sm text-slate-500">{item.hospitalName || 'Hospital'}</p>
        </div>
        <BranchStatusBadge item={item} />
      </div>

      <div className="mt-5 space-y-2 text-sm text-slate-600">
        <p className="flex items-center gap-2"><MapPin size={15} className="text-slate-400" />{[item.city, item.state].filter(Boolean).join(', ') || 'Address pending'}</p>
        <p><span className="font-medium text-slate-700">Selected plan:</span> {item.planName || 'Not selected'}</p>
        <p className="flex items-center gap-2"><CalendarDays size={15} className="text-slate-400" />Visit: {visitSummary}</p>
        {item.preferredVisitDate && <p>Owner preferred date: {format(item.preferredVisitDate)}</p>}
        {item.assignedVerificationPerson && <p>Verifier: {item.assignedVerificationPerson}</p>}
        {item.monthlyVisitsEstimate != null && <p>Monthly visits (estimate): {Number(item.monthlyVisitsEstimate).toLocaleString()}</p>}
        {item.systemUsersEstimate != null && <p>System users (estimate): {Number(item.systemUsersEstimate).toLocaleString()}</p>}
        {item.bedCapacity != null && <p>Declared capacity: {item.bedCapacity}{item.verifiedCapacity != null ? ` · Verified: ${item.verifiedCapacity}` : ''}</p>}
        <p>Admits patients: {item.admitsPatients ? 'Yes' : 'No'}</p>
        {item.clientInterestStatus === 'NOT_INTERESTED' && <p className="font-medium text-red-700">Client not interested · onboarding incomplete</p>}
        {item.planRecommendationStatus === 'PENDING_OWNER_CONFIRMATION' && <p className="font-medium text-amber-700">Waiting for the Owner to accept or decline the recommended plan.</p>}
      </div>

      <div className="mt-5 flex flex-wrap gap-2 border-t border-slate-100 pt-4">
        <button onClick={() => onDetails(item)} className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50">View Details</button>
        {canSchedule && <button onClick={() => onSchedule(item)} className="rounded-lg bg-blue-600 px-3 py-2 text-xs font-semibold text-white hover:bg-blue-700">{visitStatus === 'SCHEDULED' ? 'Reschedule Visit' : 'Schedule Visit'}</button>}
        {canComplete && <button onClick={() => onComplete(item)} className="rounded-lg bg-slate-800 px-3 py-2 text-xs font-semibold text-white hover:bg-slate-900">Submit Visit Report &amp; Compare Plan</button>}
        {canApprove && <button onClick={() => onActivate(item)} className="rounded-lg bg-emerald-600 px-3 py-2 text-xs font-semibold text-white hover:bg-emerald-700">Approve branch</button>}
        {canMarkInterest && <button onClick={() => onClientInterest(item)} className="rounded-lg border border-red-200 px-3 py-2 text-xs font-semibold text-red-700 hover:bg-red-50">Client Not Interested</button>}
      </div>
    </article>
  );
}
