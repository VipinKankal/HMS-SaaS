import { useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';

import { Box, Card, Chip, Stack, Select, MenuItem, Typography, Breadcrumbs } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

import { loadOrganization } from '../../demo/organizationDemoService';

export function OperationsMonitoringPage() {
  const [branch, setBranch] = useState('ALL'); const [params] = useSearchParams();
  const data = useMemo(() => loadOrganization(), []); const rows = data.branches.filter((item) => branch === 'ALL' || item.id === branch);
  const metrics = rows.map((item, index) => ({ ...item, opd: 48 + index * 17, admissions: 6 + index, occupied: 18 + index * 4, beds: 30 + index * 5, pending: index % 2 }));
  const admitted = metrics.reduce((sum, item) => sum + item.occupied, 0); const beds = metrics.reduce((sum, item) => sum + item.beds, 0);
  return <DashboardContent><Breadcrumbs sx={{ mb: 2 }}><Typography component={Link} to="/hospital-owner" variant="body2">Hospital Owner</Typography><Typography variant="body2">OPD & IPD Monitoring</Typography></Breadcrumbs><Stack direction="row" justifyContent="space-between" flexWrap="wrap" gap={2}><Box><Typography variant="h4">OPD & IPD Monitoring</Typography><Typography color="text.secondary">Read-only local demo metrics · no patient, appointment, bed or discharge actions.</Typography></Box><Select value={branch} onChange={(event) => setBranch(event.target.value)} size="small"><MenuItem value="ALL">All branches</MenuItem>{data.branches.map((item) => <MenuItem key={item.id} value={item.id}>{item.name}</MenuItem>)}</Select></Stack><Stack direction="row" gap={2} flexWrap="wrap" sx={{ my: 3 }}>{[['OPD visits', metrics.reduce((sum, item) => sum + item.opd, 0)], ['IPD admissions', metrics.reduce((sum, item) => sum + item.admissions, 0)], ['Currently admitted', admitted], ['Bed occupancy', `${beds ? Math.round(admitted / beds * 100) : 0}%`], ['Pending discharges', metrics.reduce((sum, item) => sum + item.pending, 0)]].map(([label, value]) => <Card key={label} sx={{ p: 2, minWidth: 160 }}><Typography color="text.secondary">{label}</Typography><Typography variant="h4">{value}</Typography></Card>)}</Stack><Card sx={{ p: 2 }}><Typography variant="h6">Branch-wise operational summary</Typography>{metrics.map((item) => <Box key={item.id} sx={{ display: 'flex', justifyContent: 'space-between', py: 1, borderBottom: '1px dashed', borderColor: 'divider' }}><Typography>{item.name} · OPD {item.opd} · IPD {item.admissions}</Typography><Chip size="small" label={`${item.occupied}/${item.beds} beds`} color={item.occupied / item.beds > .8 ? 'warning' : 'success'} /></Box>)}</Card>{params.get('section') === 'details' && <Card sx={{ p: 2, mt: 2 }}><Typography variant="h6">Critical operational alert</Typography><Typography color="text.secondary">Demo-only alert focus. No automatic threshold, clinical approval or billing action is available.</Typography></Card>}</DashboardContent>;
}
