import './staff.css';
import { useQuery } from '@tanstack/react-query';
import { Alert, Button, Card, Chip, CircularProgress, MenuItem, Pagination, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from '@mui/material';
import { Link } from 'react-router-dom';
import { useState } from 'react';
import { AdminPage, StatusChip } from '../../components/AdminPage';
import { useAdmin } from '../../components/AdminContext';
import { listStaff } from './staffService';

export default function StaffListPage() {
  const { api, branch } = useAdmin();
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const size = 20;
  const result = useQuery({
    queryKey: ['hospital-admin', 'staff', branch?.id, query, status, page],
    queryFn: () => listStaff(api, { branchId: branch?.id, query: query || undefined, status: status || undefined, page, size }),
    enabled: Boolean(branch?.id),
  });
  const payload = result.data;
  const rows = payload?.content || [];
  return <AdminPage title="Staff Management" description="Manage staff records, access and invitations." action={<Button component={Link} to="/hospital-admin/staff/add" variant="contained">Add staff</Button>}>
    <div className="staff-page">
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} className="staff-toolbar">
        <TextField size="small" label="Search staff" value={query} onChange={(event) => { setQuery(event.target.value); setPage(0); }} />
        <TextField select size="small" label="Employment status" value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }} sx={{ minWidth: 180 }}>
          <MenuItem value="">All statuses</MenuItem><MenuItem value="ACTIVE">Active</MenuItem><MenuItem value="INACTIVE">Inactive</MenuItem>
        </TextField>
      </Stack>
      {payload && <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>{payload.totalElements} staff records · Page {payload.totalPages ? page + 1 : 0} of {payload.totalPages}</Typography>}
      <Card className="staff-table-wrap">{result.isPending ? <CircularProgress sx={{ m: 3 }} /> : result.isError ? <Alert severity="error">{result.error.message}</Alert> : rows.length === 0 ? <Typography sx={{ p: 3 }}>No staff records found.</Typography> : <Table><TableHead><TableRow><TableCell>Staff</TableCell><TableCell>Role</TableCell><TableCell>Employment</TableCell><TableCell>Account</TableCell><TableCell>Invitation</TableCell><TableCell /></TableRow></TableHead><TableBody>{rows.map((row) => <TableRow key={row.id}><TableCell><Typography fontWeight={600}>{row.firstName} {row.lastName}</Typography><Typography variant="caption">{row.email} · {row.employeeCode}</Typography></TableCell><TableCell>{(row.roleCodes || []).map((role) => <Chip key={role} label={role.replaceAll('_', ' ')} size="small" sx={{ mr: .5 }} />)}</TableCell><TableCell><StatusChip value={row.employmentStatus} /></TableCell><TableCell><StatusChip value={row.accountStatus} /></TableCell><TableCell><StatusChip value={row.invitationStatus || row.credentialStatus} /></TableCell><TableCell><Button component={Link} to={`/hospital-admin/staff/${row.id}`} size="small">View</Button></TableCell></TableRow>)}</TableBody></Table>}</Card>
      {payload?.totalPages > 1 && <Pagination count={payload.totalPages} page={page + 1} onChange={(_, value) => setPage(value - 1)} sx={{ mt: 2, display: 'flex', justifyContent: 'center' }} />}
    </div>
  </AdminPage>;
}
