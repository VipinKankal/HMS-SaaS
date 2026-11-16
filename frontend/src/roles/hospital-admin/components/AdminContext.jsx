import { apiFetch } from 'src/services/apiClient';
import { useQueryClient } from '@tanstack/react-query';
import { useState, useEffect, useContext, createContext } from 'react';
import { getSessionManager } from 'src/services/sessionManager';
import { createOwnerApiClient } from 'src/roles/hospital-owner/services/ownerPortalClient';

const ADMIN_AUTH_STORAGE_KEY = 'hms-hospital-admin-auth';

function readAdminAuth() {
  try {
    return JSON.parse(localStorage.getItem(ADMIN_AUTH_STORAGE_KEY) || 'null');
  } catch {
    return null;
  }
}

function readSession() {
  try {
    const auth = JSON.parse(localStorage.getItem(ADMIN_AUTH_STORAGE_KEY) || 'null');
    if (!auth?.accessToken) return null;
    return {
      user: {
        id: auth.user?.id || auth.userId,
        firstName: auth.user?.firstName || auth.user?.name || '',
        lastName: auth.user?.lastName || auth.user?.name || '',
        email: auth.user?.email || auth.email || '',
        role: auth.user?.role || auth.role || '',
        organizationId: auth.user?.organizationId || auth.organizationId || '',
        branchId: auth.user?.branchId || auth.branchId || '',
        permissions: auth.permissions || auth.user?.permissions || [],
      },
      roles: auth.roles || auth.user?.roles || [],
      branches: auth.user?.branches || auth.branches || [],
      organizationId: auth.user?.organizationId || auth.organizationId || '',
    };
  } catch {
    return null;
  }
}

export const AdminContext = createContext({
  session: null,
  api: apiFetch,
  branch: null,
  demo: false,
});
export const useAdmin = () => useContext(AdminContext);
export function AdminSessionProvider({ children }) {
  const client = useQueryClient();
  const manager = getSessionManager('HOSPITAL_ADMIN');
  const [ready, setReady] = useState(false);
  const [session, setSession] = useState(() => readSessionFromManager(manager) || readSession());
  useEffect(() => {
    manager.bootstrap().then(() => {
      setSession(readSessionFromManager(manager));
      setReady(true);
    });
    const refresh = (event) => {
      if (event.key === ADMIN_AUTH_STORAGE_KEY) {
        setSession(readSession());
        client.removeQueries({ queryKey: ['hospital-admin'] });
      }
    };
    window.addEventListener('storage', refresh);
    return () => {
      window.removeEventListener('storage', refresh);
    };
  }, [client, manager]);
  const api = session?.user ? createOwnerApiClient({ accessToken: manager.getAuth()?.accessToken }) : apiFetch;
  return (
    <AdminContext.Provider value={{ session, ready, api, branch: session?.branches?.[0] || null, demo: false }}>
      {children}
    </AdminContext.Provider>
  );
}

function readSessionFromManager(manager) {
  const auth = manager.getAuth();
  if (!auth) return null;
  return { user: { id: auth.user?.id || auth.userId, firstName: auth.user?.firstName || '', lastName: auth.user?.lastName || '', email: auth.user?.email || '', role: auth.user?.role || '', organizationId: auth.user?.organizationId || '', branchId: auth.user?.branchId || '', permissions: auth.permissions || [] }, roles: auth.roles || [], branches: auth.branches || [], organizationId: auth.organization?.id || auth.organizationId || '' };
}
export function can(session, permission) {
  if (!session) return false;
  const roles = session.roles || [];
  if (roles.includes('HOSPITAL_ADMIN')) return true;
  if (!permission) return false;
  return session.permissions?.includes(permission) === true;
}
