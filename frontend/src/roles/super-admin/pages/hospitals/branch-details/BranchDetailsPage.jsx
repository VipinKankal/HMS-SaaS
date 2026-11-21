import './BranchDetailsPage.css';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Grid from '@mui/material/Grid';
import Button from '@mui/material/Button';
import { useState, useEffect } from 'react';
import Typography from '@mui/material/Typography';
import { useParams, useNavigate } from 'react-router-dom';

import { apiFetch } from '../../../../../services/apiClient';
import { DashboardContent } from '../../../../../layouts/dashboard';

function BranchDetailsPage() {
  const { hospitalId, branchId } = useParams();
  const navigate = useNavigate();
  const [hospital, setHospital] = useState(null);
  const [branch, setBranch] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    Promise.all([apiFetch(`/api/v1/organizations/${hospitalId}`), apiFetch(`/api/v1/branches/${branchId}`)])
      .then(async ([hospitalResponse, branchResponse]) => {
        const [hospitalBody, branchBody] = await Promise.all([
          hospitalResponse.json().catch(() => ({})),
          branchResponse.json().catch(() => ({})),
        ]);
        if (!hospitalResponse.ok || !branchResponse.ok) {
          throw new Error(hospitalBody.message || branchBody.message || 'Unable to load branch details.');
        }
        if (branchBody.data?.organizationId !== hospitalId) {
          throw new Error('This branch does not belong to the selected hospital.');
        }
        if (active) {
          setHospital(hospitalBody.data);
          setBranch(branchBody.data);
          setError('');
        }
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Unable to load branch details.');
      });
    return () => {
      active = false;
    };
  }, [branchId, hospitalId]);

  if (error || !hospital || !branch)
    return (
      <DashboardContent>
        <Typography>{error || 'Loading branch details...'}</Typography>
        <Button onClick={() => navigate('/super-admin/hospitals')}>Back to All Hospitals</Button>
      </DashboardContent>
    );

  return (
    <DashboardContent>
      <Button onClick={() => navigate(`/super-admin/hospitals/${hospitalId}?tab=branches`)}>
        ← Back to Branches
      </Button>
      <Box className="branch-detail-header">
        <Box>
          <Typography variant="h4">{branch.name}</Typography>
          <Typography color="text.secondary">
            {hospital.name} · {branch.code}
          </Typography>
        </Box>
        <Chip
          label={branch.status.replaceAll('_', ' ')}
          color={branch.status === 'ACTIVE' ? 'success' : 'warning'}
        />
      </Box>
      <Grid container spacing={2} sx={{ mb: 3 }}>
        {[
          ['Phone', branch.phone || 'Not provided'],
          ['Email', branch.email || 'Not provided'],
          ['Address', branch.addressLine1 || 'Not provided'],
          ['Timezone', branch.timezone || 'Not provided'],
        ].map(([label, value]) => (
          <Grid key={label} size={{ xs: 6, md: 3 }}>
            <Card className="branch-mini-card">
              <Typography variant="body2" color="text.secondary">
                {label}
              </Typography>
              <Typography variant="subtitle1">{value}</Typography>
            </Card>
          </Grid>
        ))}
      </Grid>
    </DashboardContent>
  );
}
export { BranchDetailsPage };
