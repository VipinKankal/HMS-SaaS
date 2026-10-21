import { useNavigate } from 'react-router-dom';
import { useSession } from '../../shared/hooks/useSession';
import { StoreProvider } from './context/DemoStore';
import Layout from './layouts/SuperAdminLayout';
import './styles/index.css';

/** The supplied Super Admin presentation is isolated from all other role modules. */
export function SuperAdminFeature() {
  const { accessToken, logout } = useSession();
  const navigate = useNavigate();
  if (!accessToken) return null;
  return <StoreProvider><Layout onPlatformLogout={() => { logout(); navigate('/login', { replace: true }); }} /></StoreProvider>;
}
