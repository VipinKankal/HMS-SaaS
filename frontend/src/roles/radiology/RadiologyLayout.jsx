import './styles/radiology.css';

import { Outlet } from 'react-router-dom';

import { Iconify } from '../../components/iconify';
import { DashboardLayout } from '../../layouts/dashboard';
import { HospitalRoleGuard } from '../../components/HospitalRoleGuard';
import { HospitalLogoutControl } from '../../components/HospitalLogoutDialog';
import { useRadiologyDemo, RadiologyDemoProvider } from './context/RadiologyDemoContext';

const navData = [
  { title: 'Dashboard', path: '/radiology/dashboard', icon: <Iconify icon="solar:widget-5-bold-duotone" /> },
  { title: 'X-ray Requests', path: '/radiology/requests', icon: <Iconify icon="solar:clipboard-list-bold-duotone" /> },
  { title: 'Image Upload', path: '/radiology/image-upload', icon: <Iconify icon="solar:user-plus-bold-duotone" /> },
  { title: 'Study QC', path: '/radiology/study-qc', icon: <Iconify icon="solar:shield-check-bold-duotone" /> },
  { title: 'Completed Studies', path: '/radiology/completed-studies', icon: <Iconify icon="solar:document-text-bold-duotone" /> },
  { title: 'Notifications', path: '/radiology/notifications', icon: <Iconify icon="solar:bell-bing-bold-duotone" /> },
  { title: 'My Profile', path: '/radiology/profile', icon: <Iconify icon="solar:user-circle-bold-duotone" /> },
];
function DemoBadge() { const { state } = useRadiologyDemo(); return <div className="radio-demo-badge">RADIOLOGY DEMO · {state.studies.length} studies</div>; }
export function RadiologyLayout() { return <HospitalRoleGuard role="RADIOLOGY"><RadiologyDemoProvider><DashboardLayout navData={navData} hideWorkspaces accountControl={<HospitalLogoutControl role="RADIOLOGY" />}><DemoBadge /><Outlet /></DashboardLayout></RadiologyDemoProvider></HospitalRoleGuard>; }
