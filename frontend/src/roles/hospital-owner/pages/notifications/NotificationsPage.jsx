import './NotificationsPage.css';

import { useState } from 'react';
import toast from 'react-hot-toast';
import { Link, useNavigate } from 'react-router-dom';

import {
  Box,
  Card,
  Chip,
  Alert,
  Stack,
  Button,
  Dialog,
  Skeleton,
  Typography,
  Breadcrumbs,
  DialogTitle,
  DialogActions,
  DialogContent,
} from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { useBranchDemoState } from 'src/roles/super-admin/demo/branch-workflow/branchDemoStore';
import { useOnboardingNotifications } from 'src/roles/super-admin/services/useOnboardingNotifications';
import {
  respondOwnerRecommendation,
} from 'src/roles/super-admin/demo/branch-workflow/branchDemoService';

import { usePageSearch } from 'src/components/search/PageSearchContext';

import { useOwnerWorkspace } from '../../hooks/useOwnerWorkspace';
import { updateDemoNotifications } from '../../services/ownerWorkspaceService';
import { ownerDemoContext, ownerErrorMessage } from '../../services/ownerPortalClient';
import { resolveOwnerNotificationRoute } from '../../services/notificationRouteResolver';
import { listOwnerDemoNotifications, updateOwnerDemoNotification } from '../../services/notificationDemoService';

export function NotificationsPage() {
  const onboarding = useOnboardingNotifications('HOSPITAL_OWNER');
  const query = useOwnerWorkspace(undefined, !onboarding.context);
  const filter = 'All';
  const { query: search } = usePageSearch();
  const [selected, setSelected] = useState(null);
  const [clearAll, setClearAll] = useState(false);
  const [error, setError] = useState('');
  const [demoRecords, setDemoRecords] = useState(() => listOwnerDemoNotifications());
  const branchState = useBranchDemoState();
  const navigate = useNavigate();
  const baseRecords = onboarding.context ? onboarding.records : (query.data?.notifications || []);
  const notifications = [...demoRecords, ...baseRecords].filter((row) => !row.cleared && row.direction !== 'OUTGOING');
  const filtered = notifications.filter(
    (row) =>
      (filter === 'All' || (filter === 'Unread' ? !row.read : row.read)) &&
      `${row.title} ${row.body}`.toLowerCase().includes(search.toLowerCase())
  );
  const act = (action, id) => {
    try {
      if (demoRecords.some((row) => row.id === id)) setDemoRecords(updateOwnerDemoNotification(id, action));
      else if (onboarding.context) onboarding.update(action, id);
      else updateDemoNotifications(ownerDemoContext, action, id);
      setError('');
      if (action === 'clear-all') setClearAll(false);
    } catch (failure) {
      setError(ownerErrorMessage(failure));
    }
  };
  const respond = (row, response) => {
    respondOwnerRecommendation(row.metadata.requestId, response);
    act('read', row.id);
    toast.success(response === 'ACCEPTED' ? 'Recommendation accepted. Activation remains pending Super Admin authorization.' : 'Recommendation declined.');
  };
  const destination = (row) => resolveOwnerNotificationRoute(row, {
    organizationId: ownerDemoContext.organizationId,
    branchIds: branchState.requests.map((request) => request.branchId).filter(Boolean),
  });
  const openRelated = (row) => {
    const target = destination(row);
    act('read', row.id);
    if (target.valid) navigate(target.path);
    else setError(target.reason);
  };
  return (
    <DashboardContent>
      <Breadcrumbs sx={{ mb: 2 }}>
        <Typography component={Link} to="/hospital-owner" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">Alerts & Notifications</Typography>
      </Breadcrumbs>
      <Typography variant="h4">Alerts & Notifications</Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        One notification center shared with your topbar bell
      </Typography>
      <Alert severity="info" sx={{ mb: 3 }}>
        Owner Demo Mode - Notifications are generated only by local demo actions, clearly labelled.
        No backend events or delivery are claimed.
      </Alert>
      {!onboarding.context && query.isPending ? (
        <Skeleton height={200} />
      ) : (!onboarding.context && query.isError) || onboarding.error ? (
        <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
          {onboarding.error || ownerErrorMessage(query.error)}
        </Alert>
      ) : (
        <>
          <Card className="owner-notification-controls">
            <Button
              disabled={!notifications.some((row) => !row.read)}
              onClick={() => act('read-all')}
            >
              Mark All as Read
            </Button>
            <Button
              color="error"
              disabled={!notifications.length}
              onClick={() => setClearAll(true)}
            >
              Clear All
            </Button>
          </Card>
          {error && <Alert severity="error">{error}</Alert>}
          <Box className="owner-notification-list">
            {filtered.map((row) => {
              const request = branchState.requests.find((item) => item.id === row.metadata?.requestId);
              const actionable = row.metadata?.type === 'PLAN_RECOMMENDATION' && request?.status === 'AWAITING_OWNER_CONFIRMATION' && request.inspectionReport?.recommendations?.at(-1)?.version === row.metadata?.recommendationVersion;
              return (
              <Card className="owner-notification-record" key={row.id}>
                <Stack direction="row" gap={2} justifyContent="space-between">
                  <Typography variant="subtitle1">{row.title}</Typography>
                  <Chip
                    label={row.read ? 'Read' : 'Unread'}
                    color={row.read ? 'default' : 'info'}
                    size="small"
                  />
                </Stack>
                <Typography variant="body2" color="text.secondary">
                  {row.body}
                </Typography>
                <Typography variant="caption">
                  {new Date(row.createdAt).toLocaleString('en-IN')}
                </Typography>
                <Stack direction="row" gap={1} flexWrap="wrap">
                  <Button
                    onClick={() => {
                      setSelected(row);
                      act('read', row.id);
                    }}
                  >
                    View Details
                  </Button>
                  {!row.read && <Button onClick={() => act('read', row.id)}>Mark as Read</Button>}
                  <Button color="error" onClick={() => act('clear', row.id)}>
                    Clear
                  </Button>
                  <Button onClick={() => openRelated(row)}>Open Related Record</Button>
                  {actionable && (
                    <>
                      <Button color="success" onClick={() => respond(row, 'ACCEPTED')}>Accept</Button>
                      <Button color="error" onClick={() => respond(row, 'DECLINED')}>Not Interested</Button>
                    </>
                  )}
                </Stack>
              </Card>
              );
            })}
          </Box>
          {!filtered.length && (
            <Card sx={{ p: 4, textAlign: 'center' }}>
              <Typography variant="h6">No notifications to display</Typography>
              <Typography color="text.secondary">
                Workflow notifications appear here and in the topbar bell.
              </Typography>
            </Card>
          )}
        </>
      )}
      <Dialog open={!!selected} onClose={() => setSelected(null)} fullWidth maxWidth="sm">
        <DialogTitle>Notification Details</DialogTitle>
        <DialogContent>
          {selected && (
            <Stack spacing={2}>
              <Typography variant="subtitle1">{selected.title}</Typography>
              <Typography>{selected.body}</Typography>
              {[
                ['Type / severity', selected.metadata?.type || selected.eventType || 'INFORMATION'],
                ['Source role', selected.sourceRole || 'Demo workflow'],
                ['Source module', selected.sourceModule || 'Hospital Owner'],
                ['Organization / branch', `${selected.organizationId || ownerDemoContext.organizationId || 'N/A'} · ${selected.branchId || 'Organization-wide'}`],
                ['Reference ID', selected.metadata?.requestId || selected.referenceId || selected.id],
                ['Created', new Date(selected.createdAt).toLocaleString('en-IN')],
                ['Why received', selected.purpose || selected.body],
                ['Workflow status', selected.workflowStatus || 'Pending'],
                ['Next permitted action', selected.permittedAction || (selected.metadata?.type === 'PLAN_RECOMMENDATION' ? 'Accept or Not Interested' : 'View the related record')],
                ['What happens next', selected.nextStep || (selected.metadata?.type === 'PLAN_RECOMMENDATION' ? 'Your decision is recorded for SUPER_ADMIN review.' : 'The workflow remains unchanged until an authorized action is saved.')],
                ['Demo delivery', selected.deliveryStatus || 'Demo only'],
              ].map(([label, value]) => <Typography key={label} variant="body2"><strong>{label}:</strong> {value}</Typography>)}
              <Typography variant="subtitle2">Action history</Typography>
              <Typography variant="body2" color="text.secondary">{selected.read ? 'Opened and marked read.' : 'Created in the local demo workflow.'}</Typography>
              <Button onClick={() => { openRelated(selected); setSelected(null); }}>Open Related Record</Button>
            </Stack>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setSelected(null)}>Close</Button>
        </DialogActions>
      </Dialog>
      <Dialog open={clearAll} onClose={() => setClearAll(false)}>
        <DialogTitle>Clear All Notifications?</DialogTitle>
        <DialogContent>
          This hides existing notifications from your demo inbox. Pricing and audit history remain
          intact.
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setClearAll(false)}>Cancel</Button>
          <Button color="error" onClick={() => act('clear-all')}>
            Confirm Clear All
          </Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}
