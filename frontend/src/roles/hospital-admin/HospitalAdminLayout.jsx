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
  Mail, Users, LogOut, History, Package, UserPlus,
  ScanLine, Building2, BedDouble, FolderOpen, ListChecks,
  CircleUser, ShieldCheck, Stethoscope, CalendarDays, FlaskConical, LayoutDashboard,
  Bell,
} from 'lucide-react';
import { Badge, IconButton } from '@mui/material';

import { hospitalAdminNavigation } from './constants/modules';
import { can, useAdmin, AdminSessionProvider } from './components/AdminContext';
import { initialAdminNotifications } from './pages/notifications/hospital-admin-demo-data';
import { HospitalAdminNotificationsDrawer } from './pages/notifications/hospital-admin-notifications-drawer';

const ADMIN_NOTIFICATIONS_STORAGE_KEY = 'hms-hospital-admin-notifications';

function readPersistedNotifications() {
  try {
    const saved = JSON.parse(localStorage.getItem(ADMIN_NOTIFICATIONS_STORAGE_KEY) || 'null');
    return Array.isArray(saved) ? saved : initialAdminNotifications;
  } catch {
    return initialAdminNotifications;
  }
}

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
  const [notifications, setNotifications] = useState(readPersistedNotifications);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const unreadCount = notifications.filter((notification) => !notification.read && !notification.archived).length;
  useEffect(() => {
    localStorage.setItem(ADMIN_NOTIFICATIONS_STORAGE_KEY, JSON.stringify(notifications));
  }, [notifications]);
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
      notificationControl={
        <>
          <IconButton
            aria-label={`Notifications, ${unreadCount} unread`}
            onClick={() => setNotificationsOpen(true)}
          >
            <Badge badgeContent={unreadCount} color="error">
              <Bell size={21} aria-hidden="true" />
            </Badge>
          </IconButton>
          <HospitalAdminNotificationsDrawer
            open={notificationsOpen}
            onClose={() => setNotificationsOpen(false)}
            onNavigate={(destination) => {
              setNotificationsOpen(false);
              navigate(destination === 'radiology'
                ? '/hospital-admin/clinical-configuration/radiology'
                : `/hospital-admin/${destination}`);
            }}
            onViewAll={() => {
              setNotificationsOpen(false);
              navigate('/hospital-admin/notifications');
            }}
            notifications={notifications}
            setNotifications={setNotifications}
          />
        </>
      }
    >
      {location.pathname === '/hospital-admin/logout'
        ? <HospitalLogoutDialog role="HOSPITAL_ADMIN" onCancel={() => navigate('/hospital-admin', { replace: true })} />
        : <Outlet context={{ notifications, setNotifications }} />}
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
