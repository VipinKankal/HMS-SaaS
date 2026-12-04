import { Outlet } from 'react-router-dom';

import { Iconify } from '../../components/iconify';
import { DashboardLayout } from '../../layouts/dashboard';
import { HospitalRoleGuard } from '../../components/HospitalRoleGuard';
import { HospitalLogoutControl } from '../../components/HospitalLogoutDialog';

const navData = [
  {
    title: 'IPD Medical Clearance',
    path: '/doctor/ipd-medical-clearance',
    icon: <Iconify icon="solar:health-bold-duotone" />,
  },
  {
    title: 'My Profile',
    path: '/doctor/profile',
    icon: <Iconify icon="solar:user-circle-bold-duotone" />,
  },
];

export function DoctorLayout() {
  return (
    <HospitalRoleGuard role="DOCTOR">
      <DashboardLayout
        navData={navData}
        hideWorkspaces
        accountControl={<HospitalLogoutControl role="DOCTOR" />}
      >
        <Outlet />
      </DashboardLayout>
    </HospitalRoleGuard>
  );
}
