import { Mail } from 'lucide-react';
import { useState, useEffect, useCallback } from 'react';
import {
  Box, Card, Chip, Table, Alert, Stack, Button, TableRow, TableBody,
  TableCell, TableHead, TextField, CardHeader, Typography, CardContent, TableContainer, CircularProgress,
} from '@mui/material';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';

export function EmailOutboxPage() {
  const [emails, setEmails] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [correlationId, setCorrelationId] = useState('');

  const loadEmails = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (correlationId) params.set('correlationId', correlationId);
      const query = params.toString() ? `?${params.toString()}` : '';
      const res = await apiFetch(`/api/v1/super-admin/emails${query}`);
      const data = await res.json();
      setEmails((data.data && data.data.emails) || []);
    } catch (err) {
      setError(err.message || 'Failed to load emails');
    } finally {
      setLoading(false);
    }
  }, [correlationId]);

  useEffect(() => {
    loadEmails();
  }, [loadEmails]);

  if (loading) return <CircularProgress />;

  return (
    <DashboardContent>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h6" component="h1" gutterBottom>
          Email Outbox
        </Typography>
        <Typography variant="body2" color="text.secondary">
          Email delivery queue and status
        </Typography>
      </Box>

      {error && <Alert severity="error">{error}</Alert>}

      <Stack spacing={2}>
        <Card>
          <CardContent sx={{ py: 2 }}>
            <Stack direction="row" spacing={2} sx={{ flexWrap: 'wrap' }}>
              <TextField
                label="Correlation ID"
                value={correlationId}
                onChange={(e) => setCorrelationId(e.target.value)}
                size="small"
              />
              <Button variant="contained" onClick={loadEmails} startIcon={<Mail />}>
                Filter
              </Button>
            </Stack>
          </CardContent>
        </Card>

        <Card>
          <CardHeader title="Email Delivery Records" startIcon={<Mail />} />
          <CardContent>
            {emails.length === 0 ? (
              <Typography color="text.secondary">No emails found.</Typography>
            ) : (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Recipient</TableCell>
                      <TableCell>Template</TableCell>
                      <TableCell>Subject</TableCell>
                      <TableCell>Status</TableCell>
                      <TableCell>Scheduled At</TableCell>
                      <TableCell>Sent At</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {emails.map((e, i) => (
                      <TableRow key={i}>
                        <TableCell>{e.recipientEmail}</TableCell>
                        <TableCell>{e.templateCode}</TableCell>
                        <TableCell>{e.subject || '-'}</TableCell>
                        <TableCell>
                          <Chip label={e.status} size="small" variant={e.status === 'SENT' ? 'success' : e.status === 'FAILED' ? 'error' : 'default'} />
                        </TableCell>
                        <TableCell>{e.scheduledAt ? new Date(e.scheduledAt).toLocaleString() : '-'}</TableCell>
                        <TableCell>{e.sentAt ? new Date(e.sentAt).toLocaleString() : '-'}</TableCell>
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
