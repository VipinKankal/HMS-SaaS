import { Navigate } from 'react-router-dom';
import { useSession } from '../../../../hooks/useSession';
import { getCurrentHostname, ownsCurrentTenant } from '../../../../lib/tenantHost';

export default function OwnerRoute({ children }) {
  const { accessToken, roles, organization } = useSession();
  if (!accessToken) return <Navigate to="/login" replace />;
  if (!roles.includes('HOSPITAL_OWNER') || !ownsCurrentTenant(organization, getCurrentHostname())) {
    return <Navigate to="/access-denied" replace />;
  }
  return children;
}
