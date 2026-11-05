import './SubscriptionsPage.css';

import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Clock3, Layers, RefreshCw, BadgeCheck, CalendarClock } from 'lucide-react';

import {
  Box,
  Tab,
  Card,
  Chip,
  Tabs,
  Alert,
  Stack,
  Button,
  Skeleton,
  Typography,
  Breadcrumbs,
} from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

import { usePageSearch } from 'src/components/search/PageSearchContext';

import { OwnerKpiCards } from '../../components/OwnerKpiCards';
import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { useOwnerSubscriptions } from '../../hooks/useOwnerSubscriptions';
import { OwnerModuleQueryProvider } from '../../components/OwnerModuleQueryProvider';
import {
  BranchSubscriptionCard,
  SubscriptionDetailsDrawer,
} from '../../components/subscriptions/SubscriptionCards';
import {
  expiryInfo,
  displayDate,
  filterSubscriptions,
  subscriptionMetrics,
} from '../../utils/subscriptionUtils';

function SubscriptionDashboard() {
  const query = useOwnerSubscriptions();
  const [tab, setTab] = useState(0);
  const { query: search, setQuery: setSearch } = usePageSearch();
  const status = 'ALL';
  const [selected, setSelected] = useState(null);
  const showDetails = (record) => {
    setTab(1);
    setSearch('');
    
    setSelected(record);
  };
  const section = (title, content) => (
    <Card className="owner-subscription-section">
      <Typography variant="h6">{title}</Typography>
      {content}
    </Card>
  );
  const empty = (message) => (
    <Box className="owner-subscription-empty">
      <Typography color="text.secondary">{message}</Typography>
    </Box>
  );
  const records = query.data?.records || [];
  const now = query.data?.asOf ?? Date.now();
  const threshold = query.data?.expiryWarningDays ?? 30;
  const metrics = subscriptionMetrics(records, now, threshold);
  const filtered = filterSubscriptions(records, search, status);
  const active = records.filter((r) => r.status === 'ACTIVE');
  const pending = records.filter((r) => r.status === 'PENDING_ACTIVATION');
  const alerts = records.filter((r) => expiryInfo(r, now, threshold).alert);
  const cards = (items) => (
    <Box className="owner-subscription-grid">
      {items.map((record) => (
        <BranchSubscriptionCard key={record.id} record={record} onDetails={showDetails} />
      ))}
    </Box>
  );
  return (
    <DashboardContent className="owner-subscriptions-page">
      <Breadcrumbs sx={{ mb: 2 }} aria-label="breadcrumb">
        <Typography component={Link} to="/hospital-owner" variant="body2" color="text.secondary">
          Hospital Owner
        </Typography>
        <Typography variant="body2">Subscriptions</Typography>
      </Breadcrumbs>
      <Box className="owner-subscription-header">
        <Box>
          <Typography variant="h4">Subscriptions</Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Monitor plans, activation and visit limits across branches
          </Typography>
        </Box>
        <Button
          variant="outlined"
          onClick={() => query.refetch()}
          disabled={query.isFetching}
          startIcon={<RefreshCw size={16} />}
        >
          {query.isFetching ? 'Refreshing...' : 'Refresh'}
        </Button>
      </Box>
      <Alert severity="info" sx={{ mb: 3 }}>
        Demo Mode - Illustrative branch subscriptions and usage. Expiry warning threshold:{' '}
        {threshold} days (demo configuration). No live account is connected.
      </Alert>
      {query.isPending ? (
        <Box aria-label="Loading subscriptions" className="owner-subscription-grid">
          {[0, 1, 2, 3].map((value) => (
            <Skeleton key={value} variant="rounded" height={150} />
          ))}
        </Box>
      ) : query.isError ? (
        <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
          {ownerErrorMessage(query.error)}
        </Alert>
      ) : (
        <>
          <OwnerKpiCards
            items={[
              {
                label: 'Total Subscriptions',
                value: metrics.total,
                icon: Layers,
                hint: 'Across branch plans',
              },
              {
                label: 'Active Plans',
                value: metrics.active,
                icon: BadgeCheck,
                hint: 'Started branch subscriptions',
                color: '#118D57',
              },
              {
                label: 'Pending Activation',
                value: metrics.pendingActivation,
                icon: Clock3,
                hint: 'Awaiting first admin login',
                color: '#B76E00',
              },
              {
                label: 'Expiring Soon',
                value: metrics.expiringSoon,
                icon: CalendarClock,
                hint: `Active plans within ${threshold} days`,
                color: '#B76E00',
              },
            ]}
          />
          <Tabs
            value={tab}
            onChange={(_, value) => setTab(value)}
            aria-label="Subscription sections"
            className="owner-subscription-tabs"
          >
            {['Overview', 'Branch Subscriptions'].map((label, index) => (
              <Tab
                key={label}
                id={`subscription-tab-${index}`}
                aria-controls={`subscription-panel-${index}`}
                label={label}
              />
            ))}
          </Tabs>
          <Box
            role="tabpanel"
            id={`subscription-panel-${tab}`}
            aria-labelledby={`subscription-tab-${tab}`}
            className="owner-subscription-content"
          >
            {tab === 0 ? (
              <>
                {section(
                  'Subscription Summary',
                  <>
                    <Stack direction="row" gap={1.5} flexWrap="wrap">
                      <Chip
                        label={`Active · ${metrics.active}`}
                        color="success"
                        variant="outlined"
                      />
                      <Chip
                        label={`Pending Activation · ${metrics.pendingActivation}`}
                        color="warning"
                        variant="outlined"
                      />
                      <Chip label={`Pending Setup · ${metrics.pendingSetup}`} variant="outlined" />
                      <Chip
                        label={`Expired · ${records.filter((r) => r.status === 'EXPIRED').length}`}
                        color="error"
                        variant="outlined"
                      />
                    </Stack>
                    <Typography variant="body2" color="text.secondary">
                      Pending Setup is separate from Pending Activation. A ready subscription starts
                      after the assigned Hospital Admin first successful login.
                    </Typography>
                  </>
                )}
                {section(
                  'Active Plans',
                  active.length ? cards(active) : empty('No active plans to display.')
                )}
                {section(
                  'Pending Activation',
                  pending.length ? (
                    <Stack spacing={2}>
                      {pending.map((record) => (
                        <Box key={record.id} className="owner-subscription-pending">
                          <Stack
                            direction="row"
                            justifyContent="space-between"
                            gap={2}
                            flexWrap="wrap"
                          >
                            <Box>
                              <Typography variant="subtitle1">{record.branchName}</Typography>
                              <Typography variant="body2" color="text.secondary">
                                {record.planName} · {record.adminAccessStatus}
                              </Typography>
                            </Box>
                            <Chip label="Pending Activation" size="small" color="warning" />
                          </Stack>
                          <Typography variant="body2">First Login Pending</Typography>
                          <Typography variant="body2" color="text.secondary">
                            Subscription will start after the assigned Hospital Admin&apos;s first
                            successful login.
                          </Typography>
                          <Button
                            onClick={() => showDetails(record)}
                            sx={{ alignSelf: 'flex-start' }}
                          >
                            View Details
                          </Button>
                        </Box>
                      ))}
                    </Stack>
                  ) : (
                    empty('No subscriptions are awaiting first login.')
                  )
                )}
                {section(
                  'Expiry Alerts',
                  alerts.length ? (
                    <Stack spacing={2}>
                      {alerts.map((record) => {
                        const expiry = expiryInfo(record, now, threshold);
                        return (
                          <Box key={record.id} className="owner-subscription-alert">
                            <Box>
                              <Typography variant="subtitle2">
                                {record.branchName} · {record.planName}
                              </Typography>
                              <Typography variant="body2" color="text.secondary">
                                {displayDate(record.expiresAt)} ·{' '}
                                {expiry.days < 0
                                  ? `${Math.abs(expiry.days)} days overdue`
                                  : `${expiry.days} days remaining`}
                              </Typography>
                            </Box>
                            <Chip label={expiry.severity} color={expiry.color} size="small" />
                            <Button onClick={() => showDetails(record)}>View Details</Button>
                          </Box>
                        );
                      })}
                    </Stack>
                  ) : (
                    empty(`No subscriptions expire within ${threshold} days.`)
                  )
                )}
              </>
            ) : (
              <>
                <Card className="owner-subscription-section">
                  <Typography variant="h6">Branch-wise Plans & Usage</Typography>
                  <Typography variant="body2" color="text.secondary">
                    {filtered.length} branch subscription{filtered.length === 1 ? '' : 's'} · Usage
                    is illustrative, not recalculated from patient records.
                  </Typography>
                </Card>
                {filtered.length
                  ? cards(filtered)
                  : empty('No branch subscriptions match your filters.')}
              </>
            )}
          </Box>
          <SubscriptionDetailsDrawer record={selected} onClose={() => setSelected(null)} />
        </>
      )}
    </DashboardContent>
  );
}
export function SubscriptionsPage() {
  return (
    <OwnerModuleQueryProvider>
      <SubscriptionDashboard />
    </OwnerModuleQueryProvider>
  );
}
