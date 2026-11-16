import './SuperAdminTables.css';

import { Navigate } from 'react-router-dom';
import { useEffect, useState } from 'react';
import { DashboardLayout } from 'src/layouts/dashboard';
import { getSessionManager } from 'src/services/sessionManager';

import { superAdminNavData } from './nav-config';

function SuperAdminLayout({ children, ...props }) {
  const manager = getSessionManager('SUPER_ADMIN');
  const [ready, setReady] = useState(Boolean(manager.getAuth()?.accessToken));
  useEffect(() => { manager.bootstrap().finally(() => setReady(true)); }, [manager]);
  const auth = manager.getAuth();
  if (!ready) return null;
  if (!auth?.accessToken || !auth.roles?.includes('SUPER_ADMIN')) {
    return <Navigate to="/super-admin/login" replace />;
  }
  return (
    <DashboardLayout {...props} navData={superAdminNavData} hideWorkspaces>
      <div className="super-admin-tables">{children}</div>
    </DashboardLayout>
  );
}

export { SuperAdminLayout };
