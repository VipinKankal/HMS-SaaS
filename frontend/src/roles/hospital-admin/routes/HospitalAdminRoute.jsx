import { Navigate } from 'react-router-dom';
import { useSession } from '../../../shared/hooks/useSession';

/**
 * Guard for the HOSPITAL_ADMIN workspace. The role claim comes from the verified JWT/session
 * (never from a URL or local state); server-side branch isolation is enforced by the backend
 * on every staff API call regardless of what this guard allows into the layout.
 */
export default function HospitalAdminRoute({ children }) {
  const { accessToken, roles } = useSession();
  if (!accessToken) return <Navigate to="/login" replace />;
  if (!Array.isArray(roles) || !roles.includes('HOSPITAL_ADMIN')) {
    return <Navigate to="/access-denied" replace />;
  }
  return children;
}
