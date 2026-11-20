import './styles/laboratory.css';

import { Outlet } from 'react-router-dom';

import { Iconify } from '../../components/iconify';
import { DashboardLayout } from '../../layouts/dashboard';
import { HospitalRoleGuard } from '../../components/HospitalRoleGuard';
import { HospitalLogoutControl } from '../../components/HospitalLogoutDialog';
import { useLaboratoryDemo, LaboratoryDemoProvider } from './context/LaboratoryDemoContext';

const navData = [
  { title: 'Worklist', path: '/laboratory/worklist', icon: <Iconify icon="solar:clipboard-list-bold-duotone" /> },
  { title: 'Samples', path: '/laboratory/samples', icon: <Iconify icon="solar:test-tube-bold-duotone" /> },
  { title: 'Result Entry', path: '/laboratory/result-entry', icon: <Iconify icon="solar:document-text-bold-duotone" /> },
  { title: 'Reports & History', path: '/laboratory/reports-history', icon: <Iconify icon="solar:document-text-bold-duotone" /> },
  { title: 'Notifications', path: '/laboratory/notifications', icon: <Iconify icon="solar:bell-bing-bold-duotone" /> },
  { title: 'Profile & Settings', path: '/laboratory/profile-settings', icon: <Iconify icon="solar:settings-bold-duotone" /> },
];
function DemoBadge() { const { state } = useLaboratoryDemo(); return <div className="lab-demo-badge">DEMO MODE · {state.reports.length} released</div>; }
export function LaboratoryLayout() { return <HospitalRoleGuard role="LABORATORY"><LaboratoryDemoProvider><DashboardLayout navData={navData} hideWorkspaces accountControl={<HospitalLogoutControl role="LABORATORY" />}><DemoBadge /><Outlet /></DashboardLayout></LaboratoryDemoProvider></HospitalRoleGuard>; }
