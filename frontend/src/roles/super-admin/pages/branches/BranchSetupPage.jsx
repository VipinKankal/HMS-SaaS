import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Table from '@mui/material/Table';
import Button from '@mui/material/Button';
import { useState, useEffect } from 'react';
import TableRow from '@mui/material/TableRow';
import { useNavigate } from 'react-router-dom';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import TablePagination from '@mui/material/TablePagination';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';

let branches = [];

function BranchSetupPage() {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(5);
  const [result, setResult] = useState({ content: [], totalElements: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const timer = setTimeout(() => { setPage(0); setQuery(search.trim()); }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  useEffect(() => {
    let active = true;
    const load = async () => {
      setLoading(true);
      setError('');
      try {
        const params = new URLSearchParams({ page: String(page), size: String(size), search: query });
        const response = await apiFetch(`/api/v1/super-admin/hospital-registrations/pending-branch-setup?${params}`);
        const body = await response.json().catch(() => ({}));
        if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to load hospitals.');
        if (active) {
          setResult(body.data);
          branches = body.data.content;
        }
      } catch (failure) {
        if (active) setError(failure.message || 'Unable to load hospitals.');
      } finally {
        if (active) setLoading(false);
      }
    };
    load();
    return () => { active = false; };
  }, [page, size, query, reloadKey]);

  return (
    <DashboardContent>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h4">Hospital Branches</Typography>
        <TextField fullWidth size="small" sx={{ mt: 2, maxWidth: 520 }}
          placeholder="Search hospital name, code or city..." value={search}
          onChange={(event) => setSearch(event.target.value)} />
      </Box>
      {loading && <Typography color="text.secondary">Loading hospitals...</Typography>}
      {error && <Box><Typography color="error">{error}</Typography>
        <Button onClick={() => setReloadKey((value) => value + 1)}>Retry</Button></Box>}
      {!loading && !error && <Card>
        <Table>
          <TableHead><TableRow>
            <TableCell>Hospital Name</TableCell><TableCell>City</TableCell>
            <TableCell>Hospital Type</TableCell><TableCell>Status</TableCell><TableCell />
          </TableRow></TableHead>
          <TableBody>
            {result.content.map((hospital) => <TableRow key={hospital.id}>
              <TableCell>{hospital.name}</TableCell>
              <TableCell>{hospital.city || '-'}</TableCell>
              <TableCell>{hospital.hospitalType || '-'}</TableCell>
              <TableCell>Pending Setup</TableCell>
              <TableCell align="right"><Button size="small" onClick={() => navigate(
                `/super-admin/branch-setup/register?hospitalId=${encodeURIComponent(hospital.id)}`
              )}>Continue Setup</Button></TableCell>
            </TableRow>)}
            {!result.content.length && <TableRow><TableCell colSpan={5} align="center">No pending hospitals found</TableCell></TableRow>}
          </TableBody>
        </Table>
        <TablePagination component="div" page={page} count={result.totalElements} rowsPerPage={size}
          rowsPerPageOptions={[5, 10, 25]} onPageChange={(_, nextPage) => setPage(nextPage)}
          onRowsPerPageChange={(event) => { setSize(Number(event.target.value)); setPage(0); }} />
      </Card>}
    </DashboardContent>
  );
}

export { branches, BranchSetupPage };
