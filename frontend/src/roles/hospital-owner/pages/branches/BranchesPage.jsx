import './BranchesPage.css';

import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Box, Card, Chip, Grid, Alert, Button, Typography, Breadcrumbs, LinearProgress } from '@mui/material';

import { DashboardContent } from '../../../../layouts/dashboard';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { unwrapOwnerResponse } from '../../services/ownerPortalClient';
import { usePageSearch } from '../../../../components/search/PageSearchContext';

function BranchesPage() {
  const { api, identity } = useOwnerRuntime();
  const { query: search } = usePageSearch();
  const query = useQuery({
    queryKey: ['owner-branches', identity?.organizationId],
    queryFn: async () => unwrapOwnerResponse(await api.get('/api/v1/branches', {
      params: { organizationId: identity.organizationId, size: 100 },
    })),
    enabled: Boolean(api && identity?.organizationId),
  });
  const branches = (query.data?.content || []).filter((branch) =>
    `${branch.name} ${branch.code} ${branch.city}`.toLowerCase().includes(search.toLowerCase())
  );
  return <DashboardContent>
    <Breadcrumbs sx={{ mb: 2 }}><Typography component={Link} to="/hospital-owner" variant="body2">Hospital Owner</Typography><Typography variant="body2">All Branches</Typography></Breadcrumbs>
    <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 3 }}><Box><Typography variant="h4">All Branches</Typography><Typography color="text.secondary">Live branch records for your organization</Typography></Box><Button component={Link} to="/hospital-owner/create-branch" variant="contained">Create New Branch</Button></Box>
    {query.isPending && <LinearProgress />}
    {query.isError && <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>{query.error.message || 'Unable to load branches.'}</Alert>}
    {!query.isPending && !query.isError && <Grid container spacing={2}>{branches.map((branch) => <Grid key={branch.id} size={{ xs: 12, md: 6 }}><Card className="owner-branch-summary"><Box sx={{ display: 'flex', justifyContent: 'space-between', gap: 2 }}><Box><Typography variant="h6">{branch.name}</Typography><Typography color="text.secondary">{branch.code} · {branch.city || 'Location not set'}</Typography></Box><Chip label={branch.status} color={branch.status === 'ACTIVE' ? 'success' : 'warning'} size="small" /></Box><Typography variant="body2" sx={{ mt: 2 }}>{branch.email || 'No email'} · {branch.phone || 'No phone'}</Typography><Button component={Link} to={`/hospital-owner/organization/branches/${encodeURIComponent(branch.id)}`} sx={{ mt: 1 }}>View details</Button></Card></Grid>)}</Grid>}
    {!query.isPending && !query.isError && !branches.length && <Card sx={{ p: 4, textAlign: 'center' }}><Typography variant="h6">No branches found</Typography><Typography color="text.secondary">Create a branch request to begin onboarding.</Typography></Card>}
  </DashboardContent>;
}


export { BranchesPage };
