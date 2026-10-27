import { Navigate } from 'react-router-dom';
import { useSession } from '../../../shared/hooks/useSession';

export default function ReceptionistRoute({ children }) {
  const { accessToken, roles } = useSession();
  if (!accessToken) return <Navigate to="/login" replace />;
  if (!roles.includes('RECEPTIONIST')) return <Navigate to="/access-denied" replace />;
  return children;
}
