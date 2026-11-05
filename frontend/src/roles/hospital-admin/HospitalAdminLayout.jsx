import './styles/portal.css';

import { useState, useEffect } from 'react';
import { toast, Toaster } from 'react-hot-toast';
import { Link, Outlet, useLocation } from 'react-router-dom';
import {
  Mail,
  Bell,
  Users,
  History,
  UserPlus,
  FolderOpen,
  ListChecks,
  LayoutGrid,
  CircleUser,
  ShieldCheck,
  CalendarDays,
  LayoutDashboard,
} from 'lucide-react';

import NotificationsNoneIcon from '@mui/icons-material/NotificationsNone';
import {
  Box,
  Card,
  Alert,
  Badge,
  Stack,
  Button,
  Dialog,
  Typography,
  DialogTitle,
  DialogContent,
} from '@mui/material';

import { DashboardLayout, DashboardContent } from 'src/layouts/dashboard';
import { useOnboardingNotifications } from 'src/roles/super-admin/services/useOnboardingNotifications';
import { OwnerModuleQueryProvider } from 'src/roles/hospital-owner/components/OwnerModuleQueryProvider';
import { assertOnboardingAdminAccess } from 'src/roles/super-admin/services/adminReplacementDemoService';
import { listenHospitalOnboardingEvent } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';
import { readOnboardingSession, ONBOARDING_SESSION_EVENT } from 'src/roles/super-admin/services/onboardingDemoSession';

import { read } from './services/adminService';
import { useAdminQuery } from './hooks/useAdminQuery';
import { hospitalAdminNavigation } from './constants/modules';
import { resetAllDemoData } from '../../services/demoDataReset';
import BranchAuditPage from './pages/activity-audit/BranchAuditPage';
import { getAuthorizedAdminBranches } from './services/branchSessionSecurity';
import BranchOperationsPage from './pages/pending-tasks/BranchOperationsPage';
import { can, useAdmin, AdminSessionProvider } from './components/AdminContext';
import { getRegisteredBranchWorkspace } from './services/branchWorkspaceDemoService';
import RegisteredBranchStaffPage from './pages/staff-directory/RegisteredBranchStaffPage';

function HeaderControls() {
  const { branch } = useAdmin();
  const session = readOnboardingSession('HOSPITAL_ADMIN');
  if (session) return <AuthorizedBranchIndicator session={session} />;
  return <LegacyHeaderControls branch={branch} />;
}
function AuthorizedBranchIndicator({ session }) {
  const [, refresh] = useState(0);
  useEffect(() => {
    const update = () => refresh((value) => value + 1);
    const stop = listenHospitalOnboardingEvent(update);
    window.addEventListener(ONBOARDING_SESSION_EVENT, update);
    window.addEventListener('storage', update);
    return () => { stop?.(); window.removeEventListener(ONBOARDING_SESSION_EVENT, update); window.removeEventListener('storage', update); };
  }, []);
  const branches = getAuthorizedAdminBranches(session);
  if (!branches.length) return <Typography color="error" variant="body2">Branch access revoked</Typography>;
  // One onboarding Admin login grants exactly one branch. Switching requires another authenticated login.
  return <Stack direction="row" alignItems="center" spacing={1}>
    <Typography variant="subtitle2">Active branch: {branches[0].name}</Typography>
    <Button size="small" disabled title="Sign in with another authorized branch account to switch">Branch locked</Button>
  </Stack>;
}

function LegacyHeaderControls({ branch }) {
  const [resetOpen, setResetOpen] = useState(false);
  return (
    <>
      <Typography variant="subtitle2" sx={{ display: { xs: 'none', sm: 'block' } }}>
        {branch?.name || 'Hospital Admin'}
      </Typography>
      <Button onClick={() => setResetOpen(true)}>Reset Demo Data</Button>
      <Dialog open={resetOpen} onClose={() => setResetOpen(false)}>
        <DialogTitle>Reset Hospital Admin Demo?</DialogTitle>
        <DialogContent>
          All frontend demo hospitals, branches, subscriptions, invitations, notifications, audit records,
          and role demo workspaces in this browser will be removed. Authentication is unaffected.
        </DialogContent>
        <Box sx={{ p: 2, display: 'flex', justifyContent: 'flex-end', gap: 1 }}>
          <Button onClick={() => setResetOpen(false)}>Cancel</Button>
          <Button
            onClick={() => {
              try {
                resetAllDemoData();
                setResetOpen(false);
                toast.success('Demo data cleared.');
              } catch (error) {
                toast.error(error.message);
              }
            }}
          >
            Reset Demo Data
          </Button>
        </Box>
      </Dialog>
    </>
  );
}
function NotificationControl() {
  const { session } = useAdmin();
  const onboarding = useOnboardingNotifications('HOSPITAL_ADMIN');
  const query = useAdminQuery(
    ['unread-count'],
    ({ api }) => read(api, '/api/v1/notifications/unread-count'),
    undefined,
    Boolean(session)
  );
  return (
    <Button component={Link} to="/hospital-admin/notifications" aria-label="Admin notifications">
      <Badge badgeContent={onboarding.context ? onboarding.records.filter((item) => !item.read).length : query.data?.count} color="error">
        <NotificationsNoneIcon />
      </Badge>
    </Button>
  );
}
function ProfileControl() {
  const { session } = useAdmin();
  const [open, setOpen] = useState(false);
  return (
    <Stack direction="row" alignItems="center">
      <Typography
        variant="caption"
        color="warning.main"
        sx={{ display: { xs: 'none', md: 'inline' } }}
      >
        Demo Mode
      </Typography>
      <Button size="small" onClick={() => setOpen(true)} aria-label="Demo data status">Data status</Button>
      <Button component={Link} to="/hospital-admin/profile">
        {session?.user?.firstName || 'My Profile'}
      </Button>
      <Dialog open={open} onClose={() => setOpen(false)}><DialogTitle>Demo Data Status</DialogTitle><DialogContent>Source: browser-local shared demo state. Persistence: enabled across navigation and refresh. Integrations: simulated frontend workflows; no backend delivery or account provisioning is claimed.</DialogContent><Box sx={{ p: 2, display: 'flex', justifyContent: 'flex-end' }}><Button onClick={() => setOpen(false)}>Close</Button></Box></Dialog>
    </Stack>
  );
}
function Layout() {
  const { session } = useAdmin();
  return (
    <DashboardLayout
      navData={hospitalAdminNavigation.filter((item) => can(session, item.permission)).map((item) => ({
        title: item.title,
        path: item.path,
        icon: (
          <Box
            component={
              {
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
              }[item.key]
            }
            sx={{ width: 24, height: 24 }}
          />
        ),
      }))}
      hideWorkspaces
      searchControl={<HeaderControls />}
      notificationControl={<NotificationControl />}
      accountControl={<ProfileControl />}
    >
      <Toaster position="top-right" />
      <OnboardingBranchAccess><Outlet /></OnboardingBranchAccess>
    </DashboardLayout>
  );
}
function OnboardingBranchAccess({ children }) {
  const [, refresh] = useState(0);
  const { pathname } = useLocation();
  useEffect(() => {
    const update = () => refresh((value) => value + 1);
    const stop = listenHospitalOnboardingEvent(update);
    window.addEventListener(ONBOARDING_SESSION_EVENT, update);
    window.addEventListener('storage', update);
    return () => { stop?.(); window.removeEventListener(ONBOARDING_SESSION_EVENT, update); window.removeEventListener('storage', update); };
  }, []);
  const context = readOnboardingSession('HOSPITAL_ADMIN');
  if (!context) return children;
  let branch;
  try { branch = assertOnboardingAdminAccess(context); }
  catch (failure) { return <DashboardContent><Alert severity="error">Access denied. {failure.message}</Alert></DashboardContent>; }
  if (['/hospital-admin/notifications', '/hospital-admin/pending-tasks'].includes(pathname)) return children;
  if (pathname === '/hospital-admin/audit') return <BranchAuditPage />;
  if (['/hospital-admin/staff', '/hospital-admin/onboarding'].includes(pathname)) return <RegisteredBranchStaffPage />;
  const section = pathname.split('/')[2];
  if (['invitations', 'access', 'shifts'].includes(section) && pathname === `/hospital-admin/${section}`) return <BranchOperationsPage section={section} />;
  const workspace = getRegisteredBranchWorkspace(context);
  return <DashboardContent>
    <Typography variant="h4" sx={{ mb: 2 }}>Registered Branch Workspace</Typography>
    <Card sx={{ p: 3 }}>
      <Typography variant="h6">{workspace.branchName || workspace.branchId}</Typography>
      <Typography color="text.secondary">Branch ID: {workspace.branchId}</Typography>
      <Typography color="text.secondary">Subscription: {workspace.subscriptionStatus}</Typography>
      <Typography sx={{ mt: 1 }}>{workspace.unresolvedCount} unresolved tasks · {workspace.overdueCount} overdue</Typography>
      <Button component={Link} to="/hospital-admin/audit" sx={{ mt: 1 }}>View branch audit</Button>
    </Card>
    <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mt: 2 }}>
      {workspace.categories.map((category) => <Card key={category.id} sx={{ p: 2, flex: 1 }}>
        <Typography variant="subtitle1">{category.title}</Typography>
        <Typography variant="h5">{category.count}</Typography>
        <Button component={Link} to="/hospital-admin/pending-tasks">Review verified tasks</Button>
      </Card>)}
    </Stack>
    {pathname !== '/hospital-admin' && <Alert severity="info" sx={{ mt: 2 }}>
      This registered branch uses its own verified recovery records. Legacy fixed-branch staff
      forms are intentionally disabled until a branch-scoped frontend data adapter is available.
      You can review and take responsibility for existing verified tasks above.
    </Alert>}
  </DashboardContent>;
}
export function HospitalAdminLayout() {
  return (
    <OwnerModuleQueryProvider>
      <AdminSessionProvider>
        <Layout />
      </AdminSessionProvider>
    </OwnerModuleQueryProvider>
  );
}
