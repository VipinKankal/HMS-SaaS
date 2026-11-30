import './OwnerBranchDetailsPage.css';

import { useCallback } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router-dom';
import { Box, Card, Chip, Alert, Button, Typography, LinearProgress } from '@mui/material';

import { DashboardContent } from '../../../../layouts/dashboard';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';
import { BranchSetupResume } from '../../../../components/branch-setup/BranchSetupResume';
import { ownerErrorMessage, unwrapOwnerResponse } from '../../services/ownerPortalClient';

export function OwnerBranchDetailsPage() {
  const { branchId } = useParams();
  const { api, identity } = useOwnerRuntime();
  const setupRequest = useCallback(async (url, options) => {
    try {
      const response = options?.method === 'POST'
        ? await api.post(url, JSON.parse(options.body), { headers: options.headers }) : await api.get(url);
      return { ok: true, json: async () => response.data };
    } catch (failure) {
      if (!failure.response) throw failure;
      return { ok: false, json: async () => failure.response.data };
    }
  }, [api]);
  const query = useQuery({
    queryKey: ['owner-branch', identity?.organizationId, branchId],
    enabled: Boolean(api && identity?.organizationId && branchId),
    queryFn: async () => {
      const branch = unwrapOwnerResponse(await api.get('/api/v1/branches/' + encodeURIComponent(branchId)));
      if (branch.organizationId !== identity.organizationId) throw new Error('Branch does not belong to your organization.');
      return branch;
    },
  });
  const branch = query.data;
  return (
    <DashboardContent>
      <Button component={Link} to="/hospital-owner/branches" sx={{ mb: 2 }}>Back to All Branches</Button>
      {query.isPending && <LinearProgress aria-label="Loading branch" />}
      {query.isError && <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>{ownerErrorMessage(query.error)}</Alert>}
      {branch && <>
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 2, mb: 3 }}>
          <Typography variant="h4">{branch.name}</Typography>
          <Chip label={branch.status} color={branch.status === 'ACTIVE' ? 'success' : 'warning'} />
        </Box>
        <Card className="owner-branch-card">
          <Typography variant="h6">Branch Overview</Typography>
          <Box component="dl" className="owner-branch-details">
            {[
              ['Branch code', branch.code], ['Registration number', branch.registrationNumber],
              ['Email', branch.email], ['Phone', branch.phone],
              ['Address', [branch.addressLine1, branch.addressLine2].filter(Boolean).join(', ')],
              ['City', branch.city], ['State', branch.state], ['Country', branch.country],
              ['Postal code', branch.postalCode], ['Timezone', branch.timezone],
            ].map(([label, value]) => <Box key={label}>
              <Typography component="dt" color="text.secondary" variant="body2">{label}</Typography>
              <Typography component="dd" variant="body2">{value || 'Not available'}</Typography>
            </Box>)}
          </Box>
        </Card>
        {api && <BranchSetupResume branchId={branchId} request={setupRequest} />}
      </>}
    </DashboardContent>
  );
}
