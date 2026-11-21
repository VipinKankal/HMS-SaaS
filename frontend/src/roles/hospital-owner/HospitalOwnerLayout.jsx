import { Navigate } from 'react-router-dom';
import { useState, useEffect } from 'react';

import { hospitalOwnerNavData } from './nav-config';
import { DashboardLayout } from '../../layouts/dashboard';
import { getSessionManager } from '../../services/sessionManager';
import { createOwnerApiClient } from './services/ownerPortalClient';
import { OwnerRuntimeContext } from './components/OwnerRuntimeContext';
import { ownerIdentity, readOwnerAuth } from './services/ownerSession';
import { OwnerModuleQueryProvider } from './components/OwnerModuleQueryProvider';
import { OwnerNotificationsBell } from './components/notifications/OwnerHeaderControls';

function HospitalOwnerLayout({ children, ...props }) {
  const manager = getSessionManager('HOSPITAL_OWNER');
  const [ready, setReady] = useState(Boolean(manager.getAuth()?.accessToken));
  useEffect(() => { manager.bootstrap().finally(() => setReady(true)); }, [manager]);
  if (!ready) return null;
  const auth = manager.getAuth() || readOwnerAuth();
  const identity = ownerIdentity(auth);
  if (!identity) return <Navigate to="/login" replace />;
  const api = createOwnerApiClient({ accessToken: auth.accessToken });
  return <OwnerModuleQueryProvider><OwnerRuntimeContext.Provider value={{api,identity}}><DashboardLayout {...props} navData={hospitalOwnerNavData} hideWorkspaces notificationControl={<OwnerNotificationsBell/>}>{children}</DashboardLayout></OwnerRuntimeContext.Provider></OwnerModuleQueryProvider>;
}
export { HospitalOwnerLayout };
