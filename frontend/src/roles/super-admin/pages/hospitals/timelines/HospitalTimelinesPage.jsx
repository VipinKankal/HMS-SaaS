import { useState, useEffect, useCallback } from 'react';
import { History, ShieldAlert, LockKeyhole } from 'lucide-react';
import {
  Box, Card, Chip, Table, Alert, Stack, TableRow,
  TableBody, TableCell, TableHead, CardHeader, Typography, CardContent, TableContainer, CircularProgress,
} from '@mui/material';

import { apiFetch } from '../../../../../services/apiClient';
import { DashboardContent } from '../../../../../layouts/dashboard';

export function HospitalTimelinesPage({ params }) {
  const hospitalId = params.hospitalId;
  const [timelines, setTimelines] = useState({ registration: [], owner: [], url: [] });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadTimelines = useCallback(async () => {
    setLoading(true);
    try {
      const res = await apiFetch(`/api/v1/super-admin/hospitals/${hospitalId}/timelines`);
      const data = await res.json();
      setTimelines(data.data || { registration: [], owner: [], url: [] });
    } catch (err) {
      setError(err.message || 'Failed to load timelines');
    } finally {
      setLoading(false);
    }
  }, [hospitalId]);

  useEffect(() => {
    loadTimelines();
  }, [loadTimelines]);

  if (loading) return <CircularProgress />;

  return (
    <DashboardContent>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h6" component="h1" gutterBottom>
          Hospital Timelines
        </Typography>
        <Typography variant="body2" color="text.secondary">
          Six operational timelines for hospital {hospitalId}
        </Typography>
      </Box>

      {error && <Alert severity="error">{error}</Alert>}

      <Stack spacing={3}>
        <Card>
          <CardHeader title="01 - Hospital Registration" startIcon={<History />} />
          <CardContent>
            {timelines.registration.length === 0 ? (
              <Typography color="text.secondary">No registration steps recorded.</Typography>
            ) : (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Step</TableCell>
                      <TableCell>Name</TableCell>
                      <TableCell>Status</TableCell>
                      <TableCell>Completed At</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {timelines.registration.map((t, i) => (
                      <TableRow key={i}>
                        <TableCell>{t.stepNumber || i + 1}</TableCell>
                        <TableCell>{t.stepName}</TableCell>
                        <TableCell>
                          <Chip label={t.status} size="small" />
                        </TableCell>
                        <TableCell>{t.completedAt ? new Date(t.completedAt).toLocaleString() : '-'}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader title="02 - Owner Account" startIcon={<ShieldAlert />} />
          <CardContent>
            {timelines.owner.length === 0 ? (
              <Typography color="text.secondary">No owner account events recorded.</Typography>
            ) : (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Action</TableCell>
                      <TableCell>Actor</TableCell>
                      <TableCell>At</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {timelines.owner.map((t, i) => (
                      <TableRow key={i}>
                        <TableCell>{t.action}</TableCell>
                        <TableCell>{t.actorId || '-'}</TableCell>
                        <TableCell>{t.createdAt ? new Date(t.createdAt).toLocaleString() : '-'}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader title="03 - Private Hospital URL" startIcon={<LockKeyhole />} />
          <CardContent>
            {timelines.url.length === 0 ? (
              <Typography color="text.secondary">No URL events recorded.</Typography>
            ) : (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Status</TableCell>
                      <TableCell>URL Slug</TableCell>
                      <TableCell>Reserved At</TableCell>
                      <TableCell>Activated At</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {timelines.url.map((t) => (
                      <TableRow key={t.status}>
                        <TableCell>
                          <Chip label={t.status} size="small" />
                        </TableCell>
                        <TableCell>{t.urlSlug || '-'}</TableCell>
                        <TableCell>{t.reservedAt ? new Date(t.reservedAt).toLocaleString() : '-'}</TableCell>
                        <TableCell>{t.activatedAt ? new Date(t.activatedAt).toLocaleString() : '-'}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </CardContent>
        </Card>
      </Stack>
    </DashboardContent>
  );
}
