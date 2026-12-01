import './styles/globals.css';

import { Outlet } from 'react-router-dom';

import { HospitalRoleGuard } from '../../components/HospitalRoleGuard';

export function ReceptionistLayout() {
  return (
    <HospitalRoleGuard role="RECEPTIONIST">
      <Outlet />
    </HospitalRoleGuard>
  );
}
