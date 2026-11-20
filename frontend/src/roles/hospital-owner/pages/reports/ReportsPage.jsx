import './ReportsPage.css';

import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Box,
  Card,
  Alert,
  Button,
  Skeleton,
  TableRow,
  TableBody,
  TableCell,
  TableHead,
  Typography,
  Breadcrumbs,
} from '@mui/material';

import { OwnerTable } from '../../components/OwnerTable';
import { DashboardContent } from '../../../../layouts/dashboard';
import { ownerBackendApi } from '../../services/ownerBackendApi';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { requireOwner, ownerErrorMessage } from '../../services/ownerPortalClient';

export function ReportsPage() {
  const { api, identity } = useOwnerRuntime();
  const range = {};
  const error = '';
  const query = useQuery({
    queryKey: ['owner-reports', identity.organizationId, range],
    queryFn: () => {
      requireOwner(identity);
      return ownerBackendApi.reports(api, range);
    },
  });
  const data = query.data;
  
  const exportReport = () => {
    if (!data) return;
    const url = URL.createObjectURL(
      new Blob(
        [
          JSON.stringify(
            {
              organizationId: data.organizationId,
              periodStart: data.periodStart,
              periodEnd: data.periodEnd,
              branchComparisons: data.branchComparisons,
              historicalTrends: data.historicalTrends,
            },
            null,
            2
          ),
        ],
        { type: 'application/json' }
      )
    );
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = 'owner-report.json';
    anchor.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  };
  return (
    <DashboardContent>
      <Breadcrumbs sx={{ mb: 2 }}>
        <Typography component={Link} to="/hospital-owner" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">Reports & Analytics</Typography>
      </Breadcrumbs>
      <Typography variant="h4">Reports & Analytics</Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Authorized organization and branch performance
      </Typography>
      <Card className="owner-report-filters">
        <Button disabled={!data} onClick={exportReport}>
          Export Report
        </Button>
        <Button onClick={() => query.refetch()} disabled={query.isFetching}>
          Refresh
        </Button>
      </Card>
      {error && <Alert severity="error">{error}</Alert>}
      {query.isPending ? (
        <Skeleton height={200} />
      ) : query.isError ? (
        <Alert
          severity="info"
          sx={{ mb: 3 }}
          action={<Button onClick={() => query.refetch()}>Retry</Button>}
        >
          {ownerErrorMessage(query.error)} Export is unavailable until authorized report data is
          loaded.
        </Alert>
      ) : null}
      <Box className="owner-report-grid">
        {[
          ['Revenue', data?.totalRevenue],
          ['Patient Visits', data?.totalPatientVisits],
          ['Consultations', data?.totalConsultations],
          [
            'Subscription Utilization',
            data?.subscriptionUtilizationPercent === undefined
              ? undefined
              : `${data.subscriptionUtilizationPercent}%`,
          ],
        ].map(([label, value]) => (
          <Card sx={{ p: 3 }} key={label}>
            <Typography color="text.secondary">{label}</Typography>
            <Typography variant="h4">{value ?? 'Unavailable'}</Typography>
          </Card>
        ))}
      </Box>
      <Card className="owner-report-section">
        <Typography variant="h6">Branch Comparison & Visit Usage</Typography>
        <Box sx={{ overflowX: 'auto' }}>
          <OwnerTable>
            <TableHead>
              <TableRow>
                {['Branch', 'Visits', 'Consultations', 'Revenue', 'Utilization'].map((label) => (
                  <TableCell key={label}>{label}</TableCell>
                ))}
              </TableRow>
            </TableHead>
            <TableBody>
              {(data?.branchComparisons || []).map((row) => (
                <TableRow key={row.branchId}>
                  <TableCell>{row.branchName}</TableCell>
                  <TableCell>{row.visits}</TableCell>
                  <TableCell>{row.consultations}</TableCell>
                  <TableCell>{row.revenue}</TableCell>
                  <TableCell>{row.utilizationPercent}%</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </OwnerTable>
        </Box>
        {!data?.branchComparisons?.length && (
          <Typography color="text.secondary">No authorized branch report data loaded.</Typography>
        )}
      </Card>
      <Card className="owner-report-section">
        <Typography variant="h6">Revenue Trends & Patient Growth</Typography>
        {(data?.historicalTrends || []).map((row) => (
          <Typography key={row.date}>
            {row.date}: {row.visits} visits - {row.revenue} revenue
          </Typography>
        ))}
        {!data?.historicalTrends?.length && (
          <Typography color="text.secondary">
            Historical trends require the authenticated reports API.
          </Typography>
        )}
      </Card>
      {['Doctor Monitoring', 'Bed Occupancy', 'Subscription Health', 'Pricing Analytics'].map(
        (title) => (
          <Card className="owner-report-section" key={title}>
            <Typography variant="h6">{title}</Typography>
            <Typography color="text.secondary">
              Authenticated monitoring data and applicable permissions are required.
            </Typography>
            {title === 'Subscription Health' && (
              <Button component={Link} to="/hospital-owner/subscriptions">
                View Subscription Monitor
              </Button>
            )}
            {title === 'Pricing Analytics' && (
              <Typography variant="caption">
                Observed price and revenue changes do not establish causation.
              </Typography>
            )}
          </Card>
        )
      )}
    </DashboardContent>
  );
}
