import './SuperAdminTables.css';

import { Navigate } from 'react-router-dom';

import { DashboardLayout } from 'src/layouts/dashboard';

import { superAdminNavData } from './nav-config';

function SuperAdminLayout({ children, ...props }) {
  let auth = null;
  try {
    auth = JSON.parse(localStorage.getItem('hms-super-admin-auth') || 'null');
  } catch {
    auth = null;
  }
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
