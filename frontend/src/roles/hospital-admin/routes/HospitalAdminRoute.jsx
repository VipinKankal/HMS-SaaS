import { Navigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Building2, LogOut, RefreshCw, ShieldCheck } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { subscriptionService } from '../../../api/subscription.api';
import { clearSession } from '../../../auth/session';
import { useSession } from '../../../shared/hooks/useSession';

function SubscriptionPendingPage({ organization, status, onRetry, checking }) {
  const navigate = useNavigate();
  const logout = () => {
    clearSession('logout');
    navigate('/login', { replace: true });
  };

  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 p-5">
      <section className="w-full max-w-xl rounded-2xl border border-slate-200 bg-white p-8 text-center shadow-sm sm:p-10">
        <span className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-amber-50 text-amber-700"><Building2 size={26} /></span>
        <p className="mt-5 text-xs font-bold uppercase tracking-[0.16em] text-blue-700">{organization?.name || 'Hospital'} · Hospital Admin</p>
        <h1 className="mt-3 text-2xl font-bold text-slate-900">Subscription activation pending</h1>
        <p className="mx-auto mt-3 max-w-md text-sm leading-6 text-slate-600">Your admin account is ready. The activation request has been sent to the Super Admin. Please contact your service provider while your hospital subscription is being activated.</p>
        <div className="mt-6 rounded-xl border border-amber-200 bg-amber-50 p-4 text-left">
          <div className="flex items-center gap-2 text-sm font-semibold text-amber-900"><ShieldCheck size={17} />{status === 'REQUESTED' ? 'Activation request sent' : 'Waiting for subscription activation'}</div>
          <p className="mt-1 text-xs leading-5 text-amber-800">Hospital workspace features will unlock as soon as the subscription becomes active.</p>
        </div>
        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <button type="button" onClick={onRetry} disabled={checking} className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"><RefreshCw size={15} className={checking ? 'animate-spin' : ''} />Check activation</button>
          <button type="button" onClick={logout} className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"><LogOut size={15} />Log out</button>
        </div>
      </section>
    </main>
  );
}

/**
 * Guard for the HOSPITAL_ADMIN workspace. The role claim comes from the verified JWT/session
 * (never from a URL or local state); server-side branch isolation is enforced by the backend
 * on every staff API call regardless of what this guard allows into the layout.
 */
export default function HospitalAdminRoute({ children }) {
  const { accessToken, roles, organization } = useSession();
  const subscriptionAccess = useQuery({
    queryKey: ['hospital-admin', 'subscription-access'],
    queryFn: subscriptionService.hospitalAdminAccess,
    enabled: Boolean(accessToken && Array.isArray(roles) && roles.includes('HOSPITAL_ADMIN')),
    refetchInterval: 30000,
    staleTime: 0,
  });
  if (!accessToken) return <Navigate to="/login" replace />;
  if (!Array.isArray(roles) || !roles.includes('HOSPITAL_ADMIN')) {
    return <Navigate to="/access-denied" replace />;
  }
  if (subscriptionAccess.isLoading) return <main className="flex min-h-screen items-center justify-center bg-slate-50 text-sm text-slate-600">Checking subscription activation…</main>;
  if (subscriptionAccess.isError) return <main className="flex min-h-screen items-center justify-center bg-slate-50 p-5"><section className="max-w-md rounded-2xl border border-red-200 bg-white p-7 text-center shadow-sm"><h1 className="text-lg font-bold text-slate-900">Activation status unavailable</h1><p className="mt-2 text-sm text-slate-600">We couldn’t verify your subscription. Please try again.</p><button type="button" onClick={() => subscriptionAccess.refetch()} className="mt-5 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white">Try again</button></section></main>;
  if (!subscriptionAccess.data?.activated) return <SubscriptionPendingPage organization={organization} status={subscriptionAccess.data?.status} onRetry={() => subscriptionAccess.refetch()} checking={subscriptionAccess.isFetching} />;
  return children;
}
