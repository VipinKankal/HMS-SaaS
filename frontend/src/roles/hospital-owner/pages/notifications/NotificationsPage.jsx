import './NotificationsPage.css';

import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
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
  TextField,
  Typography,
  Breadcrumbs,
  DialogTitle,
  DialogActions,
  DialogContent,
} from '@mui/material';

import { DashboardContent } from '../../../../layouts/dashboard';
import { ownerBackendApi } from '../../services/ownerBackendApi';
import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { usePageSearch } from '../../../../components/search/PageSearchContext';

export function NotificationsPage() {
  const { api, identity } = useOwnerRuntime();
  const [selected, setSelected] = useState(null);
  const query = useQuery({
    queryKey: ['owner-notifications', identity?.organizationId],
    queryFn: () => ownerBackendApi.notifications(api, { size: 100 }),
    enabled: Boolean(api && identity?.organizationId),
  });
  const siteVisitQuery = useQuery({
    queryKey: ['owner-site-visit-recommendation', selected?.branchId],
    queryFn: () => ownerBackendApi.onboardingByBranch(api, selected.branchId),
    enabled: Boolean(selected?.eventType === 'SITE_VISIT_RECOMMENDATION_SUBMITTED' && api && selected?.branchId),
  });
  const filter = 'All';
  const { query: search } = usePageSearch();
  const [clearAll, setClearAll] = useState(false);
  const [error, setError] = useState('');
  const [rejectionReason, setRejectionReason] = useState('');
  const [decisionSaving, setDecisionSaving] = useState(false);
  const navigate = useNavigate();
  const notifications = (query.data?.content || []).filter((row) => row.status !== 'CLEARED').map((row) => ({ ...row, read: Boolean(row.readAt) }));
  const filtered = notifications.filter(
    (row) =>
      (filter === 'All' || (filter === 'Unread' ? !row.read : row.read)) &&
      `${row.title} ${row.body}`.toLowerCase().includes(search.toLowerCase())
  );
  const act = async (action, id) => {
    try {
      await ownerBackendApi.notificationAction(api, action, id);
      await query.refetch();
      setError('');
      if (action === 'clear-all') setClearAll(false);
    } catch (failure) {
      setError(ownerErrorMessage(failure));
    }
  };
  const openRelated = (row) => {
    act('read', row.id);
    navigate(row.eventType === 'BRANCH_ADMIN_INVITE_AVAILABLE' && row.branchId
      ? `/hospital-owner/admins?inviteBranch=${encodeURIComponent(row.branchId)}`
      : '/hospital-owner');
  };
  const decideRecommendation = async (decision) => {
    if (decisionSaving) return;
    setDecisionSaving(true);
    try {
      const onboarding = siteVisitQuery.data;
      await ownerBackendApi.decideSiteVisitRecommendation(api, onboarding.id, decision,
        decision === 'REJECT' ? rejectionReason.trim() : null);
      await Promise.all([siteVisitQuery.refetch(), query.refetch()]);
      setError('');
      setRejectionReason('');
    } catch (failure) { setError(ownerErrorMessage(failure)); }
    finally { setDecisionSaving(false); }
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
      {query.isPending ? (
        <Skeleton height={200} />
      ) : query.isError ? (
        <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
          {ownerErrorMessage(query.error)}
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
            {filtered.map((row) => (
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
                </Stack>
              </Card>
              ))}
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
              {selected.eventType === 'SITE_VISIT_RECOMMENDATION_SUBMITTED' && (
                <>
                  {siteVisitQuery.isPending && <Skeleton height={120} />}
                  {siteVisitQuery.isError && <Alert severity="error">{ownerErrorMessage(siteVisitQuery.error)}</Alert>}
                  {siteVisitQuery.data && <>
                    <Typography variant="h6">Hospital and Branch</Typography>
                    <Typography>Hospital: {siteVisitQuery.data.hospitalName || '—'}</Typography>
                    <Typography>Hospital Code: {siteVisitQuery.data.hospitalCode || '—'}</Typography>
                    <Typography>Branch: {siteVisitQuery.data.branchName || '—'}</Typography>
                    <Typography>Branch Address: {[siteVisitQuery.data.addressLine1, siteVisitQuery.data.city, siteVisitQuery.data.state, siteVisitQuery.data.postalCode].filter(Boolean).join(', ') || '—'}</Typography>
                    <Typography variant="h6">Site Visit Report</Typography>
                    <Typography sx={{ whiteSpace: 'pre-wrap' }}>{siteVisitQuery.data.verificationReport}</Typography>
                    <Typography variant="h6">Subscription Recommendation</Typography>
                    {Object.entries(siteVisitQuery.data.recommendedPlanSnapshot || {}).filter(([key]) => key !== 'createdBy' && key !== 'id').map(([key, value]) => (
                      <Typography key={key} variant="body2"><strong>{key}:</strong> {typeof value === 'object' ? JSON.stringify(value) : String(value ?? '—')}</Typography>
                    ))}
                    {siteVisitQuery.data.planRecommendationStatus === 'PENDING_OWNER_CONFIRMATION' && <Stack spacing={1}>
                      <TextField label="Reason if rejecting" multiline minRows={2} inputProps={{ maxLength: 500 }}
                        value={rejectionReason} onChange={(event) => setRejectionReason(event.target.value)} />
                      <Stack direction="row" spacing={1}>
                        <Button variant="contained" disabled={decisionSaving} onClick={() => decideRecommendation('ACCEPT')}>ACCEPT</Button>
                        <Button color="error" variant="outlined" disabled={decisionSaving || !rejectionReason.trim()} onClick={() => decideRecommendation('REJECT')}>REJECT</Button>
                      </Stack>
                    </Stack>}
                    {siteVisitQuery.data.ownerPlanDecision && <Typography color="text.secondary">Decision: {siteVisitQuery.data.ownerPlanDecision}</Typography>}
                    {siteVisitQuery.data.rejectionSource && <Typography color="error">Rejected by {siteVisitQuery.data.rejectionSource.replaceAll('_', ' ')}: {siteVisitQuery.data.rejectionReason}</Typography>}
                  </>}
                </>
              )}
              {[
                ['Type / severity', selected.eventType || 'INFORMATION'],
                ['Delivery channel', selected.channel || 'IN-APP'],
                ['Recipient', selected.recipient || 'Current user'],
                ['Organization / branch', `${selected.organizationId || 'N/A'} · ${selected.branchId || 'Organization-wide'}`],
                ['Reference ID', selected.id],
                ['Created', new Date(selected.createdAt).toLocaleString('en-IN')],
                ['Delivery status', selected.status || 'Pending'],
              ].map(([label, value]) => <Typography key={label} variant="body2"><strong>{label}:</strong> {value}</Typography>)}
              <Typography variant="subtitle2">Action history</Typography>
              <Typography variant="body2" color="text.secondary">{selected.read ? 'Opened and marked read.' : 'New notification.'}</Typography>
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
          This hides existing notifications from your inbox. Pricing and audit history remain intact.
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
