import { Link } from 'react-router-dom';
import { useState, useEffect } from 'react';
import {
  Box,
  Card,
  Alert,
  Table,
  Button,
  TableRow,
  TableBody,
  TableCell,
  TableHead,
  Typography,
  TableContainer,
} from '@mui/material';

import { hasSessionPermission } from '../../../../services/sessionManager.js';
import { fetchConsultationRefundReport } from '../../services/api/ownerRefundApi.js';

function formatDate(value) {
  return value ? new Date(value).toLocaleString() : '—';
}

function formatMoney(value, currencyCode) {
  if (value == null) return '—';
  return new Intl.NumberFormat(undefined, {
    style: 'currency',
    currency: currencyCode || 'INR',
  }).format(Number(value));
}

export default function OwnerRefundHistoryPage() {
  const canView = hasSessionPermission('HOSPITAL_OWNER', 'PATIENT_REFUND_VIEW');
  const [page, setPage] = useState(0);
  const [refreshKey, setRefreshKey] = useState(0);
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!canView) return undefined;
    let active = true;
    setLoading(true);
    setError('');
    fetchConsultationRefundReport({ page, size: 50 })
      .then((result) => {
        if (active) setReport(result);
      })
      .catch((requestError) => {
        if (active) setError(requestError.message || 'Refund history could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [canView, page, refreshKey]);

  if (!canView) {
    return (
      <Box component="main" aria-label="Consultation refund history" sx={{ p: 3 }}>
        <Alert severity="error">Refund history access is not available for this account.</Alert>
      </Box>
    );
  }

  return (
    <Box component="main" aria-label="Consultation refund history" sx={{ p: 3 }}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', gap: 2, mb: 3 }}>
        <Box>
          <Typography variant="h4">Consultation refund history</Typography>
          <Typography color="text.secondary">
            Read-only refund activity for the currently authorized branch.
          </Typography>
        </Box>
        <Box sx={{ display: 'flex', gap: 1, alignItems: 'flex-start' }}>
          <Button component={Link} to="/hospital-owner">Owner workspace</Button>
          <Button onClick={() => setRefreshKey((key) => key + 1)} disabled={loading}>
            Refresh
          </Button>
        </Box>
      </Box>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
      <Card>
        <TableContainer sx={{ overflowX: 'auto' }}>
          <Table aria-label="Consultation refund report" size="small">
            <TableHead>
              <TableRow>
                <TableCell>Branch / appointment / patient</TableCell>
                <TableCell>Refund</TableCell>
                <TableCell>Original payment</TableCell>
                <TableCell>Requested</TableCell>
                <TableCell>Approved</TableCell>
                <TableCell>Processed</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {(report?.content || []).map((refund) => (
                <TableRow key={refund.refundId}>
                  <TableCell>
                    <strong>{refund.branchName || '—'}</strong>
                    <br />
                    {refund.appointmentNumber || 'Appointment'}
                    <br />
                    {refund.patientName || '—'} ({refund.patientUhid || 'No UHID'})
                    <br />
                    {formatDate(refund.appointmentAt)}
                  </TableCell>
                  <TableCell>
                    <strong>{formatMoney(refund.refundAmount, refund.currencyCode)}</strong>
                    <br />
                    {refund.status}
                    <br />
                    {refund.refundMethod || '—'} · {refund.reason || 'No reason provided'}
                    <br />
                    Refund receipt: {refund.refundReceiptNumber || 'Not issued'}
                  </TableCell>
                  <TableCell>
                    {formatMoney(refund.paymentAmount, refund.currencyCode)} · {refund.paymentMethod || '—'}
                    <br />
                    Receipt: {refund.originalReceiptNumber || '—'}
                    <br />
                    Reference: {refund.paymentReference || '—'}
                    <br />
                    {formatDate(refund.paidAt)}
                  </TableCell>
                  <TableCell>
                    {refund.requestedBy || '—'}
                    <br />
                    {formatDate(refund.requestedAt)}
                  </TableCell>
                  <TableCell>
                    {refund.approvedBy || '—'}
                    <br />
                    {formatDate(refund.approvedAt)}
                  </TableCell>
                  <TableCell>
                    {refund.processedBy || '—'}
                    <br />
                    {formatDate(refund.processedAt)}
                    <br />
                    {refund.executionMethod || '—'} · {formatMoney(refund.executedAmount, refund.currencyCode)}
                    {refund.executionReference ? ` · ${refund.executionReference}` : ''}
                  </TableCell>
                </TableRow>
              ))}
              {!loading && !error && !report?.content?.length && (
                <TableRow>
                  <TableCell colSpan={6}>No consultation refunds in this branch.</TableCell>
                </TableRow>
              )}
              {loading && (
                <TableRow>
                  <TableCell colSpan={6}>Loading refund history…</TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>
        <Box sx={{ display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: 2, p: 2 }}>
          <Typography variant="body2">
            Page {page + 1} of {Math.max(report?.totalPages || 0, 1)}
          </Typography>
          <Button
            onClick={() => setPage((value) => Math.max(value - 1, 0))}
            disabled={page === 0 || loading}
          >
            Previous
          </Button>
          <Button
            onClick={() => setPage((value) => value + 1)}
            disabled={loading || page + 1 >= (report?.totalPages || 0)}
          >
            Next
          </Button>
        </Box>
      </Card>
    </Box>
  );
}
