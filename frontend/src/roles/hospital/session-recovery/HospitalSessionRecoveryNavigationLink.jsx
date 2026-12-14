import { Link } from 'react-router-dom';
import { ShieldCheck } from 'lucide-react';

export const HOSPITAL_SESSION_RECOVERY_PATHS = Object.freeze({
  HOSPITAL_OWNER: '/hospital-owner/session-recovery',
  HOSPITAL_ADMIN: '/hospital-admin/session-recovery',
  RECEPTIONIST: '/receptionist/session-recovery',
  DOCTOR: '/doctor/session-recovery',
  LABORATORY_STAFF: '/laboratory/session-recovery',
  RADIOLOGY_STAFF: '/radiology/session-recovery',
});

export function HospitalSessionRecoveryNavigationLink({ role, className, onClick }) {
  return (
    <Link
      to={HOSPITAL_SESSION_RECOVERY_PATHS[role]}
      className={className}
      onClick={onClick}
      style={{ textDecoration: 'none' }}
    >
      <ShieldCheck size={17} />
      <span>Browser Recovery</span>
    </Link>
  );
}
