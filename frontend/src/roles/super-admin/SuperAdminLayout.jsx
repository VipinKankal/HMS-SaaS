import './SuperAdminTables.css';

import Box from '@mui/material/Box';
import { flushSync } from 'react-dom';
import Alert from '@mui/material/Alert';
import Button from '@mui/material/Button';
import { Navigate } from 'react-router-dom';
import { useState, useLayoutEffect } from 'react';
import CircularProgress from '@mui/material/CircularProgress';

import { superAdminNavData } from './nav-config';
import { DashboardLayout } from '../../layouts/dashboard';
import { getSessionManager } from '../../services/sessionManager';
import { IDLE_TIMEOUT_MINUTES, ABSOLUTE_TIMEOUT_MINUTES } from '../../components/SessionWarning';

function suspendCachedPage() {
  document.documentElement.setAttribute('data-hms-auth-suspended', 'true');
}

function resumeCachedPage() {
  document.documentElement.removeAttribute('data-hms-auth-suspended');
}

function SuperAdminLayout({ children, ...props }) {
  const manager = getSessionManager('SUPER_ADMIN');
  const [status, setStatus] = useState('checking');
  const [retry, setRetry] = useState(0);

  useLayoutEffect(() => {
    let active = true;
    let verificationId = 0;
    let expiryLogoutStarted = false;
    const expireSession = () => {
      if (expiryLogoutStarted) return;
      expiryLogoutStarted = true;
      verificationId += 1;
      flushSync(() => setStatus('expiring'));
      const pendingLogout = manager.logout();
      manager.clearLocalSession();
      pendingLogout.then(
        () => {
          if (active) setStatus('denied');
        },
        () => {
          if (active) setStatus('logout-error');
        },
      );
    };
    const checkExpiry = () => {
      const auth = manager.getAuth();
      if (!auth?.accessToken || !auth.roles?.includes('SUPER_ADMIN')) return;
      const issuedAt = Number(auth.issuedAt);
      if (!Number.isFinite(issuedAt)) return;
      const sessionStartedAt = Number(auth.sessionStartedAt) || issuedAt;
      const lastActivityAt = Number(auth.lastActivityAt) || issuedAt;
      const now = Date.now();
      const idleExpired = now >= lastActivityAt + IDLE_TIMEOUT_MINUTES.SUPER_ADMIN * 60 * 1000;
      const absoluteExpired = now >= sessionStartedAt
        + ABSOLUTE_TIMEOUT_MINUTES.SUPER_ADMIN * 60 * 1000;
      if (idleExpired || absoluteExpired) expireSession();
    };
    const unsubscribe = manager.onAuthChange((auth) => {
      if (auth !== null) return;
      if (expiryLogoutStarted) return;
      verificationId += 1;
      resumeCachedPage();
      flushSync(() => setStatus('denied'));
    });
    const verify = async (restored = false) => {
      if (expiryLogoutStarted) return;
      const currentVerification = ++verificationId;
      if (restored) flushSync(() => setStatus('checking'));
      else setStatus('checking');
      try {
        const auth = await manager.verifySession();
        if (!active || currentVerification !== verificationId) return;
        if (auth?.roles?.includes('SUPER_ADMIN')) {
          flushSync(() => setStatus('verified'));
          resumeCachedPage();
        } else {
          resumeCachedPage();
          setStatus('denied');
        }
      } catch {
        if (!active || currentVerification !== verificationId) return;
        flushSync(() => setStatus('error'));
        resumeCachedPage();
      }
    };
    const handlePageShow = (event) => {
      if (event.persisted) {
        suspendCachedPage();
        void verify(true);
      }
    };
    const handlePageHide = (event) => {
      if (event.persisted) suspendCachedPage();
    };
    const handleResume = () => {
      if (document.visibilityState === 'hidden') return;
      suspendCachedPage();
      void verify(true);
    };

    void verify();
    const expiryTimer = setInterval(checkExpiry, 1000);
    window.addEventListener('pageshow', handlePageShow);
    window.addEventListener('pagehide', handlePageHide);
    window.addEventListener('focus', handleResume);
    window.addEventListener('online', handleResume);
    document.addEventListener('visibilitychange', handleResume);
    return () => {
      active = false;
      verificationId += 1;
      clearInterval(expiryTimer);
      window.removeEventListener('pageshow', handlePageShow);
      window.removeEventListener('pagehide', handlePageHide);
      window.removeEventListener('focus', handleResume);
      window.removeEventListener('online', handleResume);
      document.removeEventListener('visibilitychange', handleResume);
      unsubscribe();
    };
  }, [manager, retry]);

  if (status === 'denied') return <Navigate to="/super-admin/login" replace />;
  if (status === 'expiring') {
    return <Box role="status" aria-label="Signing out">Session expired. Ending your session…</Box>;
  }
  if (status === 'error' || status === 'logout-error') {
    const logoutError = status === 'logout-error';
    return (
      <Box role="alert" sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', p: 3 }}>
        <Alert severity="error" action={
          <Button color="inherit" onClick={() => {
            if (logoutError) {
              manager.logout().then(
                () => setStatus('denied'),
                () => setStatus('logout-error'),
              );
            } else setRetry((value) => value + 1);
          }}>{logoutError ? 'Retry sign out' : 'Retry'}</Button>
        }>
          {logoutError
            ? 'Your session expired. Server logout could not be confirmed; protected content remains unavailable.'
            : 'Unable to verify your session. Protected content remains unavailable.'}
        </Alert>
      </Box>
    );
  }
  if (status !== 'verified') {
    return <Box role="status" aria-label="Verifying session" sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}>
      <CircularProgress />
    </Box>;
  }
  return (
    <DashboardLayout {...props} navData={superAdminNavData} hideWorkspaces>
      <div className="super-admin-tables">{children}</div>
    </DashboardLayout>
  );
}

export { SuperAdminLayout };
