import './OwnerBranchDetailsPage.css';

import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';

import {
  Box,
  Tab,
  Card,
  Chip,
  Tabs,
  Alert,
  Stack,
  Button,
  Typography,
  LinearProgress,
} from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

import { loadOrganization, readinessPercent } from '../../demo/organizationDemoService';

export function OwnerBranchDetailsPage() {
  const { branchId } = useParams();
  const [tab, setTab] = useState(0);
  const [loaded] = useState(() => {
    try {
      return { data: loadOrganization() };
    } catch (error) {
      return { error: error.message };
    }
  });
  const branch = loaded.data?.branches.find((item) => item.id === branchId);
  const rows = (items) => (
    <Box component="dl" className="owner-branch-details">
      {items.map(([label, value]) => (
        <Box key={label}>
          <Typography component="dt" color="text.secondary" variant="body2">
            {label}
          </Typography>
          <Typography component="dd" variant="body2">
            {value || 'Not available'}
          </Typography>
        </Box>
      ))}
    </Box>
  );
  return (
    <DashboardContent>
      <Button
        component={Link}
        to="/hospital-owner/organization"
        sx={{ alignSelf: 'flex-start', mb: 2 }}
      >
        Back to My Organization
      </Button>
      {!branch ? (
        <Alert severity="warning">{loaded.error || 'Branch not found in this organization.'}</Alert>
      ) : (
        <>
          <Stack direction="row" alignItems="center" gap={2} flexWrap="wrap" sx={{ mb: 3 }}>
            <Box sx={{ flex: 1 }}>
              <Typography variant="h4">{branch.name}</Typography>
              <Typography color="text.secondary">
                {loaded.data.profile.hospitalName} - {branch.id} - {branch.city}
              </Typography>
            </Box>
            <Chip
              label={branch.status}
              color={branch.status === 'Active' ? 'success' : 'warning'}
            />
          </Stack>
          <Alert severity="info" sx={{ mb: 3 }}>
            Demo Mode - Branch information is read-only. Subscription activation occurs only after
            eligible Hospital Admin first login.
          </Alert>
          <Tabs
            value={tab}
            onChange={(_, value) => setTab(value)}
            variant="scrollable"
            allowScrollButtonsMobile
            aria-label="Branch details"
            sx={{ mb: 3 }}
          >
            {['Overview', 'Hospital Admin', 'Subscription', 'Readiness'].map((label, index) => (
              <Tab
                key={label}
                label={label}
                id={`branch-tab-${index}`}
                aria-controls={`branch-panel-${index}`}
              />
            ))}
          </Tabs>
          <Card
            className="owner-branch-card"
            role="tabpanel"
            id={`branch-panel-${tab}`}
            aria-labelledby={`branch-tab-${tab}`}
          >
            <Typography variant="h6">
              {['Branch Overview', 'Hospital Admin', 'Branch Subscription', 'Setup Readiness'][tab]}
            </Typography>
            {tab === 0 &&
              rows([
                ['Branch name', branch.name],
                ['Branch code', branch.id],
                ['City', branch.city],
                [
                  'Parent branch',
                  loaded.data.branches.find((b) => b.id === branch.parentId)?.name ||
                    'Organization head office',
                ],
                ['Status', branch.status],
              ])}
{tab === 1 &&
              <>
                {rows([
                  ['Admin name', branch.admin.name],
                  ['Admin email', branch.admin.email],
                  [
                    'First login',
                    branch.admin.firstLoginAt
                      ? new Date(branch.admin.firstLoginAt).toLocaleString('en-IN')
                      : 'Awaiting first login',
                  ],
                ])}
              </>}
            {tab === 2 && (
              <>
                {rows([
                  ['Plan', branch.subscription.plan],
                  ['Billing cycle', branch.subscription.billing],
                  ['Status', branch.subscription.status],
                  [
                    'Activation date',
                    branch.subscription.startsAt || 'Awaiting eligible admin first login',
                  ],
                  ['Expiry date', branch.subscription.expiresAt || 'Starts after activation'],
                  ['Included users', branch.subscription.users],
                  ['Monthly visits', branch.subscription.visits],
                ])}
                {!branch.admin.firstLoginAt && (
                  <Alert severity="warning">
                    Assigned plan is awaiting activation. Viewing this page does not activate a
                    subscription.
                  </Alert>
                )}
              </>
            )}
            {tab === 3 && (
              <>
                <Typography variant="subtitle2">{readinessPercent(branch)}% complete</Typography>
                <LinearProgress
                  aria-label="Branch readiness"
                  variant="determinate"
                  value={readinessPercent(branch)}
                />
                {rows(
                  Object.entries(branch.readiness).map(([key, ready]) => [
                    {
                      profile: 'Branch profile',
                      adminAssigned: 'Admin assigned',
                      subscriptionAssigned: 'Subscription assigned',
                      firstLogin: 'Hospital Admin first login',
                    }[key] || key,
                    ready ? 'Complete' : 'Pending',
                  ])
                )}
              </>
            )}
          </Card>
        </>
      )}
    </DashboardContent>
  );
}
