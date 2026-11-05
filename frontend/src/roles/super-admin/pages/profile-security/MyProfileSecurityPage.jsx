import './MyProfileSecurityPage.css';

import { useEffect, useState } from 'react';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Drawer from '@mui/material/Drawer';
import Button from '@mui/material/Button';
import Divider from '@mui/material/Divider';
import TextField from '@mui/material/TextField';
import IconButton from '@mui/material/IconButton';
import Typography from '@mui/material/Typography';
import MenuItem from '@mui/material/MenuItem';
import Select from '@mui/material/Select';
import Table from '@mui/material/Table';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import TableRow from '@mui/material/TableRow';
import Dialog from '@mui/material/Dialog';
import DialogTitle from '@mui/material/DialogTitle';
import DialogContent from '@mui/material/DialogContent';
import DialogActions from '@mui/material/DialogActions';

import { DashboardContent } from 'src/layouts/dashboard';

import { Iconify } from 'src/components/iconify';
import { apiFetch } from 'src/services/apiClient';

function MyProfileSecurityPage() {
  const [drawer, setDrawer] = useState('');
  const [sessions, setSessions] = useState([]);
  const [sessionError, setSessionError] = useState('');
  const [loginHistory, setLoginHistory] = useState([]);
  const [sessionBusy, setSessionBusy] = useState(false);
  const [clearDialog, setClearDialog] = useState(false);
  const [groupedHistory, setGroupedHistory] = useState(true);
  const auth = JSON.parse(localStorage.getItem('hms-super-admin-auth') || 'null');
  const profile = auth?.user;
  const name = `${profile?.firstName || ''} ${profile?.lastName || ''}`.trim() || profile?.email || 'Super Admin';
  const unavailable =
    'This feature requires an authenticated backend API contract and is unavailable in the current frontend.';
  useEffect(() => {
    let active = true;
    apiFetch('/api/v1/auth/sessions')
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok || !body.success) throw new Error(body.message || 'Unable to load sessions');
        if (active) {
          const sessionId = jwtClaim(auth?.accessToken, 'sessionId');
          setSessions((body.data || []).map((session) => ({
            ...session,
            current: Boolean(session.current || (sessionId && session.id === sessionId)),
          })));
        }
      })
      .catch((error) => { if (active) setSessionError(error.message || 'Unable to load sessions'); });
    loadHistory(0, '', true);
    return () => { active = false; };
  }, []);
  async function loadHistory(page = 0, status = '', grouped = groupedHistory) {
    setGroupedHistory(grouped);
    const query = new URLSearchParams({ page, size: 20, grouped });
    if (status) query.set('status', status);
    try {
      const response = await apiFetch(`/api/v1/auth/login-history?${query}`);
      const body = await response.json();
      if (!response.ok || !body.success) throw new Error(body.message || 'Unable to load login history');
      setLoginHistory(body.data || { content: [], totalElements: 0, number: 0 });
    } catch (error) {
      setLoginHistory({ content: [], totalElements: 0, number: 0, error: error.message || 'Unable to load login history' });
    }
  }
  const revokeSession = async (sessionId) => {
    const session = sessions.find((item) => item.id === sessionId);
    if (!session || !window.confirm(`${session.current ? 'Sign out this device' : 'Revoke this session'}?`)) return;
    setSessionBusy(true);
    try {
      const response = await apiFetch(`/api/v1/auth/sessions/${sessionId}`, { method: 'DELETE' });
      if (!response.ok) return;
      setSessions((current) => current.filter((item) => item.id !== sessionId));
      if (session.current) {
        localStorage.removeItem('hms-super-admin-auth');
        window.location.assign('/super-admin/login');
      }
    } finally { setSessionBusy(false); }
  };
  const logoutAllSessions = async (othersOnly) => {
    if (!window.confirm(othersOnly ? 'Sign out all other devices?' : 'Sign out every active session?')) return;
    setSessionBusy(true);
    try {
      if (othersOnly) {
        const otherSessions = sessions.filter((session) => !session.current);
        await Promise.all(otherSessions.map((session) => apiFetch(`/api/v1/auth/sessions/${session.id}`, { method: 'DELETE' })));
        setSessions((current) => current.filter((session) => session.current));
      } else {
        const response = await apiFetch('/api/v1/auth/logout-all', { method: 'POST' });
        if (response.ok) {
          localStorage.removeItem('hms-super-admin-auth');
          window.location.assign('/super-admin/login');
        }
      }
    } finally { setSessionBusy(false); }
  };
  return (
    <DashboardContent>
      <Box className="profile-header">
        <Box>
          <Typography variant="h4">My Profile & Security</Typography>
          <Typography color="text.secondary">
            Manage your personal account and sign-in security
          </Typography>
        </Box>
      <Chip label="Authenticated" color="success" />
      </Box>
      <Card className="profile-overview">
        <Box className="profile-avatar">
          <Iconify icon="solar:shield-user-bold" width={30} />
        </Box>
        <Box sx={{ flexGrow: 1 }}>
          <Typography variant="h5">{name}</Typography>
          <Typography className="profile-hero-note">
            {profile?.email || 'SUPER_ADMIN'}
          </Typography>
          <Chip size="small" label="SUPER_ADMIN" />
        </Box>
        <Button variant="contained" color="inherit" onClick={() => setDrawer('profile')}>
          Edit Profile
        </Button>
      </Card>
      <Box className="security-summary">
        <Summary
          icon="solar:lock-password-bold"
          title="Password"
          status="Status unavailable"
          action="Change Password"
          onClick={() => setDrawer('password')}
        />
        <Summary
          icon="solar:shield-keyhole-bold"
          title="Two-Factor Authentication"
          status="Not configured"
        />
        <Summary icon="solar:devices-bold" title="Active Sessions" status={`${sessions.length} active`} />
      </Box>
      <Box className="profile-content-grid">
        <Section
          title="Personal Information"
          text="Name, email, phone and profile photo are shown only from the authenticated profile API."
          action="Edit Profile"
          onClick={() => setDrawer('profile')}
        />
        <Card className="profile-section security-center">
          <Typography variant="h6">Security Center</Typography>
          <SecurityRow
            title="Password & Authentication"
            text="Password status requires backend support."
            action="Change Password"
            onClick={() => setDrawer('password')}
          />
          <SecurityRow title="Two-Factor Authentication" text="Not configured for this platform." />
          <SecurityRow title="Active Sessions" text={`${sessions.length} active session${sessions.length === 1 ? '' : 's'}.`} />
        </Card>
      </Box>
      <Card className="profile-section security-activity">
        <Typography variant="h6">Active Sessions</Typography>
        <Box sx={{ display: 'flex', gap: 1, flexWrap: 'wrap' }}>
          <Button size="small" variant="outlined" disabled={sessionBusy} onClick={() => logoutAllSessions(true)}>
            Logout All Other Sessions
          </Button>
          <Button size="small" color="error" variant="outlined" disabled={sessionBusy} onClick={() => logoutAllSessions(false)}>
            Logout All Sessions
          </Button>
        </Box>
        {sessionError && <Typography color="error">{sessionError}</Typography>}
        {!sessionError && sessions.length === 0 && <Typography color="text.secondary">No active sessions found.</Typography>}
        {sessions.map((session) => (
          <SecurityRow
            key={session.id}
            title={`${session.current ? `${name} · ` : ''}${session.userAgent || 'Browser session'}`}
            badge={session.current ? 'Current session' : ''}
            text={`${formatIp(session.ipAddress)} · Last used ${session.lastUsedAt ? new Date(session.lastUsedAt).toLocaleString() : 'unknown'}`}
            action={session.current ? 'Logout' : 'Revoke'}
            onClick={() => revokeSession(session.id)}
          />
        ))}
      </Card>
      <LoginHistoryPanel history={loginHistory} grouped={groupedHistory} onFilter={(status) => loadHistory(0, status)} onPage={(page) => loadHistory(page)} onViewAll={() => loadHistory(0, '', false)} onClear={() => setClearDialog(true)} />
      <Dialog open={clearDialog} onClose={() => setClearDialog(false)}>
        <DialogTitle>Clear Login History?</DialogTitle>
        <DialogContent>This hides your current login history from this page. Original security audit records are preserved.</DialogContent>
        <DialogActions><Button onClick={() => setClearDialog(false)}>Cancel</Button><Button color="error" variant="contained" onClick={async () => { const response = await apiFetch('/api/v1/auth/login-history/clear', { method: 'POST' }); if (response.ok) { setClearDialog(false); loadHistory(0); } }}>Clear History</Button></DialogActions>
      </Dialog>
      <Drawer
        anchor="right"
        open={!!drawer}
        onClose={() => setDrawer('')}
        slotProps={{ paper: { className: 'profile-drawer' } }}
      >
        <Box className="profile-drawer-head">
          <Typography variant="h6">
            {drawer === 'profile' ? 'Edit Profile' : 'Change Password'}
          </Typography>
          <IconButton onClick={() => setDrawer('')}>
            <Iconify icon="mingcute:close-line" />
          </IconButton>
        </Box>
        <Divider />
        <Box className="profile-drawer-body">
          {drawer === 'profile' ? (
            <>
              <TextField disabled label="Full name" value={name} />
              <TextField disabled label="Email" value={profile?.email || ''} />
              <TextField disabled label="Phone number" value="Not available" />
            </>
          ) : (
            <>
              <TextField disabled type="password" label="Current Password" />
              <TextField disabled type="password" label="New Password" />
              <TextField disabled type="password" label="Confirm New Password" />
            </>
          )}
          <Typography color="text.secondary">{unavailable}</Typography>
          <Button variant="outlined" onClick={() => setDrawer('')}>
            Close
          </Button>
        </Box>
      </Drawer>
    </DashboardContent>
  );
}
function jwtClaim(token, claim) {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return payload[claim] || null;
  } catch { return null; }
}
function LoginHistoryPanel({ history, grouped, onFilter, onPage, onViewAll, onClear }) {
  const rows = history?.content || [];
  const [expanded, setExpanded] = useState(null);
  return <Card className="profile-section security-activity">
    <Box sx={{ display: 'flex', justifyContent: 'space-between', gap: 2, flexWrap: 'wrap' }}>
      <Box><Typography variant="h6">Login History</Typography><Typography color="text.secondary">Review recent sign-in and security activity associated with your account.</Typography></Box><Box sx={{ display: 'flex', gap: 1 }}><Button variant="outlined" onClick={onViewAll}>{grouped ? 'View All' : 'Summary'}</Button><Button color="error" variant="outlined" onClick={onClear}>Clear History</Button></Box>
      <Select size="small" defaultValue="" aria-label="Login history status filter" onChange={(event) => onFilter(event.target.value)}>
        <MenuItem value="">All statuses</MenuItem><MenuItem value="SUCCESS">Success</MenuItem><MenuItem value="FAILURE">Failed</MenuItem>
      </Select>
    </Box>
    {history?.error && <Typography color="error">{typeof history.error === 'string' ? history.error : 'Unable to load login history. Refresh to retry.'}</Typography>}
    {!history?.error && rows.length === 0 && <Typography color="text.secondary">No login history available.</Typography>}
    {rows.length > 0 && <Table size="small" aria-label="Login history"><TableHead><TableRow>{grouped ? <><TableCell>User / Event</TableCell><TableCell>Count</TableCell><TableCell>Last Attempt</TableCell><TableCell>Status</TableCell></> : <><TableCell>Date &amp; time</TableCell><TableCell>Event</TableCell><TableCell>IP address</TableCell><TableCell>Status</TableCell></>}</TableRow></TableHead><TableBody>{rows.map((entry, index) => grouped ? <><TableRow key={`${entry.eventType}-${entry.status}-${index}`} hover onClick={() => setExpanded(expanded === index ? null : index)} sx={{ cursor: 'pointer' }}><TableCell>{entry.user || 'Current SUPER_ADMIN'} · {entry.event || 'Unknown event'}</TableCell><TableCell>{entry.eventType === 'SESSION_REVOKE' ? `${entry.totalAttempts || 0} Events` : `${entry.totalAttempts || 0} Attempts`}</TableCell><TableCell>{entry.lastAttempt ? new Date(entry.lastAttempt).toLocaleString() : 'Unavailable'}</TableCell><TableCell><Chip size="small" label={entry.status === 'SUCCESS' ? 'Success' : entry.status === 'FAILURE' ? 'Failed' : 'Unknown'} color={entry.status === 'SUCCESS' ? 'success' : entry.status === 'FAILURE' ? 'error' : 'default'} /></TableCell></TableRow>{expanded === index && (entry.events || []).map((event) => <TableRow key={event.id}><TableCell colSpan={4} sx={{ pl: 6 }}>{event.createdAt ? new Date(event.createdAt).toLocaleString() : 'Unavailable'} · {event.eventType || 'Unknown event'} · {event.outcome === 'SUCCESS' ? 'Success' : event.outcome === 'FAILURE' ? 'Failed' : 'Unknown'}</TableCell></TableRow>)}</> : <TableRow key={entry.id}><TableCell>{new Date(entry.createdAt).toLocaleString()}</TableCell><TableCell>{entry.eventType || 'Unknown event'}</TableCell><TableCell>{formatIp(entry.ipAddress)}</TableCell><TableCell><Chip size="small" label={entry.outcome === 'SUCCESS' ? 'Success' : 'Failed'} color={entry.outcome === 'SUCCESS' ? 'success' : 'error'} /></TableCell></TableRow>)}</TableBody></Table>}
    {!!history && history.totalPages > 1 && <Box sx={{ display: 'flex', justifyContent: 'flex-end', gap: 1, mt: 2 }}><Button disabled={history.number < 1} onClick={() => onPage(history.number - 1)}>Previous</Button><Button disabled={history.number + 1 >= history.totalPages} onClick={() => onPage(history.number + 1)}>Next</Button></Box>}
  </Card>;
}
function formatIp(ip) { if (!ip) return 'IP unavailable'; if (ip === '0:0:0:0:0:0:0:1' || ip === '::1') return '::1 (Localhost)'; if (ip === '127.0.0.1') return '127.0.0.1 (Localhost)'; return ip; }
function Section({ title, text, action, onClick }) {
  return (
    <Card className="profile-section">
      <Typography variant="h6">{title}</Typography>
      <Typography color="text.secondary">{text}</Typography>
      {action && (
        <Button size="small" onClick={onClick}>
          {action}
        </Button>
      )}
    </Card>
  );
}
function Summary({ icon, title, status, action, onClick }) {
  return (
    <Card className="security-summary-card">
      <Iconify icon={icon} width={24} />
      <Box sx={{ flexGrow: 1 }}>
        <Typography variant="subtitle2">{title}</Typography>
        <Typography variant="caption" color="text.secondary">
          {status}
        </Typography>
      </Box>
      {action && (
        <Button size="small" onClick={onClick}>
          {action}
        </Button>
      )}
    </Card>
  );
}
function SecurityRow({ title, text, action, onClick, badge }) {
  return (
    <Box className="security-row">
      <Box>
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, flexWrap: 'wrap' }}>
          {badge && <Chip size="small" color="success" label={badge} />}
          <Typography variant="subtitle2">{title}</Typography>
        </Box>
        <Typography variant="body2" color="text.secondary">
          {text}
        </Typography>
      </Box>
      {action && (
        <Button size="small" onClick={onClick}>
          {action}
        </Button>
      )}
    </Box>
  );
}
export { MyProfileSecurityPage };
