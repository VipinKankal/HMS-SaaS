import './styles/portal.css';

import { useEffect, useState } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  Box,
} from '@mui/material';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { DashboardLayout } from 'src/layouts/dashboard';
import { HospitalLogoutDialog } from 'src/components/HospitalLogoutDialog';
import {
  Mail, Bell, Users, History, UserPlus, FolderOpen, ListChecks,
  LayoutGrid, CircleUser, ShieldCheck, CalendarDays, LayoutDashboard,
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
  'create-services': LayoutGrid,
  laboratory: LayoutGrid,
  radiology: LayoutGrid,
  'ward-room-bed': LayoutGrid,
  packages: LayoutGrid,
  logout: CircleUser,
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
    children: item.children,
  }));
  return (
    <DashboardLayout
      navData={navData}
      hideWorkspaces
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
