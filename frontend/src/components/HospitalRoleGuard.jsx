import Box from '@mui/material/Box';
import { flushSync } from 'react-dom';
import Alert from '@mui/material/Alert';
import Button from '@mui/material/Button';
import { useState, useLayoutEffect } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import CircularProgress from '@mui/material/CircularProgress';

import { resolveHostname } from '../services/hostnameResolver';
import { loginPathForRole, getSessionManager } from '../services/sessionManager';

function suspendCachedPage() {
  document.documentElement.setAttribute('data-hms-auth-suspended', 'true');
}

function resumeCachedPage() {
  document.documentElement.removeAttribute('data-hms-auth-suspended');
}

export function HospitalRoleGuard({ role, children }) {
  const manager = getSessionManager(role);
  const location = useLocation();
  const [status, setStatus] = useState('checking');
  const [retry, setRetry] = useState(0);

  useLayoutEffect(() => {
    let active = true;
    let verificationId = 0;
    const unsubscribe = manager.onAuthChange((auth) => {
      if (auth !== null) return;
      verificationId += 1;
      resumeCachedPage();
      flushSync(() => setStatus('denied'));
    });
    const verify = async (restored = false) => {
      const currentVerification = ++verificationId;
      if (restored) flushSync(() => setStatus('checking'));
      else setStatus('checking');
      try {
        const auth = await manager.verifySession();
        if (!active || currentVerification !== verificationId) return;
        if (auth) {
          flushSync(() => setStatus('verified'));
          resumeCachedPage();
        } else {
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
    window.addEventListener('pageshow', handlePageShow);
    window.addEventListener('pagehide', handlePageHide);
    window.addEventListener('focus', handleResume);
    window.addEventListener('online', handleResume);
    document.addEventListener('visibilitychange', handleResume);
    return () => {
      active = false;
      verificationId += 1;
      window.removeEventListener('pageshow', handlePageShow);
      window.removeEventListener('pagehide', handlePageHide);
      window.removeEventListener('focus', handleResume);
      window.removeEventListener('online', handleResume);
      document.removeEventListener('visibilitychange', handleResume);
      unsubscribe();
    };
  }, [location.key, manager, retry]);

  if (status === 'denied') {
    return <Navigate to={loginPathForRole(role, resolveHostname(window.location.host).type) || '/login'} replace />;
  }
  if (status === 'error') {
    return (
      <Box role="alert" sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', p: 3 }}>
        <Alert severity="error" action={<Button color="inherit" onClick={() => setRetry((value) => value + 1)}>Retry</Button>}>
          Unable to verify your session. Protected content remains unavailable.
        </Alert>
      </Box>
    );
  }
  if (status !== 'verified') {
    return <Box role="status" aria-label="Verifying session" sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}>
      <CircularProgress />
    </Box>;
  }
  return children;
}
