import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Building2,
  BedDouble,
  ChevronDown,
  FileBarChart,
  LayoutDashboard,
  LogOut,
  Menu,
  Settings,
  Users,
  X,
} from 'lucide-react';
import { clearSession } from '../../../auth/session';
import { useSession } from '../../../shared/hooks/useSession';
import NotificationBell from '../../../shared/notifications/NotificationBell';

const NAV_SECTIONS = [
  {
    label: 'Workspace',
    items: [
      {
        key: 'dashboard',
        label: 'Dashboard',
        icon: LayoutDashboard,
        to: '/hospital-owner/dashboard',
        enabled: true,
      },
      {
        key: 'branches',
        label: 'Branches',
        icon: Building2,
        to: '/hospital-owner/branches',
        enabled: true,
      },
      {
        key: 'my-organization',
        label: 'My Organization',
        icon: Building2,
        to: '/hospital-owner/organization',
        enabled: true,
      },
      {
        key: 'reports',
        label: 'Reports & Analytics',
        icon: FileBarChart,
        to: '/hospital-owner/reports',
        enabled: true,
      },
    ],
  },
  {
    label: 'Hospital Admins',
    items: [
      {
        key: 'hospital-admins',
        label: 'Hospital Admins',
        icon: Users,
        to: '/hospital-owner/hospital-admins',
        enabled: true,
      },
    ],
  },
  {
    label: 'Monitoring',
    items: [
      {
        key: 'opd-ipd',
        label: 'OPD & IPD Monitoring',
        icon: LayoutDashboard,
        to: '/hospital-owner/monitoring/opd-ipd',
        enabled: true,
      },
      {
        key: 'doctors',
        label: 'Doctor Monitoring',
        icon: Users,
        to: '/hospital-owner/monitoring/doctors',
        enabled: true,
      },
    ],
  },
  {
    label: 'Operations',
    items: [
      {
        key: 'staff-overview',
        label: 'Staff Overview',
        icon: Users,
        to: '/hospital-owner/staff',
        enabled: true,
      },
      {
        key: 'profile-security',
        label: 'Profile & Security',
        icon: Settings,
        to: '/hospital-owner/profile-security',
        enabled: true,
      },
    ],
  },
];

function NavItem({ item, onNavigate }) {
  if (!item.enabled) {
    return (
      <span
        className="flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm text-slate-400"
        aria-disabled="true"
        title="Coming soon"
      >
        <item.icon size={18} className="shrink-0" />
        <span className="flex-1 truncate">{item.label}</span>
        <span className="rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-slate-500">
          Soon
        </span>
      </span>
    );
  }
  return (
    <NavLink
      to={item.to}
      onClick={onNavigate}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition ${
          isActive
            ? 'bg-blue-600 text-white shadow-sm'
            : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
        }`
      }
    >
      <item.icon size={18} className="shrink-0" />
      <span className="truncate">{item.label}</span>
    </NavLink>
  );
}

const IPD_LINKS = [
  ['overview', 'Overview'],
  ['directory', 'Tariff Directory'],
  ['pending', 'Pending Pricing'],
  ['admission', 'Admission Fees'],
  ['rules', 'Billing Rules'],
  ['transfer', 'Transfer Pricing'],
  ['bulk', 'Bulk Revision'],
  ['scheduled', 'Scheduled Changes'],
  ['history', 'Price History'],
  ['analytics', 'Analytics'],
  ['audit', 'Audit Trail'],
];

function SidebarContent({ onNavigate }) {
  const { user, organization } = useSession();
  const navigate = useNavigate();
  const hospitalName = organization?.name || 'Hospital';
  const ownerName =
    [user?.firstName, user?.lastName].filter(Boolean).join(' ') || user?.email || 'Owner';
  const location = useLocation();
  const ipdActive = location.pathname.startsWith('/hospital-owner/ipd-pricing');
  const [ipdOpen, setIpdOpen] = useState(ipdActive);
  useEffect(() => {
    if (ipdActive) setIpdOpen(true);
  }, [ipdActive]);

  const logout = () => {
    clearSession('logout');
    navigate('/login', { replace: true });
  };

  return (
    <div className="flex h-full flex-col">
      <div className="flex items-center gap-3 px-3 py-5">
        <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-600 text-white">
          <Building2 size={20} />
        </span>
        <div className="min-w-0">
          <p className="truncate text-sm font-bold text-slate-900">{hospitalName}</p>
          <p className="text-xs text-slate-500">Owner Workspace</p>
        </div>
      </div>

      <nav className="flex-1 overflow-y-auto px-3 pb-4">
        <div className="mb-6">
          <p className="px-3 pb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-400">
            Fee &amp; Pricing Management
          </p>
          <button
            type="button"
            onClick={() => setIpdOpen((open) => !open)}
            className={`flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-left text-sm font-medium transition ${ipdActive ? 'bg-blue-50 text-blue-700' : 'text-slate-600 hover:bg-slate-100'}`}
            aria-expanded={ipdOpen}
          >
            <BedDouble size={18} />
            <span className="flex-1">Bed &amp; IPD Pricing Management</span>
            <ChevronDown size={16} className={ipdOpen ? 'rotate-180' : ''} />
          </button>
          {ipdOpen && (
            <div className="ml-6 mt-1 space-y-1 border-l border-slate-200 pl-2">
              {IPD_LINKS.map(([key, label]) => (
                <NavLink
                  key={key}
                  to={`/hospital-owner/ipd-pricing/${key}`}
                  onClick={onNavigate}
                  className={({ isActive }) =>
                    `block rounded-md px-3 py-2 text-sm ${isActive ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-100'}`
                  }
                >
                  {label}
                </NavLink>
              ))}
            </div>
          )}
        </div>
        {NAV_SECTIONS.map((section) => {
          const visibleItems = section.items;
          if (!visibleItems.length) return null;
          return (
            <div key={section.label} className="mb-6">
              <p className="px-3 pb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                {section.label}
              </p>
              <div className="space-y-1">
                {visibleItems.map((item) => (
                  <NavItem key={item.key} item={item} onNavigate={onNavigate} />
                ))}
              </div>
            </div>
          );
        })}
      </nav>

      <div className="border-t border-slate-200 p-3">
        <div className="flex items-center gap-3 rounded-lg bg-slate-50 px-3 py-2.5">
          <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-slate-900 text-sm font-semibold text-white">
            {ownerName.charAt(0).toUpperCase()}
          </span>
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-medium text-slate-900">{ownerName}</p>
            <p className="truncate text-xs text-slate-500">Hospital Owner</p>
          </div>
          <button
            type="button"
            onClick={logout}
            aria-label="Logout"
            title="Logout"
            className="rounded-lg p-2 text-slate-500 transition hover:bg-slate-200 hover:text-slate-900"
          >
            <LogOut size={17} />
          </button>
        </div>
      </div>
    </div>
  );
}

export default function OwnerLayout() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();
  const { organization } = useSession();
  const hospitalName = organization?.name || 'Hospital';

  useEffect(() => {
    setMobileOpen(false);
  }, [location.pathname]);

  return (
    <div className="flex min-h-screen bg-slate-50">
      <aside className="hidden w-64 shrink-0 border-r border-slate-200 bg-white lg:block">
        <div className="sticky top-0 h-screen">
          <SidebarContent />
        </div>
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-40 lg:hidden">
          <div
            className="absolute inset-0 bg-slate-900/50"
            onClick={() => setMobileOpen(false)}
            aria-hidden="true"
          />
          <aside className="absolute inset-y-0 left-0 z-50 w-72 max-w-[85vw] bg-white shadow-xl">
            <button
              type="button"
              onClick={() => setMobileOpen(false)}
              aria-label="Close menu"
              className="absolute right-3 top-3 rounded-lg p-2 text-slate-500 hover:bg-slate-100"
            >
              <X size={18} />
            </button>
            <SidebarContent onNavigate={() => setMobileOpen(false)} />
          </aside>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
          <div className="flex items-center gap-3 px-4 py-3 sm:px-6">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Open menu"
              className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 lg:hidden"
            >
              <Menu size={20} />
            </button>
            <div className="min-w-0">
              <p className="truncate text-sm font-semibold text-slate-900">{hospitalName}</p>
              <p className="text-xs text-slate-500">Hospital Owner Dashboard</p>
            </div>
            <NotificationBell inboxPath="/hospital-owner/notifications" />
          </div>
        </header>

        <main className="flex-1 px-4 py-6 sm:px-6 lg:px-8">
          <div className="mx-auto w-full max-w-7xl">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
