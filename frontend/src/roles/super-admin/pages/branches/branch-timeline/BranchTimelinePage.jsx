import { History } from 'lucide-react';
import { useState, useEffect, useCallback } from 'react';
import {
  Box, Card, Chip, Table, Alert, TableRow, TableBody,
  TableCell, TableHead, CardHeader, Typography, CardContent, TableContainer, CircularProgress,
} from '@mui/material';

import { apiFetch } from '../../../../../services/apiClient';
import { DashboardContent } from '../../../../../layouts/dashboard';

export function BranchTimelinePage({ params }) {
  const branchId = params.branchId;
  const [timeline, setTimeline] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadTimeline = useCallback(async () => {
    setLoading(true);
    try {
      const res = await apiFetch(`/api/v1/branches/${branchId}/timeline`);
      const data = await res.json();
      setTimeline(data.data || []);
    } catch (err) {
      setError(err.message || 'Failed to load branch timeline');
    } finally {
      setLoading(false);
    }
  }, [branchId]);

  useEffect(() => {
    loadTimeline();
  }, [loadTimeline]);

  if (loading) return <CircularProgress />;

  return (
    <DashboardContent>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h6" component="h1" gutterBottom>
          Branch Setup & Approval Timeline
        </Typography>
        <Typography variant="body2" color="text.secondary">
          Timeline for branch {branchId}
        </Typography>
      </Box>

      {error && <Alert severity="error">{error}</Alert>}

      <Card>
        <CardHeader title="Branch Setup & Approval Steps" startIcon={<History />} />
        <CardContent>
          {timeline.length === 0 ? (
            <Typography color="text.secondary">No branch setup steps recorded.</Typography>
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Timeline</TableCell>
                    <TableCell>Step / Action</TableCell>
                    <TableCell>Status</TableCell>
                    <TableCell>At</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {timeline.map((t, i) => (
                    <TableRow key={i}>
                      <TableCell>{t.timeline || '04'}</TableCell>
                      <TableCell>{t.stepName || t.action || 'Step'}</TableCell>
                      <TableCell>
                        <Chip label={t.status || t.name || 'Unknown'} size="small" />
                      </TableCell>
                      <TableCell>{t.completedAt || t.createdAt ? new Date(t.completedAt || t.createdAt).toLocaleString() : '-'}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </CardContent>
      </Card>
    </DashboardContent>
  );
}
