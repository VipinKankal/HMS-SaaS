import { Outlet } from 'react-router-dom';
import { useSession } from '../hooks/useSession';
import { useToast } from '../hooks/useToast';

export default function PatientPortalLayout() {
  const { user } = useSession();
  const { showToast } = useToast();

  return (
    <div className="min-h-screen bg-background">
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/80 backdrop-blur">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="flex items-center justify-between h-16">
            <div className="flex items-center gap-2 font-bold text-brand-600 text-lg">
              <span className="rounded-full bg-brand-100 px-2 py-0.5 text-xs">Patient</span>
              <span>Portal</span>
            </div>

            <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-slate-600">
              <a href="#" className="px-3 py-2 rounded-md hover:bg-slate-100 transition-colors">
                Home
              </a>
              <a href="#" className="px-3 py-2 rounded-md hover:bg-slate-100 transition-colors">
                Appointments
              </a>
              <a href="#" className="px-3 py-2 rounded-md hover:bg-slate-100 transition-colors">
                Records
              </a>
            </nav>
          </div>
        </div>
      </header>

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <Outlet />
      </main>
    </div>
  );
}