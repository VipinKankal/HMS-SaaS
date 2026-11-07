import { DashboardLayout } from 'src/layouts/dashboard';
import { Navigate } from 'react-router-dom';

import { hospitalOwnerNavData } from './nav-config';
import { createOwnerApiClient } from './services/ownerPortalClient';
import { OwnerRuntimeContext } from './components/OwnerRuntimeContext';
import { OwnerModuleQueryProvider } from './components/OwnerModuleQueryProvider';
import { OwnerNotificationsBell } from './components/notifications/OwnerHeaderControls';
import { ownerIdentity, readOwnerAuth } from './services/ownerSession';

function HospitalOwnerLayout({ children, ...props }) {
  const auth = readOwnerAuth();
  const identity = ownerIdentity(auth);
  if (!identity) return <Navigate to="/hospital-owner/login" replace />;
  const api = createOwnerApiClient({ baseURL: (import.meta.env.VITE_API_URL || '').replace(/\/$/, ''), accessToken: auth.accessToken });
  return <OwnerModuleQueryProvider><OwnerRuntimeContext.Provider value={{api,identity}}><DashboardLayout {...props} navData={hospitalOwnerNavData} hideWorkspaces notificationControl={<OwnerNotificationsBell/>}>{children}</DashboardLayout></OwnerRuntimeContext.Provider></OwnerModuleQueryProvider>;
}
export { HospitalOwnerLayout };
