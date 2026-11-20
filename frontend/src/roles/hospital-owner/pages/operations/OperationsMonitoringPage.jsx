import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Box,
  Card,
  Alert,
  Stack,
  Button,
  MenuItem,
  TextField,
  Typography,
  Breadcrumbs,
  LinearProgress,
} from '@mui/material';

import { DashboardContent } from '../../../../layouts/dashboard';
import { ownerBackendApi } from '../../services/ownerBackendApi';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { requireOwner, ownerErrorMessage } from '../../services/ownerPortalClient';

export function OperationsMonitoringPage() {
  const { api, identity } = useOwnerRuntime();
  const [branch, setBranch] = useState('ALL');
  const [params] = useSearchParams();
  const branches = useQuery({
    queryKey: ['owner-dashboard', identity?.organizationId],
    queryFn: () => {
      requireOwner(identity);
      return ownerBackendApi.dashboard(api);
    },
  });
  const query = useQuery({
    queryKey: ['owner-operations', identity?.organizationId, branch],
    queryFn: () => {
      requireOwner(identity);
      return ownerBackendApi.operations(api, branch === 'ALL' ? undefined : { branchId: branch });
    },
  });
  const data = query.data;
  const metrics = data
    ? [
        ['Registered today', data.opd.registered],
        ['Waiting today', data.opd.waiting],
        ['In consultation today', data.opd.inConsultation],
        ['Completed today', data.opd.completedToday],
        ['Cancelled today', data.opd.cancelledToday],
        ['Open queue today', data.opd.openQueue],
        ['Admitted today', data.ipd.admittedToday],
        ['Discharged today', data.ipd.dischargedToday],
        ['Active admissions', data.ipd.activeAdmissions],
        ['Total beds', data.ipd.totalBeds],
        ['Occupied beds', data.ipd.occupiedBeds],
        ['Available beds', data.ipd.availableBeds],
        ['Bed occupancy', `${data.ipd.occupancyPercent}%`],
      ]
    : [];
  return (
    <DashboardContent>
      <Breadcrumbs sx={{ mb: 2 }}>
        <Typography component={Link} to="/hospital-owner" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">OPD & IPD Monitoring</Typography>
      </Breadcrumbs>
      <Stack direction="row" justifyContent="space-between" flexWrap="wrap" gap={2}>
        <Box>
          <Typography variant="h4">OPD & IPD Monitoring</Typography>
          <Typography color="text.secondary">
            Live read-only operational summary. Today uses UTC.
          </Typography>
        </Box>
        <Stack direction="row" gap={1}>
          <TextField
            select
            label="Branch"
            size="small"
            value={branch}
            onChange={(event) => setBranch(event.target.value)}
            sx={{ minWidth: 180 }}
          >
            <MenuItem value="ALL">All branches</MenuItem>
            {(branches.data?.branchSummaries || []).map((item) => (
              <MenuItem key={item.branchId} value={item.branchId}>
                {item.branchName}
              </MenuItem>
            ))}
          </TextField>
          <Button disabled={query.isFetching} onClick={() => query.refetch()}>
            Refresh
          </Button>
        </Stack>
      </Stack>
      {branches.isPending && <Typography role="status">Loading branch filters...</Typography>}
      {branches.isError && (
        <Alert
          severity="warning"
          action={<Button onClick={() => branches.refetch()}>Retry</Button>}
        >
          Branch filters unavailable: {ownerErrorMessage(branches.error)}
        </Alert>
      )}
      {query.isFetching && <LinearProgress aria-label="Loading operations" sx={{ my: 2 }} />}
      {query.isError ? (
        <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
          {ownerErrorMessage(query.error)}
        </Alert>
      ) : data ? (
        <>
          <Typography variant="body2" color="text.secondary" sx={{ mt: 2 }}>
            As of {new Date(data.asOf).toLocaleString()}
          </Typography>
          <Stack direction="row" gap={2} flexWrap="wrap" sx={{ my: 3 }}>
            {metrics.map(([label, value]) => (
              <Card key={label} sx={{ p: 2, minWidth: 160 }}>
                <Typography color="text.secondary">{label}</Typography>
                <Typography variant="h4">{value}</Typography>
              </Card>
            ))}
          </Stack>
          {params.get('section') === 'details' && (
            <Alert severity="info" sx={{ mb: 2 }}>
              Current queue: {data.opd.openQueue}. Active admissions: {data.ipd.activeAdmissions}.
              Available beds: {data.ipd.availableBeds}.
            </Alert>
          )}
          {[
            ['Recent OPD visits', data.opd.recentVisits, 'visitId', 'visitNumber', 'createdAt'],
            [
              'Recent active admissions',
              data.ipd.recentAdmissions,
              'admissionId',
              'admissionNumber',
              'admittedAt',
            ],
          ].map(([title, rows, id, number, date]) => (
            <Card key={title} sx={{ p: 2, mb: 2 }}>
              <Typography variant="h6">{title}</Typography>
              <Typography variant="body2" color="text.secondary">
                Up to 10 records for the selected scope.
              </Typography>
              {!rows.length && (
                <Typography sx={{ py: 2 }}>No {title.toLowerCase()} found.</Typography>
              )}
              {rows.map((row) => (
                <Box
                  key={row[id]}
                  sx={{ py: 2, borderBottom: '1px dashed', borderColor: 'divider' }}
                >
                  <Typography>
                    {row[number]} · {row.patientName || 'Patient name unavailable'} · {row.status}
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    UHID: {row.patientUhid || 'Unavailable'} · Doctor:{' '}
                    {row.doctorName || 'Unassigned'} ·{' '}
                    {row[date] ? new Date(row[date]).toLocaleString() : 'Date unavailable'}
                  </Typography>
                  {row.completedAt && (
                    <Typography variant="body2">
                      Completed: {new Date(row.completedAt).toLocaleString()}
                    </Typography>
                  )}
                  {row.dischargeAt && (
                    <Typography variant="body2">
                      Discharged: {new Date(row.dischargeAt).toLocaleString()}
                    </Typography>
                  )}
                </Box>
              ))}
            </Card>
          ))}
        </>
      ) : (
        !query.isPending && <Alert severity="info">No operational data returned.</Alert>
      )}
    </DashboardContent>
  );
}
