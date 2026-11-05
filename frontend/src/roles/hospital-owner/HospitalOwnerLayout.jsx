import { DashboardLayout } from 'src/layouts/dashboard';

import { hospitalOwnerNavData } from './nav-config';
import { ownerDemoContext } from './services/ownerPortalClient';
import { OwnerRuntimeContext } from './components/OwnerRuntimeContext';
import { OwnerModuleQueryProvider } from './components/OwnerModuleQueryProvider';
import { OwnerNotificationsBell } from './components/notifications/OwnerHeaderControls';

function HospitalOwnerLayout({ children, api = null, identity = ownerDemoContext, ...props }) {
  return <OwnerModuleQueryProvider><OwnerRuntimeContext.Provider value={{api,identity}}><DashboardLayout {...props} navData={hospitalOwnerNavData} hideWorkspaces notificationControl={<OwnerNotificationsBell/>}>{children}</DashboardLayout></OwnerRuntimeContext.Provider></OwnerModuleQueryProvider>;
}
export { HospitalOwnerLayout };
