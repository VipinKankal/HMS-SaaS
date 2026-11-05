import { useState } from 'react';
import { Bell, Search } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';

import {
  Box,
  List,
  Alert,
  Badge,
  Avatar,
  Button,
  Dialog,
  Divider,
  Popover,
  Tooltip,
  TextField,
  IconButton,
  Typography,
  DialogTitle,
  ListItemText,
  ListSubheader,
  DialogContent,
  ListItemButton,
} from '@mui/material';

import { useOnboardingNotifications } from 'src/roles/super-admin/services/useOnboardingNotifications';

import { Iconify } from 'src/components/iconify';

import { hospitalOwnerNavData } from '../../nav-config';
import { useOwnerWorkspace } from '../../hooks/useOwnerWorkspace';
import { updateDemoNotifications } from '../../services/ownerWorkspaceService';
import { ownerDemoContext, ownerErrorMessage } from '../../services/ownerPortalClient';

export function OwnerNotificationsBell() {
  const onboarding = useOnboardingNotifications('HOSPITAL_OWNER');
  const query = useOwnerWorkspace(undefined, !onboarding.context);
  const [anchor, setAnchor] = useState(null);
  const [error, setError] = useState('');
  const records = onboarding.context ? onboarding.records : (query.data?.notifications || []).filter((row) => !row.cleared);
  const unread = records.filter((row) => !row.read).length;
  const newRecords = records.filter((row) => !row.read);
  const earlierRecords = records.filter((row) => row.read);
  const read = () => {
    try {
      if (onboarding.context) onboarding.update('read-all');
      else updateDemoNotifications(ownerDemoContext, 'read-all');
      setError('');
    } catch (failure) {
      setError(failure.message);
    }
  };
  return (
    <>
      <IconButton
        color={anchor ? 'primary' : 'default'}
        aria-label={`Notifications, ${unread} unread`}
        onClick={(event) => setAnchor(event.currentTarget)}
      >
        <Badge badgeContent={unread} color="error">
          <Iconify width={24} icon="solar:bell-bing-bold-duotone" />
        </Badge>
      </IconButton>
      <Popover
        open={!!anchor}
        anchorEl={anchor}
        onClose={() => setAnchor(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
        slotProps={{
          paper: {
            sx: { width: 420, maxWidth: 'calc(100vw - 24px)', overflow: 'hidden' },
          },
        }}
      >
        <Box sx={{ px: 3, py: 2.5, display: 'flex', alignItems: 'flex-start', gap: 2 }}>
          <Box sx={{ flexGrow: 1 }}>
            <Typography variant="h6">Notifications</Typography>
            <Typography variant="body2" color="text.secondary">
              {unread ? `You have ${unread} unread message${unread === 1 ? '' : 's'}` : 'You are all caught up'}
            </Typography>
          </Box>
          {unread > 0 && (
            <Tooltip title="Mark all as read">
              <IconButton color="primary" onClick={read} disabled={!!onboarding.error || (!onboarding.context && query.isError)}>
                <Iconify icon="eva:done-all-fill" />
              </IconButton>
            </Tooltip>
          )}
        </Box>
        <Divider />
        <Box sx={{ maxHeight: 480, overflowY: 'auto' }}>
          {((!onboarding.context && query.isError) || onboarding.error || error) && (
            <Alert severity="error" sx={{ m: 2 }}>
              {error || onboarding.error || ownerErrorMessage(query.error)}
            </Alert>
          )}
          {!records.length && (
            <Box sx={{ px: 3, py: 4, textAlign: 'center' }}>
              <Typography color="text.secondary">No notifications yet.</Typography>
            </Box>
          )}
          {!!newRecords.length && <NotificationGroup label="New" rows={newRecords} onClose={() => setAnchor(null)} />}
          {!!earlierRecords.length && (
            <NotificationGroup label="Before that" rows={earlierRecords} onClose={() => setAnchor(null)} />
          )}
        </Box>
        <Divider />
        <Box sx={{ p: 1 }}>
          <Button fullWidth color="inherit" component={Link} to="/hospital-owner/alerts" onClick={() => setAnchor(null)}>
            View all
          </Button>
        </Box>
      </Popover>
    </>
  );
}

function NotificationGroup({ label, rows, onClose }) {
  return (
    <List
      disablePadding
      subheader={
        <ListSubheader disableSticky sx={{ py: 1, px: 3, typography: 'overline' }}>
          {label}
        </ListSubheader>
      }
    >
      {rows.slice(0, 3).map((row) => (
        <ListItemButton
          key={row.id}
          component={Link}
          to="/hospital-owner/alerts"
          onClick={onClose}
          sx={{ px: 3, py: 2, alignItems: 'flex-start', ...(row.read ? {} : { bgcolor: 'action.selected' }) }}
        >
          <Avatar sx={{ mr: 2, width: 40, height: 40, bgcolor: 'background.neutral' }}>
            <Bell size={20} />
          </Avatar>
          <ListItemText
            primary={<Typography variant="subtitle2">{row.title}</Typography>}
            secondary={
              <>
                <Typography component="span" variant="body2" color="text.secondary">
                  {row.body}
                </Typography>
                <Typography component="span" variant="caption" sx={{ mt: 0.75, display: 'block', color: 'text.disabled' }}>
                  {new Date(row.createdAt).toLocaleString('en-IN')}
                </Typography>
              </>
            }
          />
        </ListItemButton>
      ))}
    </List>
  );
}
export function OwnerGlobalSearch() {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState('');
  const navigate = useNavigate();
  return (
    <>
      <IconButton aria-label="Search Owner modules" onClick={() => setOpen(true)}>
        <Search size={22} />
      </IconButton>
      <Dialog
        open={open}
        onClose={() => setOpen(false)}
        fullWidth
        maxWidth="sm"
        aria-labelledby="owner-search-title"
      >
        <DialogTitle id="owner-search-title">Search Modules</DialogTitle>
        <DialogContent>
          <TextField
            label="Find an Owner module"
            autoFocus
            fullWidth
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            sx={{ mt: 1 }}
          />
          <List>
            {hospitalOwnerNavData
              .filter((item) => item.title.toLowerCase().includes(search.toLowerCase()))
              .map((item) => (
                <ListItemButton
                  key={item.path}
                  onClick={() => {
                    setOpen(false);
                    navigate(item.path);
                  }}
                >
                  <ListItemText primary={item.title} />
                </ListItemButton>
              ))}
          </List>
          <Button onClick={() => setOpen(false)}>Close</Button>
        </DialogContent>
      </Dialog>
    </>
  );
}
