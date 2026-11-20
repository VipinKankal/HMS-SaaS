import Box from '@mui/material/Box';
import Alert from '@mui/material/Alert';
import { useState, useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import Typography from '@mui/material/Typography';
import CircularProgress from '@mui/material/CircularProgress';

import { resolveHostname, isPathAllowedForHost } from '../services/hostnameResolver';

function UnsupportedHost({ routeMismatch = false }) {
  return (
    <Box role="alert" sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', p: 3 }}>
      <Box sx={{ width: '100%', maxWidth: 520 }}>
        <Alert severity="error">
          <Typography variant="h6">{routeMismatch ? 'This page is not available on this HMS URL.' : 'This HMS URL is not supported.'}</Typography>
          <Typography sx={{ mt: 1 }}>
            {routeMismatch
              ? 'Open the correct HMS portal for this page.'
              : 'Use your platform URL or an active hospital URL.'}
          </Typography>
        </Alert>
      </Box>
    </Box>
  );
}

export function HostnameAwareApp({ children, host = window.location.host }) {
  const { pathname } = useLocation();
  const resolution = resolveHostname(host);
  // E2E exercises platform and tenant demo routes from one local origin. Keep
  // this exception limited to Vite's test mode; production host isolation stays
  // enforced by the normal resolver and tenant-context check below.
  const testMode = import.meta.env.VITE_E2E_MODE === 'true';
  const routeAllowed = testMode || isPathAllowedForHost(resolution.type, pathname);
  const [tenantStatus, setTenantStatus] = useState({ host: null, checking: false, valid: false });

  useEffect(() => {
    if (testMode || resolution.type !== 'TENANT' || !routeAllowed) return undefined;
    let active = true;
    setTenantStatus({ host: resolution.hostname, checking: true, valid: false });
    fetch('/api/v1/auth/tenant-context')
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        return response.ok && body.success === true && body.data?.tenantHost === true && body.data?.valid === true;
      })
      .then((valid) => {
        if (active) setTenantStatus({ host: resolution.hostname, checking: false, valid });
      })
      .catch(() => {
        if (active) setTenantStatus({ host: resolution.hostname, checking: false, valid: false });
      });
    return () => { active = false; };
  }, [resolution.hostname, resolution.type, routeAllowed, testMode]);

  if (!testMode && resolution.type !== 'PLATFORM' && resolution.type !== 'TENANT') return <UnsupportedHost />;
  if (!routeAllowed) return <UnsupportedHost routeMismatch />;
  if (!testMode && resolution.type === 'TENANT') {
    if (tenantStatus.host !== resolution.hostname || tenantStatus.checking) {
      return <Box role="status" sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}><CircularProgress /></Box>;
    }
    if (!tenantStatus.valid) return <UnsupportedHost />;
  }
  return children;
}
