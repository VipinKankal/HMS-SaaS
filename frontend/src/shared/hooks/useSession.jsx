import { useEffect, useState, useCallback } from 'react';
import {
  getSession,
  getAccessToken,
  getRefreshToken,
  setAuthenticatedSession,
  selectSessionBranch,
  clearSession,
  subscribeToSession,
} from '../../auth/session';

export function useSession() {
  const [session, setSessionState] = useState(() => getSession());

  useEffect(() => {
    const unsub = subscribeToSession((session, event) => {
      setSessionState(session);
    });
    return unsub;
  }, []);

  const user = session?.auth?.user;
  const organization = session?.auth?.organization;
  const branches = session?.auth?.branches || [];
  const roles = session?.auth?.roles || [];
  const selectedBranch = session?.selectedBranch || null;
  const permissions = session?.auth?.permissions || [];
  const features = session?.auth?.features || [];
  const accessToken = session?.accessToken;
  const refreshToken = session?.refreshToken;

  const login = useCallback((auth) => {
    setAuthenticatedSession(auth);
  }, []);

  const logout = useCallback(() => {
    clearSession('logout');
  }, []);

  const branchSelect = useCallback((branchId) => {
    selectSessionBranch(branchId);
  }, []);

  return {
    session,
    user,
    organization,
    branches,
    roles,
    selectedBranch,
    permissions,
    features,
    accessToken,
    refreshToken,
    login,
    logout,
    branchSelect,
  };
}
