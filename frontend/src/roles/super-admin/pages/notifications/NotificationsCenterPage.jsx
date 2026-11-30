import './NotificationsCenterPage.css';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Drawer from '@mui/material/Drawer';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import Divider from '@mui/material/Divider';
import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import IconButton from '@mui/material/IconButton';
import Typography from '@mui/material/Typography';
import DialogTitle from '@mui/material/DialogTitle';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';

import { Iconify } from '../../../../components/iconify';
import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';
<<<<<<< HEAD
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';
=======
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
import { usePageSearch } from '../../../../components/search/PageSearchContext';

function NotificationsCenterPage() {
  const navigate = useNavigate();
  const [all, setAll] = useState([]);
  const [filter, setFilter] = useState('all');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadError('');
    apiFetch(`/api/v1/notifications?page=${page}&size=20&unreadOnly=${filter === 'unread'}`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Unable to load notifications.');
        const rows = body.data?.content || [];
        if (active) {
          setAll(rows.map((item) => ({
          ...item,
          message: item.body || '',
          createdAt: item.createdAt || item.scheduledAt,
          source: item.eventType || 'Platform',
          priority: item.status === 'FAILED' ? 'Critical' : 'Normal',
          read: Boolean(item.readAt),
          route: '/super-admin/notifications',
        })));
          setTotalPages(body.data?.totalPages || 0);
        }
      })
      .catch((error) => { if (active) { setAll([]); setTotalPages(0); setLoadError(error.message || 'Unable to load notifications.'); } })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [filter, page, reloadKey]);
  const { query } = usePageSearch();
  const [selected, setSelected] = useState(null);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [clearOpen, setClearOpen] = useState(false);
  const visibleAll = all;
  const rows = visibleAll.filter((item) => {
    const text = `${item.title} ${item.message} ${item.source}`.toLowerCase();
    return (
      text.includes(query.toLowerCase()) &&
      (filter === 'all' || (filter === 'unread' ? !item.read : item.read))
    );
  });
  const critical = visibleAll.filter((item) => item.priority === 'Critical').length;
  const clearAll = async () => {
    const response = await apiFetch('/api/v1/notifications/clear-all', { method: 'POST' });
    if (response.ok) { setClearOpen(false); setReloadKey((value) => value + 1); }
  };
  const markRead = async (item) => {
    if (item.read) return;
    const response = await apiFetch(`/api/v1/notifications/${item.id}/read`, { method: 'POST' });
    if (response.ok) {
      setAll((items) => items.map((current) => (current.id === item.id ? { ...current, read: true } : current)));
      setSelected((current) => (current?.id === item.id ? { ...current, read: true } : current));
    }
  };
  const markAllRead = async () => {
    const response = await apiFetch('/api/v1/notifications/read-all', { method: 'POST' });
    if (response.ok) setReloadKey((value) => value + 1);
  };
  return (
    <DashboardContent>
      <Box className="notifications-heading">
        <Box>
          <Typography variant="h4">Notifications</Typography>
          <Typography color="text.secondary">
            Manage platform alerts and activity updates
          </Typography>
        </Box>
        <Button
          variant="outlined"
          onClick={() => setSettingsOpen(true)}
          startIcon={<Iconify icon="solar:settings-bold" />}
        >
          Settings
        </Button>
      </Box>
      <Box className="notifications-kpis">
        <Card>
          <Typography color="text.secondary">Total Notifications</Typography>
          <Typography variant="h4">{visibleAll.length}</Typography>
        </Card>
        <Card>
          <Typography color="text.secondary">Unread Notifications</Typography>
          <Typography variant="h4">{visibleAll.filter((item) => !item.read).length}</Typography>
        </Card>
        <Card>
          <Typography color="text.secondary">Critical Alerts</Typography>
          <Typography variant="h4">{critical}</Typography>
        </Card>
      </Box>
      <Card>
        <Box className="notifications-toolbar">
          <Box className="notification-filter-buttons">
            <PopupFilterMenu
              ariaLabel="Filter notifications"
              label="Notifications"
              onChange={(nextFilter) => {
                setFilter(nextFilter);
                setPage(0);
              }}
              options={[
                { value: 'all', label: 'All' },
                { value: 'unread', label: 'Unread' },
              ]}
              value={filter}
            />
            <Button onClick={markAllRead}>Mark All Read</Button>
            <Button color="error" onClick={() => setClearOpen(true)}>
              Clear All
            </Button>
          </Box>
        </Box>
        <Divider />
        {loading ? <Box className="notification-empty"><Typography>Loading notifications...</Typography></Box> : loadError ? (
          <Box className="notification-empty"><Typography color="error">{loadError}</Typography><Button onClick={() => setReloadKey((value) => value + 1)}>Retry</Button></Box>
        ) : rows.length ? (
          <Box>
            {rows.map((item) => (
              <Box
                key={item.id}
                className={`notification-row ${!item.read ? 'is-unread' : ''}`}
                role="button"
                tabIndex={0}
                onClick={() => { setSelected(item); markRead(item); }}
                onKeyDown={(event) => event.key === 'Enter' && setSelected(item)}
              >
                <Iconify icon="solar:bell-bing-bold-duotone" width={24} />
                <Box sx={{ flexGrow: 1 }}>
                  <Typography variant="subtitle2">{item.title}</Typography>
                  <Typography variant="body2" color="text.secondary">
                    {item.message}
                  </Typography>
                  <Typography variant="caption" color="text.disabled">
                    {item.source} · {new Date(item.createdAt).toLocaleString()}
                  </Typography>
                </Box>
                {!item.read && <Chip label="Unread" size="small" color="primary" />}
              </Box>
            ))}
          </Box>
        ) : (
          <Box className="notification-empty">
            <Iconify icon="solar:bell-off-bold-duotone" width={48} />
            <Typography>No notifications match this view.</Typography>
          </Box>
        )}
        {!loading && !loadError && totalPages > 1 && <Box sx={{ display: 'flex', justifyContent: 'flex-end', gap: 1, p: 2 }}>
          <Button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Previous</Button>
          <Typography sx={{ alignSelf: 'center' }}>Page {page + 1} of {totalPages}</Typography>
          <Button disabled={page + 1 >= totalPages} onClick={() => setPage((value) => value + 1)}>Next</Button>
        </Box>}
      </Card>
      <Drawer
        anchor="right"
        open={!!selected}
        onClose={() => setSelected(null)}
        slotProps={{ paper: { sx: { width: { xs: '100%', sm: 480 }, p: 3 } } }}
      >
        {selected && (
          <>
            <Box className="drawer-title">
              <Typography variant="h6">Notification Details</Typography>
              <IconButton onClick={() => setSelected(null)}>
                <Iconify icon="mingcute:close-line" />
              </IconButton>
            </Box>
            <Typography variant="h5">{selected.title}</Typography>
            <Typography sx={{ my: 2 }}>{selected.message}</Typography>
            <Divider sx={{ mb: 2 }} />
            <Typography variant="body2">Category: {selected.source}</Typography>
            <Typography variant="body2">Priority: {selected.priority}</Typography>
            <Typography variant="body2">
              Timestamp: {new Date(selected.createdAt).toLocaleString()}
            </Typography>
            <Typography variant="body2">
              Read status: {selected.read ? 'Read' : 'Unread'}
            </Typography>
            <Button sx={{ mt: 3 }} variant="contained" onClick={() => navigate(selected.route)}>
              View Related Record
            </Button>
          </>
        )}
      </Drawer>
      <Drawer
        anchor="right"
        open={settingsOpen}
        onClose={() => setSettingsOpen(false)}
        slotProps={{ paper: { sx: { width: { xs: '100%', sm: 440 }, p: 3 } } }}
      >
        <Box className="drawer-title">
          <Typography variant="h6">Notification Settings</Typography>
          <IconButton onClick={() => setSettingsOpen(false)}>
            <Iconify icon="mingcute:close-line" />
          </IconButton>
        </Box>
        <Typography color="text.secondary">
          Notification preference APIs are not available in the current frontend/backend contract.
          Settings remain read-only until a supported preference endpoint is provided.
        </Typography>
        <Divider sx={{ my: 2 }} />
        {[
          'Branch Requests & Site Visits',
          'Subscription Alerts',
          'System Health',
          'Security & Compliance',
        ].map((name) => (
          <Box key={name} className="settings-row">
            <Typography>{name}</Typography>
            <Chip label="Backend unavailable" size="small" />
          </Box>
        ))}
      </Drawer>
      <Dialog open={clearOpen} onClose={() => setClearOpen(false)}>
        <DialogTitle>Clear all notifications?</DialogTitle>
        <DialogContent>
          <Typography>
            This hides the current inbox items in this browser. It does not delete business records
            or audit events.
          </Typography>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setClearOpen(false)}>Cancel</Button>
          <Button color="error" variant="contained" onClick={clearAll}>
            Confirm Clear All
          </Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}
export { NotificationsCenterPage };
