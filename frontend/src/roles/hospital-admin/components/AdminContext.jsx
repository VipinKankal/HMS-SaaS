import { useQueryClient } from '@tanstack/react-query';
import { useState, useEffect, useContext, createContext } from 'react';

import { createDemoApi } from '../mock-services/mockAdminApi';
import { demoBranch, demoSession } from '../demo-data/seedDemo';
import { DEMO_RESET_EVENT } from '../../../services/demoDataReset';
import { DEMO_KEY, readDemo, DEMO_EVENT } from '../mock-services/mockStorage';

const demoApi = createDemoApi();
function readSession() {
  try {
    return { ...demoSession, user: { ...demoSession.user, ...readDemo().admin } };
  } catch {
    return demoSession;
  }
}
export const AdminContext = createContext({
  session: demoSession,
  api: demoApi,
  branch: demoBranch,
  demo: true,
});
export const useAdmin = () => useContext(AdminContext);
export function AdminSessionProvider({ children }) {
  const client = useQueryClient();
  const [session, setSession] = useState(readSession);
  useEffect(() => {
    const refresh = (event) => {
      if (event.type === DEMO_EVENT || event.type === DEMO_RESET_EVENT || event.key === DEMO_KEY || event.key === null) {
        setSession(readSession());
        client.removeQueries({ queryKey: ['hospital-admin'] });
      }
    };
    window.addEventListener(DEMO_EVENT, refresh);
    window.addEventListener(DEMO_RESET_EVENT, refresh);
    window.addEventListener('storage', refresh);
    return () => {
      window.removeEventListener(DEMO_EVENT, refresh);
      window.removeEventListener(DEMO_RESET_EVENT, refresh);
      window.removeEventListener('storage', refresh);
    };
  }, [client]);
  return (
    <AdminContext.Provider value={{ session, api: demoApi, branch: demoBranch, demo: true }}>
      {children}
    </AdminContext.Provider>
  );
}
export function can(session, permission) {
  return Boolean(
    session?.roles?.includes('HOSPITAL_ADMIN') &&
      (!permission || session.permissions?.includes(permission))
  );
}
