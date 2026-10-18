import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Search,
  Bell,
  User,
  LogOut,
  Home,
  UserPlus,
  Calendar,
  Heart,
  Stethoscope,
  Zap,
  Bed,
  DollarSign,
  BarChart3,
  Settings,
  Menu,
  TestTube,
  Image,
  Rocket,
} from 'lucide-react';
import { useSession } from '../hooks/useSession';
import { useFeatureFlags } from '../hooks/useFeatureFlags';
import { useBranchContext } from '../hooks/useBranchContext';
import { Button } from '../components/Button';
import { useToast } from '../hooks/useToast';

const ICON_MAP = {
  Home,
  Search,
  Bell,
  User,
  LogOut,
  UserPlus,
  Calendar,
  Heart,
  Stethoscope,
  Zap,
  Bed,
  DollarSign,
  BarChart3,
  Settings,
  Menu,
  TestTube,
  Image,
  Rocket,
};

export default function DashboardLayout() {
  const { user, organization, branches, selectedBranch, permissions, features, roles, logout } =
    useSession();
  const { setSelectedBranch } = useBranchContext();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const selectBranch = (branchId) => {
    const branch = branches.find((b) => b.id === branchId);
    if (!branch) return;
    setSelectedBranch(branch);
    showToast({ title: 'Branch switched', description: `${branch.name} selected`, type: 'info' });
  };

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-background">
      <DashboardHeader
        user={user}
        organization={organization}
        branches={branches}
        selectedBranch={selectedBranch}
        onBranchSelect={selectBranch}
        onLogout={handleLogout}
      />
      <div className="flex h-screen">
        <DashboardSidebar
          user={user}
          organization={organization}
          branches={branches}
          selectedBranch={selectedBranch}
          permissions={permissions}
          features={features}
          roles={roles}
          navigate={navigate}
          location={location}
        />
        <main className="flex-1 flex flex-col p-6 overflow-y-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

function DashboardHeader({
  user,
  organization,
  branches,
  selectedBranch,
  onBranchSelect,
  onLogout,
}) {
  return (
    <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/80 backdrop-blur">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16">
          <div className="flex items-center gap-2 font-bold text-brand-600 text-lg">
            <span className="rounded-full bg-brand-100 px-2 py-0.5 text-xs">HMS</span>
            <span>SaaS</span>
          </div>

          <nav className="hidden md:flex items-center gap-6">
            <a
              href="#"
              className="px-3 py-2 rounded-md text-slate-600 hover:bg-slate-50 transition-colors"
              aria-label="Global search"
            >
              <Search className="mr-2 h-4 w-4" />
            </a>
          </nav>

          <div className="flex items-center gap-3">
            <Button variant="ghost" size="icon" aria-label="Notifications">
              <Bell className="h-4 w-4 text-slate-500" />
            </Button>

            <div className="relative">
              <Button variant="ghost" size="icon" aria-label="User menu">
                <User className="h-4 w-4 text-slate-500" />
              </Button>
              <div className="absolute right-0 mt-2 w-48 rounded-md bg-white shadow-lg p-4 border border-slate-200 shadow-sm">
                <span className="text-sm font-medium text-slate-900">{user?.name || 'User'}</span>
                <p className="text-xs text-slate-500 mt-1">{user?.email || ''}</p>
                <div className="mt-3 pt-3 border-t border-slate-200">
                  <button
                    type="button"
                    className="block w-full text-left px-3 py-2 text-sm text-slate-700 hover:bg-slate-50 transition-colors"
                    onClick={onLogout}
                  >
                    Logout
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>

        {branches && branches.length > 1 && (
          <div className="mt-4 flex items-center gap-2">
            <span className="text-sm text-slate-500">Branch:</span>
            <select
              value={selectedBranch?.id || ''}
              onChange={(e) => onBranchSelect(e.target.value)}
              className="rounded-md border border-slate-300 px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-brand-500"
            >
              <option value="" disabled>
                Select Branch
              </option>
              {branches.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.name}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>
    </header>
  );
}

function DashboardSidebar({
  user,
  organization,
  branches,
  selectedBranch,
  permissions,
  features,
  roles,
  navigate,
  location,
}) {
  const menuItems = [
    { key: 'dashboard', label: 'Dashboard', icon: 'Home', permission: null },
    { key: 'patients', label: 'Patients', icon: 'User', permission: 'PATIENT_VIEW' },
    { key: 'doctors', label: 'Doctors', icon: 'UserPlus', permission: 'DOCTOR_VIEW' },
    {
      key: 'appointments',
      label: 'Appointments',
      icon: 'Calendar',
      permission: 'APPOINTMENT_VIEW',
    },
    { key: 'opd', label: 'OPD', icon: 'Heart', permission: 'OPD_VIEW' },
    { key: 'clinical', label: 'Clinical', icon: 'Stethoscope', permission: 'CLINICAL_NOTES_VIEW' },
    { key: 'laboratory', label: 'Laboratory', icon: 'TestTube', permission: 'LAB_VIEW' },
    { key: 'radiology', label: 'Radiology', icon: 'Image', permission: 'RADIOLOGY_VIEW' },
    { key: 'ipd', label: 'IPD', icon: 'Bed', permission: 'IPD_VIEW' },
    { key: 'billing', label: 'Billing', icon: 'DollarSign', permission: 'BILLING_VIEW' },
    { key: 'reports', label: 'Reports', icon: 'BarChart3', permission: ['REPORT_VIEW', 'REPORT_QUERY'] },
    {
      key: 'users',
      label: 'Staff',
      icon: 'UserPlus',
      permission: ['USER_VIEW', 'USER_MANAGE'],
    },
    { key: 'settings', label: 'Settings', icon: 'Settings', permission: 'SETTINGS_VIEW' },
    {
      key: 'saas/companies',
      label: 'SaaS Companies',
      icon: 'Settings',
      permission: null,
      roles: ['SUPER_ADMIN'],
    },
    {
      key: 'saas/onboarding',
      label: 'Hospital Onboarding',
      icon: 'Rocket',
      permission: null,
      roles: ['SUPER_ADMIN'],
    },
    {
      key: 'super-admin/overview',
      label: 'Super Admin Center',
      icon: 'Rocket',
      permission: null,
      roles: ['SUPER_ADMIN'],
    },
  ];

  return (
    <aside className="w-64 border-r border-slate-200 flex-shrink-0 h-screen flex flex-col p-4">
      <div className="mb-6 text-sm text-slate-500">{organization?.name || 'HMS SaaS'}</div>

      <nav className="space-y-2">
        {menuItems.map((item) => {
          const hasPermission =
            !item.permission ||
            (Array.isArray(item.permission)
              ? item.permission.some((p) => permissions?.includes(p))
              : permissions?.includes(item.permission));
          const hasRequiredRole = !item.roles || item.roles.some((role) => roles?.includes(role));
          const hasFeature =
            !item.key || (item.key !== 'laboratory' && item.key !== 'radiology')
              ? true
              : features?.includes(item.key);

          const IconComponent = ICON_MAP[item.icon] || Home;

          if (item.key === 'dashboard') {
            return (
              <div
                key={item.key}
                className={`flex items-center gap-3 px-2 py-2 rounded-md hover:bg-slate-50 transition-colors ${selectedBranch ? 'text-slate-900' : ''}`}
                onClick={() => navigate('/internal/dashboard')}
                aria-current={location.pathname === '/internal/dashboard' ? 'page' : 'false'}
              >
                <IconComponent className="h-4 w-4 text-slate-500" />
                <span className="font-medium text-slate-700">{item.label}</span>
              </div>
            );
          }

          if (!hasPermission || !hasFeature || !hasRequiredRole) return null;

          return (
            <div
              key={item.key}
              className={`flex items-center gap-3 px-2 py-2 rounded-md hover:bg-slate-50 transition-colors ${location.pathname.startsWith(`/internal/${item.key}`) ? 'bg-brand-50 text-brand-600' : 'text-slate-600'}`}
              onClick={() => navigate(item.key === 'super-admin/overview' ? '/super-admin/overview' : `/internal/${item.key}`)}
              aria-label={item.label}
            >
              <IconComponent className="h-4 w-4" />
              <span className="font-medium truncate">{item.label}</span>
            </div>
          );
        })}
      </nav>
    </aside>
  );
}
