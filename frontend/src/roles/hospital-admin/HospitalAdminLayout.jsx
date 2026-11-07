import './styles/portal.css';

import { useState, useEffect } from 'react';
import { Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Mail, Bell, Users, History, UserPlus, FolderOpen, ListChecks,
  LayoutGrid, CircleUser, ShieldCheck, CalendarDays, LayoutDashboard,
} from 'lucide-react';

import NotificationsNoneIcon from '@mui/icons-material/NotificationsNone';
import {
  Box, Card, Alert, Badge, Stack, Button, Dialog, Typography,
  DialogTitle, DialogContent,
} from '@mui/material';

import { DashboardLayout, DashboardContent } from 'src/layouts/dashboard';
import { apiFetch } from 'src/services/apiClient';

import { hospitalAdminNavigation } from './constants/modules';
import BranchAuditPage from './pages/activity-audit/BranchAuditPage';
import BranchOperationsPage from './pages/pending-tasks/BranchOperationsPage';
import { can, useAdmin } from './components/AdminContext';
import RegisteredBranchStaffPage from './pages/staff-directory/RegisteredBranchStaffPage';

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
  const navData = hospitalAdminNavigation.filter((item) => can(session, item.permission)).map((item) => ({
    title: item.title,
    path: item.path,
    icon: <LayoutSection item={item} />,
  }));
  return (
    <DashboardLayout
      navData={navData}
      hideWorkspaces
      searchControl={<HeaderControls />}
      notificationControl={<NotificationControl />}
      accountControl={<ProfileControl />}
    >
      <Toaster position="top-right" />
      <Outlet />
    </DashboardLayout>
  );
}

function LayoutWithAuth() {
  const { session } = useAdmin();
  const navigate = useNavigate();
  useEffect(() => {
    if (!session) navigate('/hospital-admin/login', { replace: true });
  }, [session, navigate]);
  if (!session) return null;
  return <Layout />;
}

export function HospitalAdminLayout() {
  return (
    <OwnerModuleQueryProvider>
      <AdminSessionProvider>
        <LayoutWithAuth />
      </AdminSessionProvider>
    </OwnerModuleQueryProvider>
  );
}
