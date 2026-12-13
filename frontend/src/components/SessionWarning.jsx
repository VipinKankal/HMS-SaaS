import Box from '@mui/material/Box';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import { useState, useEffect } from 'react';
import Typography from '@mui/material/Typography';

import { useRouter } from '../routes/hooks';
import { resolveHostname } from '../services/hostnameResolver';
import { loginPathForRole, getSessionManager } from '../services/sessionManager';

const IDLE_TIMEOUT_MINUTES = {
  SUPER_ADMIN: 15,
  HOSPITAL_OWNER: 45,
  HOSPITAL_ADMIN: 30,
  HOSPITAL: 30,
};

const ABSOLUTE_TIMEOUT_MINUTES = {
  SUPER_ADMIN: 8 * 60,
  HOSPITAL_OWNER: 12 * 60,
  HOSPITAL_ADMIN: 8 * 60,
  HOSPITAL: 8 * 60,
};

function getRoleFromPath(pathname) {
  const under = (prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`);
  if (under('/super-admin')) return 'SUPER_ADMIN';
  if (under('/hospital-owner')) return 'HOSPITAL_OWNER';
  if (under('/hospital-admin')) return 'HOSPITAL_ADMIN';
  if (under('/hospital') || under('/login')) return 'HOSPITAL';
  return null;
}

function SessionWarning() {
  const router = useRouter();
  const [showWarning, setShowWarning] = useState(false);
  const [warningType, setWarningType] = useState(null);

  useEffect(() => {
    const role = getRoleFromPath(window.location.pathname);
    if (!role) return () => {};

    const manager = getSessionManager(role);
    const idleTimeout = IDLE_TIMEOUT_MINUTES[role];
    const absoluteTimeout = ABSOLUTE_TIMEOUT_MINUTES[role];

    const checkSession = () => {
      const auth = manager.getAuth();
      if (!auth) {
        setShowWarning(false);
        return;
      }

      const now = Date.now();
      const issuedAt = auth.issuedAt || now;
      const absoluteExpiry = (auth.sessionStartedAt || issuedAt) + absoluteTimeout * 60 * 1000;
      const idleExpiry = auth.lastActivityAt
        ? auth.lastActivityAt + idleTimeout * 60 * 1000
        : issuedAt + idleTimeout * 60 * 1000;

      if (now >= idleExpiry) {
        setShowWarning(true);
        setWarningType('expired');
      } else if (now >= idleExpiry - 2 * 60 * 1000) {
        setShowWarning(true);
        setWarningType('idle-warning');
      } else if (now >= absoluteExpiry - 2 * 60 * 1000) {
        setShowWarning(true);
        setWarningType('expiry-warning');
      } else {
        setShowWarning(false);
      }
    };

    checkSession();
    const interval = setInterval(checkSession, 30000);
    return () => clearInterval(interval);
  }, []);

  const handleExtend = () => {
    const role = getRoleFromPath(window.location.pathname);
    if (!role) return;
    const manager = getSessionManager(role);
    manager.recordActivity();
    setShowWarning(false);
  };

  const handleLogout = async () => {
    const role = getRoleFromPath(window.location.pathname);
    if (!role) return;
    const manager = getSessionManager(role);
    await manager.logout();
    const hostType = resolveHostname(window.location.host).type;
    const loginPath = loginPathForRole(role, hostType);
    if (loginPath) {
      if (role === 'SUPER_ADMIN') window.location.assign(loginPath);
      else router.replace(loginPath);
    }
  };

  if (!showWarning) return null;

      const messages = {
        'idle-warning': 'Your session will expire due to inactivity in 2 minutes. Click "Stay Signed In" to continue.',
        'expiry-warning': 'Your session will expire in 2 minutes. Click "Stay Signed In" to extend.',
        expired: 'Your session has expired due to inactivity. Please sign in again.',
      };

  return (
    <Box sx={{ position: 'fixed', bottom: 24, left: 24, right: 24, zIndex: 1500 }}>
      <Alert severity={warningType === 'expired' ? 'error' : 'warning'} action={
        <Stack direction="row" spacing={1}>
          {warningType !== 'expired' && (
            <Button size="small" color="inherit" onClick={handleExtend}>Stay Signed In</Button>
          )}
          <Button size="small" color="inherit" onClick={handleLogout}>Sign Out</Button>
        </Stack>
      }>
        <Typography>{messages[warningType]}</Typography>
      </Alert>
    </Box>
  );
}

export { SessionWarning, IDLE_TIMEOUT_MINUTES, ABSOLUTE_TIMEOUT_MINUTES };
