import HospitalAdminMain from './main';
import { HospitalRoleGuard } from '../../components/HospitalRoleGuard';

export function HospitalAdminLayout() {
  return (
    <HospitalRoleGuard role="HOSPITAL_ADMIN">
      <HospitalAdminMain />
    </HospitalRoleGuard>
  );
}
