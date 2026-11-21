import { Navigate } from 'react-router-dom';
import { useState, useEffect } from 'react';

import { resolveHostname } from '../services/hostnameResolver';
import { loginPathForRole, getSessionManager } from '../services/sessionManager';

export function HospitalRoleGuard({ role, children }) {
  const manager = getSessionManager(role);
  const [ready, setReady] = useState(Boolean(manager.getAuth()?.accessToken));
  useEffect(() => { manager.bootstrap().finally(() => setReady(true)); }, [manager]);
  if (!ready) return null;
  return manager.getAuth()?.accessToken
    ? children
    : <Navigate to={loginPathForRole(role, resolveHostname(window.location.host).type) || '/login'} replace />;
}
