import { Navigate } from 'react-router-dom';
import { useSession } from '../../shared/hooks/useSession';

export default function SuperAdminRoute({ children }) {
  const { accessToken, roles, permissions } = useSession();
  if (!accessToken) return <Navigate to="/login" replace />;
  if (!roles.includes('SUPER_ADMIN') && !permissions.includes('SAAS_ADMIN')) return <Navigate to="/access-denied" replace />;
  return children;
}
