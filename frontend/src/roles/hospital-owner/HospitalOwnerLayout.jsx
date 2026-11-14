import { Navigate } from 'react-router-dom';
import { DashboardLayout } from 'src/layouts/dashboard';

import { hospitalOwnerNavData } from './nav-config';
import { createOwnerApiClient } from './services/ownerPortalClient';
import { OwnerRuntimeContext } from './components/OwnerRuntimeContext';
import { ownerIdentity, readOwnerAuth } from './services/ownerSession';
import { OwnerModuleQueryProvider } from './components/OwnerModuleQueryProvider';
import { OwnerNotificationsBell } from './components/notifications/OwnerHeaderControls';

function HospitalOwnerLayout({ children, ...props }) {
  const auth = readOwnerAuth();
  const identity = ownerIdentity(auth);
  if (!identity) return <Navigate to="/hospital-owner/login" replace />;
  const api = createOwnerApiClient({ accessToken: auth.accessToken });
  return <OwnerModuleQueryProvider><OwnerRuntimeContext.Provider value={{api,identity}}><DashboardLayout {...props} navData={hospitalOwnerNavData} hideWorkspaces notificationControl={<OwnerNotificationsBell/>}>{children}</DashboardLayout></OwnerRuntimeContext.Provider></OwnerModuleQueryProvider>;
}
export { HospitalOwnerLayout };
