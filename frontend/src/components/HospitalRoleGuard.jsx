import { Navigate } from 'react-router-dom';
import { getSessionManager } from 'src/services/sessionManager';

export function HospitalRoleGuard({ role, children }) {
  return getSessionManager(role).getAuth()?.accessToken ? children : <Navigate to="/login" replace />;
}
