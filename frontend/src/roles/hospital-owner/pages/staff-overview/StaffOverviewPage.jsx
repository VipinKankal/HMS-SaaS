import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Box, Card, Alert, Stack, Button, Drawer, MenuItem, TextField, Typography, Breadcrumbs, LinearProgress } from '@mui/material';

import { DashboardContent } from '../../../../layouts/dashboard';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { ownerErrorMessage, unwrapOwnerResponse } from '../../services/ownerPortalClient';

export function StaffOverviewPage() {
  const { api, identity } = useOwnerRuntime();
  const [branchId, setBranchId] = useState('');
  const [roleCode, setRoleCode] = useState('');
  const [search, setSearch] = useState('');
  const [selected, setSelected] = useState(null);
  const branches = useQuery({
    queryKey: ['owner-branches', identity?.organizationId],
    enabled: Boolean(api && identity?.organizationId),
    queryFn: async () => unwrapOwnerResponse(await api.get('/api/v1/branches', { params: { organizationId: identity.organizationId, size: 100 } })),
  });
  const staff = useQuery({
    queryKey: ['owner-staff', identity?.organizationId, branchId, roleCode, search],
    enabled: Boolean(api && identity?.organizationId),
    queryFn: async () => unwrapOwnerResponse(await api.get('/api/v1/staff/directory', {
      params: { branchId: branchId || undefined, roleCode: roleCode || undefined, query: search.trim() || undefined, size: 100 },
    })),
  });
  const records = staff.data?.content || [];
  const roles = [...new Set(records.flatMap((record) => record.roleCodes || []))].sort();
  return <DashboardContent>
    <Breadcrumbs sx={{ mb: 2 }}><Typography component={Link} to="/hospital-owner" variant="body2">Hospital Owner</Typography><Typography variant="body2">Staff Overview</Typography></Breadcrumbs>
    <Stack direction="row" justifyContent="space-between" gap={2}><Box><Typography variant="h4">Staff Overview</Typography><Typography color="text.secondary">Live read-only staff directory for your organization.</Typography></Box><Button disabled={staff.isFetching} onClick={() => staff.refetch()}>Refresh</Button></Stack>
    <Stack direction="row" gap={2} flexWrap="wrap" sx={{ my: 3 }}>{[
      ['Visible staff', records.length],
      ['Active accounts', records.filter((record) => record.accountStatus === 'ACTIVE').length],
      ['Active employment', records.filter((record) => record.employmentStatus === 'ACTIVE').length],
    ].map(([label, value]) => <Card key={label} sx={{ p: 2, minWidth: 160 }}><Typography color="text.secondary">{label}</Typography><Typography variant="h4">{value}</Typography></Card>)}</Stack>
    <Stack direction={{ xs: 'column', md: 'row' }} gap={1} sx={{ mb: 2 }}>
      <TextField label="Search staff" value={search} onChange={(event) => setSearch(event.target.value)} />
      <TextField select label="Branch" value={branchId} onChange={(event) => setBranchId(event.target.value)} sx={{ minWidth: 200 }}><MenuItem value="">All branches</MenuItem>{(branches.data?.content || []).map((branch) => <MenuItem key={branch.id} value={branch.id}>{branch.name}</MenuItem>)}</TextField>
      <TextField select label="Role" value={roleCode} onChange={(event) => setRoleCode(event.target.value)} sx={{ minWidth: 180 }}><MenuItem value="">All roles</MenuItem>{roles.map((role) => <MenuItem key={role} value={role}>{role.replaceAll('_', ' ')}</MenuItem>)}</TextField>
    </Stack>
    {(staff.isFetching || branches.isFetching) && <LinearProgress aria-label="Loading staff" />}
    {(staff.isError || branches.isError) && <Alert severity="error" action={<Button onClick={() => { staff.refetch(); branches.refetch(); }}>Retry</Button>}>{ownerErrorMessage(staff.error || branches.error)}</Alert>}
    {!staff.isError && <Card sx={{ p: 2 }}>{records.map((record) => <Box key={record.id} sx={{ display: 'flex', justifyContent: 'space-between', gap: 2, py: 1, borderBottom: '1px dashed', borderColor: 'divider' }}><Box><Typography>{[record.firstName, record.lastName].filter(Boolean).join(' ')} · {(record.roleCodes || []).join(', ') || 'No role'}</Typography><Typography variant="body2" color="text.secondary">{record.email} · Employment {record.employmentStatus} · Account {record.accountStatus}</Typography></Box><Button onClick={() => setSelected(record)}>Details</Button></Box>)}{!staff.isPending && !records.length && <Typography color="text.secondary">No staff match the current filters.</Typography>}</Card>}
    <Drawer anchor="right" open={Boolean(selected)} onClose={() => setSelected(null)}><Box sx={{ width: { xs: '100vw', sm: 380 }, p: 3 }}>{selected && <><Typography variant="h6">{[selected.firstName, selected.lastName].filter(Boolean).join(' ')}</Typography><Typography>{selected.employeeCode || 'No employee code'}</Typography><Typography>{selected.email} · {selected.phone || 'No phone'}</Typography><Typography sx={{ mt: 2 }}>Roles: {(selected.roleCodes || []).join(', ') || 'None'}</Typography><Typography>Departments: {selected.departmentNames || 'None'}</Typography><Typography>Invitation: {selected.invitationStatus || 'Not available'}</Typography><Typography>Last login: {selected.lastLoginAt ? new Date(selected.lastLoginAt).toLocaleString() : 'Never'}</Typography></>}</Box></Drawer>
  </DashboardContent>;
}
