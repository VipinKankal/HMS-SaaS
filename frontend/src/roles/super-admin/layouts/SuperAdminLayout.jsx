import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { CheckCircle2, LogOut, X } from 'lucide-react';
import { Btn, Modal } from '../components/ui';
import { useStore } from '../context/DemoStore';
import DashboardRouter from '../routes/DashboardRouter';
import Sidebar from './Sidebar';
import Header from './Header';
import { useNotificationCenter } from '../../../shared/notifications/useNotifications';

export default function Layout({ onPlatformLogout }) {
  const { signedIn, profile, logout, toast, setToast } = useStore();
  const { count: unread } = useNotificationCenter();
  const navigate = useNavigate(); const location = useLocation();
  const current = location.pathname.split('/')[2] || 'overview';
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [logoutOpen, setLogoutOpen] = useState(false);
  if (!signedIn) return <Navigate to="/login" replace/>;
  const go = (slug) => { navigate(`/super-admin/${slug}`); setMobileOpen(false); setProfileOpen(false); };
  const confirmLogout = () => { logout(); setLogoutOpen(false); if (onPlatformLogout) onPlatformLogout(); else navigate('/login', { replace: true }); };
  return <div className="app-shell">
    <Sidebar collapsed={collapsed} mobileOpen={mobileOpen} setCollapsed={setCollapsed} setMobileOpen={setMobileOpen} current={current} go={go} unread={unread} setLogoutOpen={setLogoutOpen}/>
    <div className="app-main"><Header current={current} profile={profile || { name: 'Loading', email: '' }} profileOpen={profileOpen} setProfileOpen={setProfileOpen} go={go} setLogoutOpen={setLogoutOpen} setMobileOpen={setMobileOpen}/><main className="main-content"><DashboardRouter current={current} go={go}/><div className="footer">© 2026 HMS SaaS · SUPER_ADMIN Command Center <span>Connected to HMS SaaS API</span></div></main></div>
    {toast && <div className="toast" role="status"><CheckCircle2 size={19}/><span>{toast}</span><button aria-label="Dismiss notification" onClick={() => setToast('')}><X size={16}/></button></div>}
    {logoutOpen && <Modal title="Confirm Logout" danger onClose={() => setLogoutOpen(false)} footer={<><Btn variant="outline" onClick={() => setLogoutOpen(false)}>Cancel</Btn><Btn variant="danger" onClick={confirmLogout}><LogOut size={17}/> Yes, Logout</Btn></>}><p>Are you sure you want to sign out of the SUPER_ADMIN Command Center?</p></Modal>}
  </div>;
}

