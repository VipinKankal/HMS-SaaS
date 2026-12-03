import { Navigate } from 'react-router-dom';
import { useState, useEffect } from 'react';

import { resolveHostname } from '../services/hostnameResolver';
import { getAuth, loginPathForRole, getSessionManager } from '../services/sessionManager';

export function HospitalRoleGuard({ role, children }) {
  const manager = getSessionManager(role);
  const [ready, setReady] = useState(() => {
    const stored = getAuth(manager.storageKey);
    return Boolean(manager.getAuth()?.accessToken || stored?.accessToken);
  });
  useEffect(() => {
    if (ready && manager.getAuth()?.accessToken) return undefined;
    let active = true;
    manager.bootstrap().finally(() => {
      if (active) setReady(true);
    });
    return () => { active = false; };
  }, [manager, ready]);
  if (!ready) return null;
  return manager.getAuth()?.accessToken
    ? children
    : <Navigate to={loginPathForRole(role, resolveHostname(window.location.host).type) || '/login'} replace />;
}
