import { Navigate, useNavigate } from 'react-router-dom';
import { LogOut, ShieldCheck, Stethoscope } from 'lucide-react';
import { clearSession } from '../../../auth/session';
import { useSession } from '../../../shared/hooks/useSession';
import NotificationBell from '../../../shared/notifications/NotificationBell';

export default function StaffHome({ children }) {
  const navigate = useNavigate();
  const { accessToken, user, roles } = useSession();

  if (!accessToken) return <Navigate to="/login" replace />;
  if (
    !roles?.length ||
    roles.includes('SUPER_ADMIN') ||
    roles.includes('HOSPITAL_OWNER') ||
    roles.includes('HOSPITAL_ADMIN')
  ) {
    return <Navigate to="/access-denied" replace />;
  }

  const name =
    [user?.firstName, user?.lastName].filter(Boolean).join(' ') || user?.email || 'Staff member';
  const isDoctor = roles.includes('DOCTOR');
  const isReceptionist = roles.includes('RECEPTIONIST');

  if (isReceptionist) return <Navigate to="/receptionist/dashboard" replace />;

  return (
    <main className="min-h-screen bg-slate-50 px-4 py-10 sm:px-6">
      <section className="mx-auto max-w-3xl overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
        <header className="flex items-center justify-between border-b border-slate-100 px-6 py-5">
          <div className="flex items-center gap-3">
            <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-600 text-white">
              <Stethoscope size={21} />
            </span>
            <div>
              <p className="font-bold text-slate-900">HMS SaaS</p>
              <p className="text-sm text-slate-500">
                {isDoctor ? 'Doctor workspace' : isReceptionist ? 'Receptionist home' : 'Staff workspace'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => {
              clearSession();
              navigate('/login', { replace: true });
            }}
            className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-semibold text-slate-600 hover:bg-slate-100"
          >
            <LogOut size={16} />
            Sign out
          </button>
          <NotificationBell inboxPath="/staff/notifications" />
        </header>
        {children ? children : <div className="px-6 py-12 sm:px-10">
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-emerald-50 text-emerald-600">
            <ShieldCheck size={25} />
          </span>
          <p className="mt-6 text-sm font-semibold uppercase tracking-[0.14em] text-blue-700">
            {isDoctor ? 'Doctor dashboard' : isReceptionist ? 'Receptionist home' : 'Account active'}
          </p>
          <h1 className="mt-2 text-3xl font-bold tracking-tight text-slate-900">Welcome, {name}</h1>
          <p className="mt-3 max-w-xl text-base leading-7 text-slate-600">
            {isDoctor
              ? 'Your clinical workspace is ready. Review your daily care activities and assigned schedule here.'
              : isReceptionist
                ? 'Welcome to the receptionist home page. Your account is active and hospital tools will appear here when enabled.'
              : 'Your account has been created successfully. Your assigned hospital tools will appear here as they are enabled for your role.'}
          </p>
          {isDoctor && (
            <div className="mt-8 grid gap-4 sm:grid-cols-3">
              {[
                ['Today', 'Review your appointment queue'],
                ['Schedule', 'View your assigned shifts'],
                ['Patients', 'Open patient care records'],
              ].map(([label, detail]) => (
                <div key={label} className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                  <p className="font-semibold text-slate-900">{label}</p>
                  <p className="mt-1 text-sm leading-5 text-slate-500">{detail}</p>
                </div>
              ))}
            </div>
          )}
          <div
            className={`${isDoctor ? 'mt-4' : 'mt-8'} rounded-xl border border-slate-200 bg-slate-50 p-4`}
          >
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
              Assigned role
            </p>
            <p className="mt-1 font-semibold text-slate-900">
              {roles.map((role) => role.replaceAll('_', ' ')).join(', ')}
            </p>
          </div>
        </div>}
      </section>
    </main>
  );
}
