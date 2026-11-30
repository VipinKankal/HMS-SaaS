import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Box,
  Card,
  Alert,
  Stack,
  Button,
  Drawer,
  TextField,
  Typography,
  Breadcrumbs,
  LinearProgress,
} from '@mui/material';

import { DashboardContent } from '../../../../layouts/dashboard';
import { ownerBackendApi } from '../../services/ownerBackendApi';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { requireOwner, ownerErrorMessage } from '../../services/ownerPortalClient';

export function DoctorMonitoringPage() {
  const { api, identity } = useOwnerRuntime();
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState(null);
  const query = useQuery({
    queryKey: ['owner-doctors', identity?.organizationId],
    queryFn: () => {
      requireOwner(identity);
      return ownerBackendApi.doctors(api);
    },
  });
  const doctors = query.data?.doctors || [];
  const rows = doctors.filter((doctor) =>
    [doctor.name, doctor.email, doctor.specialization]
      .join(' ')
      .toLowerCase()
      .includes(search.trim().toLowerCase())
  );
  const selected = !query.isError && doctors.find((doctor) => doctor.doctorId === selectedId);
  return (
    <DashboardContent>
      <Breadcrumbs sx={{ mb: 2 }}>
        <Typography component={Link} to="/hospital-owner" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">Doctor Monitoring</Typography>
      </Breadcrumbs>
      <Stack direction="row" justifyContent="space-between">
        <Typography variant="h4">Doctor Monitoring</Typography>
        <Button disabled={query.isFetching} onClick={() => query.refetch()}>
          Refresh
        </Button>
      </Stack>
      <Typography color="text.secondary">
        Live organization doctor directory and workload. Today uses UTC.
      </Typography>
      {query.isFetching && <LinearProgress aria-label="Loading doctors" sx={{ my: 2 }} />}
      {query.isError ? (
        <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
          {ownerErrorMessage(query.error)}
        </Alert>
      ) : query.data ? (
        <>
          <Typography variant="body2" color="text.secondary">
            As of {new Date(query.data.asOf).toLocaleString()}
          </Typography>
          <Stack direction="row" gap={2} flexWrap="wrap" sx={{ my: 3 }}>
            {[
              ['Total doctors', doctors.length],
              ['Active doctors', doctors.filter((item) => item.status === 'ACTIVE').length],
              [
                'Completed visits today',
                doctors.reduce((sum, item) => sum + item.completedToday, 0),
              ],
            ].map(([label, value]) => (
              <Card key={label} sx={{ p: 2, minWidth: 160 }}>
                <Typography color="text.secondary">{label}</Typography>
                <Typography variant="h4">{value}</Typography>
              </Card>
            ))}
          </Stack>
          <TextField
            label="Search name, email or specialization"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            sx={{ mb: 2, width: { xs: 1, sm: 400 } }}
          />
          <Card sx={{ p: 2 }}>
            {!rows.length && (
              <Typography>
                {doctors.length
                  ? 'No doctors match your search.'
                  : 'No doctors found in your organization.'}
              </Typography>
            )}
            {rows.map((doctor) => (
              <Box
                key={doctor.doctorId}
                sx={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  gap: 2,
                  py: 2,
                  borderBottom: '1px dashed',
                  borderColor: 'divider',
                }}
              >
                <Box>
                  <Typography>
                    {doctor.name} · {doctor.specialization || 'Specialization unavailable'} ·{' '}
                    {doctor.status}
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    {doctor.completedToday} completed today · {doctor.openQueueToday} in queue today
                    · {doctor.activeAdmissions} active admissions
                  </Typography>
                </Box>
                <Button
                  onClick={() => setSelectedId(doctor.doctorId)}
                  aria-label={`Details for ${doctor.name}`}
                >
                  Details
                </Button>
              </Box>
            ))}
          </Card>
        </>
      ) : (
        !query.isPending && <Alert severity="info">No doctor data returned.</Alert>
      )}
      <Drawer anchor="right" open={!!selected} onClose={() => setSelectedId(null)}>
        <Box sx={{ width: { xs: '100vw', sm: 360 }, p: 3 }}>
          {selected && (
            <>
              <Button onClick={() => setSelectedId(null)}>Close details</Button>
              <Typography variant="h6">{selected.name}</Typography>
              <Typography>{selected.specialization || 'Specialization unavailable'}</Typography>
              <Typography>{selected.qualification || 'Qualification unavailable'}</Typography>
              <Typography>{selected.email || 'Email unavailable'}</Typography>
              <Typography>Status: {selected.status}</Typography>
              <Stack spacing={1} sx={{ my: 2 }}>
                {[
                  ['Appointments today', selected.appointmentsToday],
                  ['Open queue today', selected.openQueueToday],
                  ['Completed visits today', selected.completedToday],
                  ['Completed visits (30 days)', selected.completedVisits30d],
                  ['Active admissions', selected.activeAdmissions],
                ].map(([label, value]) => (
                  <Typography key={label}>
                    {label}: {value}
                  </Typography>
                ))}
              </Stack>
              <Button component={Link} to="/hospital-owner/doctor-fees">
                View Doctor Fee Pricing
              </Button>
            </>
          )}
        </Box>
      </Drawer>
    </DashboardContent>
  );
}
