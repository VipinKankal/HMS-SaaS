import './HospitalOwnerDashboardPage.css';

import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Box,
  Card,
  Alert,
  Stack,
  Button,
  Skeleton,
  TableRow,
  TableBody,
  TableCell,
  TableHead,
  Typography,
} from '@mui/material';

import { OwnerTable } from '../../components/OwnerTable';
import { DashboardContent } from '../../../../layouts/dashboard';
import { ownerBackendApi } from '../../services/ownerBackendApi';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { requireOwner, ownerErrorMessage } from '../../services/ownerPortalClient';

export function HospitalOwnerDashboardPage() {
  const { api, identity } = useOwnerRuntime();
  const query = useQuery({
    queryKey: ['owner-dashboard', identity.organizationId],
    queryFn: () => {
      requireOwner(identity);
      return ownerBackendApi.dashboard(api);
    },
  });
  const operations = useQuery({
    queryKey: ['owner-operations', identity.organizationId],
    queryFn: () => ownerBackendApi.operations(api),
  });
  const data = query.data;
  const monitoring = operations.data;
  const missing = (text = 'Authenticated backend data is not connected.') => (
    <Typography color="text.secondary" variant="body2">
      {text}
    </Typography>
  );
  const section = (title, content) => (
    <Card className="owner-dashboard-section">
      <Typography variant="h6">{title}</Typography>
      {content}
    </Card>
  );
  return (
    <DashboardContent>
      <Box className="owner-dashboard-header">
        <Box>
          <Typography variant="h4">
            {data?.organizationName || 'Hospital Owner Dashboard'}
          </Typography>
          <Typography color="text.secondary">
            Organization performance and operational monitoring
          </Typography>
        </Box>
        <Stack direction="row" gap={1}>
          <Button
            onClick={() => {
              query.refetch();
              operations.refetch();
            }}
            disabled={query.isFetching}
          >
            Refresh
          </Button>
          <Button component={Link} to="/hospital-owner/organization">
            My Organization
          </Button>
        </Stack>
      </Box>
      {query.isPending ? (
        <Skeleton height={180} />
      ) : query.isError ? (
        <Alert severity="info" sx={{ mb: 3 }}>
          {ownerErrorMessage(query.error)} Clinical and financial values are not fabricated.
        </Alert>
      ) : null}
      <Box className="owner-dashboard-kpis">
        {[
          ['Total Branches', data?.totalBranches],
          ['Active Branches', data?.activeBranches],
          ['Total Revenue', data?.totalRevenue],
          ['Visits Consumed', data?.totalVisitsConsumed],
          ['Current IPD Patients', monitoring?.ipd?.activeAdmissions],
          ['Active Admins', data?.activeAdmins],
        ].map(([label, value]) => (
          <Card className="owner-kpi-card" key={label}>
            <Typography color="text.secondary">{label}</Typography>
            <Typography variant="h4">{value ?? 'Unavailable'}</Typography>
          </Card>
        ))}
      </Box>
      <Box className="owner-dashboard-panels">
        {section(
          'Organization Activity',
          <>
            <Typography variant="body2">
              {data
                ? `${data.totalBranches} branches in your organization`
                : 'No authorized organization metrics loaded.'}
            </Typography>
            <Button component={Link} to="/hospital-owner/branches">
              View Branches
            </Button>
          </>
        )}
        {section(
          'Bed Occupancy',
          monitoring ? (
            <>
              <Typography>OPD waiting: {monitoring.opd.waiting}</Typography>
              <Typography>In consultation: {monitoring.opd.inConsultation}</Typography>
              <Typography>Completed today: {monitoring.opd.completedToday}</Typography>
              <Typography>Active admissions: {monitoring.ipd.activeAdmissions}</Typography>
            </>
          ) : (
            missing()
          )
        )}
        {section(
          'Branch Onboarding',
          <Box sx={{ overflowX: 'auto' }}>
            <Button component={Link} to="/hospital-owner/admins">Hospital Admin Invitations</Button>
            <OwnerTable statusColumn={1} size="small">
              <TableHead>
                <TableRow>
                  {['Branch', 'Status', 'Visits', 'Revenue'].map((label) => (
                    <TableCell key={label}>{label}</TableCell>
                  ))}
                </TableRow>
              </TableHead>
              <TableBody>
                {(data?.branchSummaries || []).map((row) => (
                  <TableRow key={row.branchId}>
                    <TableCell>{row.branchName}</TableCell>
                    <TableCell>{row.status}</TableCell>
                    <TableCell>{row.visitsConsumed}</TableCell>
                    <TableCell>{row.revenue}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </OwnerTable>
            {!data?.branchSummaries?.length && missing()}
          </Box>
        )}
        {section(
          'Revenue',
          data ? (
            <>
              <Typography>
                Total revenue: {data.currencyCode} {data.totalRevenue}
              </Typography>
              <Button component={Link} to="/hospital-owner/reports">
                View Revenue Reports
              </Button>
            </>
          ) : (
            missing()
          )
        )}
        {section(
          'Upcoming Expiry',
          <>
            <Typography>
              {data
                ? `${data.activeSubscriptions} active / ${data.pendingSubscriptions} pending`
                : 'Live subscription health is unavailable.'}
            </Typography>
            <Button component={Link} to="/hospital-owner/subscriptions">
              View Subscription Monitor
            </Button>
          </>
        )}
        {section(
          'Patient Growth',
          <Stack spacing={1}>
            <Typography variant="body2" color="text.secondary">Historical patient trends are shown only when available from connected backend data.</Typography>
            <Button component={Link} to="/hospital-owner/reports">View Patient Growth</Button>
          </Stack>
        )}
      </Box>
    </DashboardContent>
  );
}
