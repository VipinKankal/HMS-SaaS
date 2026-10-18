import { useNavigate } from 'react-router-dom';
import { useSession } from '../hooks/useSession';
import { StoreProvider } from '../../.super-admin-source/frontend/src/context/DemoStore';
import Layout from '../../.super-admin-source/frontend/src/layouts/SuperAdminLayout';
import '../../.super-admin-source/frontend/src/index.css';

/** The supplied Super Admin presentation is isolated from all other role modules. */
export function ZipSuperAdminLayout() {
  const { accessToken, logout } = useSession();
  const navigate = useNavigate();
  if (!accessToken) return null;
  return <StoreProvider><Layout onPlatformLogout={() => { logout(); navigate('/login', { replace: true }); }} /></StoreProvider>;
}
