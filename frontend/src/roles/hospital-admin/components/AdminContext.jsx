import { useQueryClient } from '@tanstack/react-query';
import { useState, useEffect, useContext, createContext } from 'react';

import { apiFetch } from 'src/services/apiClient';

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
      companyId: auth.user?.companyId || auth.companyId || '',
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
  const [session, setSession] = useState(readSession);
  useEffect(() => {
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
  }, [client]);
  return (
    <AdminContext.Provider value={{ session, api: apiFetch, branch: session?.branches?.[0] || null, demo: false }}>
      {children}
    </AdminContext.Provider>
  );
}
export function can(session, permission) {
  if (!session) return false;
  const roles = session.roles || [];
  if (roles.includes('HOSPITAL_ADMIN')) return true;
  if (!permission) return false;
  return session.permissions?.includes(permission) === true;
}
