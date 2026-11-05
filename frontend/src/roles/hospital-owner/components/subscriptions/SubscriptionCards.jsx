import { Box, Card, Chip, Stack, Button, Drawer, Typography, LinearProgress } from '@mui/material';

import {
  visitUsage,
  displayDate,
  subscriptionStatusColor,
  subscriptionStatusLabels,
} from '../../utils/subscriptionUtils';

export function VisitUsageProgress({ record }) {
  const usage = visitUsage(record);
  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" gap={1}>
        <Typography variant="body2" color="text.secondary">
          Visits used
        </Typography>
        <Typography variant="subtitle2">
          {usage.used === null ? 'Not available' : usage.used.toLocaleString('en-IN')} /{' '}
          {typeof usage.limit === 'number' ? usage.limit.toLocaleString('en-IN') : usage.limit}
        </Typography>
      </Stack>
      <Typography variant="caption" color="text.secondary">
        {usage.label}
      </Typography>
      {usage.percentage !== null && (
        <LinearProgress
          aria-label={`${record.branchName} visit usage`}
          variant="determinate"
          value={usage.progress}
          color={usage.percentage >= 100 ? 'error' : usage.percentage >= 80 ? 'warning' : 'success'}
          sx={{ height: 7, borderRadius: 1, mt: 1 }}
        />
      )}
    </Box>
  );
}
export function BranchSubscriptionCard({ record, onDetails }) {
  return (
    <Card component="article" className="owner-subscription-card">
      <Stack
        direction="row"
        justifyContent="space-between"
        alignItems="flex-start"
        gap={1}
        flexWrap="wrap"
      >
        <Box>
          <Typography variant="h6">{record.branchName}</Typography>
          <Typography variant="body2" color="text.secondary">
            {record.planName}
          </Typography>
        </Box>
        <Chip
          size="small"
          label={subscriptionStatusLabels[record.status] || record.status}
          color={subscriptionStatusColor(record.status)}
        />
      </Stack>
      <VisitUsageProgress record={record} />
      <Stack
        direction="row"
        justifyContent="space-between"
        alignItems="center"
        gap={1}
        flexWrap="wrap"
      >
        <Typography variant="caption" color="text.secondary">
          Expiry: {record.startsAt ? displayDate(record.expiresAt, 'Not available') : 'Not Started'}
        </Typography>
        <Button
          size="small"
          onClick={() => onDetails(record)}
          aria-label={`View details for ${record.branchName}`}
        >
          View Details
        </Button>
      </Stack>
    </Card>
  );
}
export function SubscriptionDetailsDrawer({ record, onClose }) {
  const usage = record ? visitUsage(record) : null;
  const rows = (items) => (
    <Box component="dl" className="owner-subscription-details">
      {items.map(([label, value]) => (
        <Box key={label}>
          <Typography component="dt" color="text.secondary" variant="body2">
            {label}
          </Typography>
          <Typography component="dd" variant="body2">
            {value}
          </Typography>
        </Box>
      ))}
    </Box>
  );
  return (
    <Drawer
      anchor="right"
      open={!!record}
      onClose={onClose}
      slotProps={{
        paper: {
          role: 'dialog',
          'aria-modal': true,
          'aria-labelledby': 'subscription-details-title',
          sx: { width: { xs: '100%', sm: 520 } },
        },
      }}
    >
      {record && (
        <Box className="owner-subscription-drawer">
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Typography variant="h6" id="subscription-details-title">
              Subscription Details
            </Typography>
            <Button onClick={onClose}>Close</Button>
          </Stack>
          <Chip
            label="Illustrative Demo Data"
            color="info"
            size="small"
            sx={{ alignSelf: 'flex-start' }}
          />
          <Typography variant="subtitle1">Plan Information</Typography>
          {rows([
            ['Branch Name', record.branchName],
            ['Current Plan', record.planName],
            ['Subscription Status', subscriptionStatusLabels[record.status] || record.status],
          ])}
          <Typography variant="subtitle1">Visit Usage</Typography>
          <VisitUsageProgress record={record} />
          {rows([
            ['Total Visit Limit', usage.limit],
            ['Visits Used', usage.used ?? 'Not available'],
            ['Remaining Visits', usage.remaining],
            [
              'Usage Percentage',
              usage.percentage === null
                ? usage.label
                : `${Math.round(usage.percentage * 10) / 10}%`,
            ],
          ])}
          <Typography variant="subtitle1">Subscription Lifecycle</Typography>
          {rows([
            ['Actual Start Date', displayDate(record.startsAt)],
            [
              'Expiry Date',
              record.startsAt ? displayDate(record.expiresAt, 'Not available') : 'Not Started',
            ],
            [
              'Hospital Admin First Login',
              record.adminFirstLoginAt === undefined
                ? 'Not supplied by API'
                : record.adminFirstLoginAt
                  ? `Completed - ${displayDate(record.adminFirstLoginAt)}`
                  : 'Not completed',
            ],
            ['Hospital Admin Access', record.adminAccessStatus],
            [
              'Activation Status',
              record.startsAt
                ? 'Started'
                : subscriptionStatusLabels[record.status] || record.status,
            ],
          ])}
          <Typography variant="body2" color="text.secondary">
            Subscription start follows the assigned Hospital Admin first successful login. This page
            provides read-only monitoring.
          </Typography>
        </Box>
      )}
    </Drawer>
  );
}
