import { useState, useEffect } from 'react';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Typography from '@mui/material/Typography';

import { apiFetch } from 'src/services/apiClient';
import { DashboardContent } from 'src/layouts/dashboard';

import { Iconify } from 'src/components/iconify';

function BranchRegistrationSuccessPage() {
  const navigate = useNavigate();
  const { branchId } = useParams();
  const [search] = useSearchParams();
  const hospitalId = search.get('hospitalId');
  const [record, setRecord] = useState({ loading: true, error: '', organization: null, branch: null });

  useEffect(() => {
    if (!hospitalId || !branchId) {
      setRecord({ loading: false, error: 'The branch registration details are missing.', organization: null, branch: null });
      return undefined;
    }
    let active = true;
    Promise.all([apiFetch(`/api/v1/organizations/${hospitalId}`), apiFetch(`/api/v1/branches/${branchId}`)])
      .then(async ([organizationResponse, branchResponse]) => {
        const [organizationBody, branchBody] = await Promise.all([
          organizationResponse.json().catch(() => ({})),
          branchResponse.json().catch(() => ({})),
        ]);
        if (!organizationResponse.ok || !branchResponse.ok) {
          throw new Error(organizationBody.message || branchBody.message || 'Unable to load the registered branch.');
        }
        if (active) setRecord({ loading: false, error: '', organization: organizationBody.data, branch: branchBody.data });
      })
      .catch((error) => {
        if (active) setRecord({ loading: false, error: error.message || 'Unable to load the registered branch.', organization: null, branch: null });
      });
    return () => { active = false; };
  }, [branchId, hospitalId]);

  if (record.loading) {
    return <DashboardContent maxWidth="sm"><Card sx={{ p: 4 }}><Typography>Loading branch registrationâ€¦</Typography></Card></DashboardContent>;
  }
  if (record.error || !record.organization || !record.branch) {
    return <DashboardContent maxWidth="sm"><Card sx={{ p: 3 }}><Alert severity="error">{record.error || 'Branch registration not found.'}</Alert><Button sx={{ mt: 2 }} variant="contained" onClick={() => navigate('/super-admin/branch-setup')}>Close</Button></Card></DashboardContent>;
  }

  return (
    <DashboardContent maxWidth="sm">
      <Card sx={{ p: 4, textAlign: 'center' }}>
        <Iconify icon="solar:check-circle-bold" width={72} sx={{ color: 'success.main' }} />
        <Typography variant="h4" sx={{ mt: 2 }}>Branch Registration Successful!</Typography>
        <Box sx={{ mt: 3, textAlign: 'left', display: 'grid', gap: 1 }}>
          <Typography><strong>Hospital:</strong> {record.organization.name}</Typography>
          <Typography><strong>Branch:</strong> {record.branch.name} ({record.branch.code || 'Code pending'})</Typography>
          <Typography><strong>Registration status:</strong> {record.branch.status}</Typography>
          <Typography><strong>Setup status:</strong> Pending approval</Typography>
          <Typography><strong>Owner invitation:</strong> Sent from the onboarding workflow</Typography>
        </Box>
        <Stack direction="row" justifyContent="center" spacing={2} sx={{ mt: 4 }}>
          <Button variant="contained" onClick={() => navigate('/super-admin/branch-setup')}>Close</Button>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { BranchRegistrationSuccessPage };
