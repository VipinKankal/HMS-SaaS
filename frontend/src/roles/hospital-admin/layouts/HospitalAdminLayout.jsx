import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  CalendarDays,
  Building2,
  ClipboardCheck,
  FileText,
  History,
  LayoutDashboard,
  Lock,
  LogOut,
  Mail,
  Menu,
  ShieldCheck,
  UserCog,
  UserPlus,
  UserRound,
  Users,
  ClipboardList,
  X,
  Package,
} from 'lucide-react';
import { clearSession } from '../../../auth/session';
import { useSession } from '../../../shared/hooks/useSession';
import NotificationBell from '../../../shared/notifications/NotificationBell';

const NAV_SECTIONS = [
  {
    label: 'Staff workspace',
    items: [
      { key: 'overview', label: 'Overview', icon: LayoutDashboard, to: '/hospital-admin/overview' },
      { key: 'directory', label: 'Staff Directory', icon: Users, to: '/hospital-admin/directory' },
      { key: 'onboarding', label: 'Add Staff', icon: UserPlus, to: '/hospital-admin/onboarding' },
      { key: 'invitations', label: 'Invitations', icon: Mail, to: '/hospital-admin/invitations' },
      { key: 'access', label: 'Login Access', icon: ShieldCheck, to: '/hospital-admin/access' },
    ],
  },
  {
    label: 'Administration',
    items: [
      { key: 'roles', label: 'Role Management', icon: UserCog, to: '/hospital-admin/roles' },
      { key: 'laboratory', label: 'Laboratory Test Catalog', icon: ClipboardList, to: '/hospital-admin/laboratory-catalog' },
      { key: 'laboratory-packages', label: 'Laboratory Packages', icon: Package, to: '/hospital-admin/laboratory-packages' },
      { key: 'rooms', label: 'Ward & Bed Management', icon: Building2, to: '/hospital-admin/rooms' },
      { key: 'wards', label: 'Wards', icon: Building2, to: '/hospital-admin/wards' },
      { key: 'beds', label: 'Bed Inventory', icon: Building2, to: '/hospital-admin/beds' },
      { key: 'departments', label: 'Departments', icon: Building2, to: '/hospital-admin/departments' },
      { key: 'ipd-packages', label: 'IPD Packages', icon: ClipboardList, to: '/hospital-admin/ipd-packages' },
      { key: 'shifts', label: 'Duty & Shifts', icon: CalendarDays, to: '/hospital-admin/shifts' },
      { key: 'documents', label: 'Staff Documents', icon: FileText, to: '/hospital-admin/documents' },
      { key: 'checklist', label: 'Onboarding Checklist', icon: ClipboardCheck, to: '/hospital-admin/checklist' },
      { key: 'audit', label: 'Activity & Audit', icon: History, to: '/hospital-admin/audit' },
    ],
  },
  {
    label: 'Account',
    items: [
      { key: 'profile', label: 'Profile & Security', icon: Lock, to: '/hospital-admin/profile' },
    ],
  },
];

function NavItem({ item, onNavigate }) {
  return (
    <NavLink
      to={item.to}
      onClick={onNavigate}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition ${
          isActive
            ? 'bg-blue-600 text-white shadow-sm'
            : 'text-slate-300 hover:bg-slate-800 hover:text-white'
        }`
      }
    >
      <item.icon size={17} className="shrink-0" />
      <span className="truncate">{item.label}</span>
    </NavLink>
  );
}

function SidebarContent({ onNavigate }) {
  const { user, organization } = useSession();
  const navigate = useNavigate();
  const hospitalName = organization?.name || 'Hospital';
  const adminName = [user?.firstName, user?.lastName].filter(Boolean).join(' ') || user?.email || 'Administrator';

  const logout = () => {
    clearSession('logout');
    navigate('/login', { replace: true });
  };

  return (
    <div className="flex h-full flex-col bg-slate-900">
      <div className="flex items-center gap-3 px-4 py-5">
        <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-600 text-white">
          <UserRound size={20} />
        </span>
        <div className="min-w-0">
          <p className="truncate text-sm font-bold text-white">{hospitalName}</p>
          <p className="text-xs text-slate-400">Hospital Admin Console</p>
        </div>
      </div>

      <nav className="flex-1 overflow-y-auto px-3 pb-4">
        {NAV_SECTIONS.map((section) => (
          <div key={section.label} className="mb-6">
            <p className="px-3 pb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
              {section.label}
            </p>
            <div className="space-y-1">
              {section.items.map((item) => (
                <NavItem key={item.key} item={item} onNavigate={onNavigate} />
              ))}
            </div>
          </div>
        ))}
      </nav>

      <div className="border-t border-slate-800 p-3">
        <div className="flex items-center gap-3 rounded-lg bg-slate-800 px-3 py-2.5">
          <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-blue-600 text-sm font-semibold text-white">
            {adminName.charAt(0).toUpperCase()}
          </span>
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-medium text-white">{adminName}</p>
            <p className="truncate text-xs text-slate-400">Hospital Administrator</p>
          </div>
          <button
            type="button"
            onClick={logout}
            aria-label="Logout"
            title="Logout"
            className="rounded-lg p-2 text-slate-400 transition hover:bg-slate-700 hover:text-white"
          >
            <LogOut size={17} />
          </button>
        </div>
      </div>
    </div>
  );
}

function BranchSwitcher() {
  const { branches, selectedBranch, branchSelect } = useSession();
  const visible = branches || [];

  useEffect(() => {
    if (visible.length > 0 && !selectedBranch) {
      branchSelect(visible[0].id);
    }
  }, [visible, selectedBranch, branchSelect]);

  if (visible.length < 2) return null;

  return (
    <label className="flex items-center gap-2 text-sm text-slate-600">
      <span className="hidden text-xs font-semibold uppercase tracking-wide text-slate-400 sm:inline">Branch</span>
      <select
        value={selectedBranch || ''}
        onChange={(event) => branchSelect(event.target.value)}
        aria-label="Branch"
        className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-sm text-slate-800 focus:border-blue-500 focus:outline-none"
      >
        {visible.map((branch) => (
          <option key={branch.id} value={branch.id}>
            {branch.name}
          </option>
        ))}
      </select>
    </label>
  );
}

export default function HospitalAdminLayout() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();
  const { organization, user } = useSession();
  const hospitalName = organization?.name || 'Hospital';
  const adminName = [user?.firstName, user?.lastName].filter(Boolean).join(' ') || 'Administrator';

  useEffect(() => {
    setMobileOpen(false);
  }, [location.pathname]);

  return (
    <div className="flex min-h-screen bg-slate-50">
      <aside className="hidden w-64 shrink-0 lg:block">
        <div className="sticky top-0 h-screen">
          <SidebarContent />
        </div>
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-40 lg:hidden">
          <div className="absolute inset-0 bg-slate-900/50" onClick={() => setMobileOpen(false)} aria-hidden="true" />
          <aside className="absolute inset-y-0 left-0 z-50 w-72 max-w-[85vw] shadow-xl">
            <button
              type="button"
              onClick={() => setMobileOpen(false)}
              aria-label="Close menu"
              className="absolute right-3 top-3 z-10 rounded-lg bg-slate-800 p-2 text-slate-300 hover:bg-slate-700"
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
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-semibold text-slate-900">{hospitalName}</p>
              <p className="text-xs text-slate-500">Staff &amp; Login Account Management</p>
            </div>
            <span className="hidden items-center gap-2 text-sm text-slate-500 md:flex">
              <Users size={15} className="text-slate-400" />
              {adminName}
            </span>
            <NotificationBell inboxPath="/hospital-admin/notifications" />
            <BranchSwitcher />
          </div>
        </header>

        <main className="flex-1 px-4 py-6 sm:px-6 lg:px-8">
          <div className="mx-auto w-full max-w-6xl">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
