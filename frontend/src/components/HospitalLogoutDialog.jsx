import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Alert, Button, Dialog, Typography, DialogTitle, DialogActions, DialogContent } from '@mui/material';

import { resolveHostname } from '../services/hostnameResolver';
import { loginPathForRole, getSessionManager } from '../services/sessionManager';

export function HospitalLogoutDialog({ role, onCancel }) {
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function confirm() {
    setBusy(true);
    setError('');
    try {
      await getSessionManager(role).logout();
      if (role === 'HOSPITAL_OWNER') sessionStorage.removeItem('hms-onboarding-owner-session:v1');
      const hostType = resolveHostname(window.location.host).type;
      navigate(loginPathForRole(role, hostType) || '/login', { replace: true });
    } catch (failure) {
      setError(failure.message || 'Logout failed. Please retry.');
      setBusy(false);
    }
  }

  return <Dialog open onClose={onCancel} fullWidth maxWidth="xs">
    <DialogTitle>Log out?</DialogTitle>
    <DialogContent>{error ? <Alert severity="error">{error}</Alert> :
      <Typography>Confirm to end your hospital session.</Typography>}</DialogContent>
    <DialogActions>
      <Button onClick={onCancel} disabled={busy}>Cancel</Button>
      <Button color="error" variant="contained" onClick={confirm} disabled={busy}>
        {busy ? 'Logging out...' : 'Confirm Logout'}
      </Button>
    </DialogActions>
  </Dialog>;
}

export function HospitalLogoutControl({ role, startIcon }) {
  const [open, setOpen] = useState(false);
  return <>
    <Button color="error" startIcon={startIcon} onClick={() => setOpen(true)}>Logout</Button>
    {open && <HospitalLogoutDialog role={role} onCancel={() => setOpen(false)} />}
  </>;
}
