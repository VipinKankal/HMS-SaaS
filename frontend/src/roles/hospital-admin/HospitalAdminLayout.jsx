import './styles/portal.css';

import {
  Box,
} from '@mui/material';
import { useState, useEffect } from 'react';
import { DashboardLayout } from 'src/layouts/dashboard';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { HospitalLogoutDialog } from 'src/components/HospitalLogoutDialog';
import {
  Mail, Bell, Users, LogOut, History, Package, UserPlus,
  ScanLine, Building2, BedDouble, FolderOpen, ListChecks,
  CircleUser, ShieldCheck, Stethoscope, CalendarDays, FlaskConical, LayoutDashboard,
} from 'lucide-react';

import { hospitalAdminNavigation } from './constants/modules';
import { can, useAdmin, AdminSessionProvider } from './components/AdminContext';

const iconMap = {
  dashboard: LayoutDashboard,
  onboarding: UserPlus,
  staff: Users,
  invitations: Mail,
  access: ShieldCheck,
  shifts: CalendarDays,
  documents: FolderOpen,
  checklists: ListChecks,
  audit: History,
  notifications: Bell,
  profile: CircleUser,
  'role-change': Users,
  'staff-management': Users,
  'clinical-operations': Stethoscope,
  facilities: Building2,
  laboratory: FlaskConical,
  radiology: ScanLine,
  packages: Package,
  'ward-room-bed': BedDouble,
  logout: LogOut,
};

function LayoutSection({ item }) {
  const Icon = iconMap[item.key];
  return <Box component={Icon} sx={{ width: 24, height: 24 }} />;
}

function Layout() {
  const { session } = useAdmin();
  const navigate = useNavigate();
  const location = useLocation();
  const navData = hospitalAdminNavigation.filter((item) => can(session, item.permission)).map((item) => ({
    title: item.title,
    path: item.path,
    icon: <LayoutSection item={item} />,
    children: item.children?.map((child) => {
      const Icon = iconMap[child.key];
      return {
        ...child,
        icon: <Box component={Icon} sx={{ width: 18, height: 18 }} />,
      };
    }),
  }));
  return (
    <DashboardLayout
      navData={navData}
      hideWorkspaces
      navLogoGap={2}
    >
      {location.pathname === '/hospital-admin/logout'
        ? <HospitalLogoutDialog role="HOSPITAL_ADMIN" onCancel={() => navigate('/hospital-admin', { replace: true })} />
        : <Outlet />}
    </DashboardLayout>
  );
}

function LayoutWithAuth() {
  const { session, ready } = useAdmin();
  const navigate = useNavigate();
  useEffect(() => {
    if (ready && !session) navigate('/login', { replace: true });
  }, [ready, session, navigate]);
  if (!ready || !session) return null;
  return <Layout />;
}

export function HospitalAdminLayout() {
  const [client] = useState(() => new QueryClient());
  return (
    <QueryClientProvider client={client}>
      <AdminSessionProvider>
        <LayoutWithAuth />
      </AdminSessionProvider>
    </QueryClientProvider>
  );
}
