import './BranchDetailsPage.css';

import { useMemo } from 'react';
import { useParams, useNavigate } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Grid from '@mui/material/Grid';
import Button from '@mui/material/Button';
import Accordion from '@mui/material/Accordion';
import Typography from '@mui/material/Typography';
import AccordionSummary from '@mui/material/AccordionSummary';
import AccordionDetails from '@mui/material/AccordionDetails';

import { _hospitals } from 'src/_mock';
import { DashboardContent } from 'src/layouts/dashboard';

import { Iconify } from 'src/components/iconify';

import { getHospitalRecord } from '../hospital-record/hospital-demo-records';

function BranchDetailsPage() {
  const { hospitalId, branchId } = useParams();
  const navigate = useNavigate();
  const hospital = _hospitals.find((item) => item.id === hospitalId);
  const branch = useMemo(
    () => hospital && getHospitalRecord(hospital).branches.find((item) => item.id === branchId),
    [branchId, hospital]
  );
  if (!hospital || !branch)
    return (
      <DashboardContent>
        <Typography>Branch not found.</Typography>
        <Button onClick={() => navigate(`/super-admin/hospitals/${hospitalId}?tab=branches`)}>
          Back to Branches
        </Button>
      </DashboardContent>
    );
  const sections = [
    [
      'Branch Profile & Location',
      [
        ['Hospital', hospital.name],
        ['Branch ID', branch.id],
        ['Branch Code', branch.code],
        ['Branch Type', branch.type],
        ['City', branch.city],
        ['State', 'State unavailable'],
        ['Bed Capacity', branch.beds],
        ['Branch Status', branch.status],
      ],
    ],
    [
      'Subscription & Usage',
      [
        ['Subscription Plan', branch.plan],
        ['Lifecycle Status', branch.lifecycle],
        ['Visits Used / Limit', branch.usage],
        ['Users Used / Limit', 'Status unavailable'],
        ['Add-ons', 'Status unavailable'],
      ],
    ],
    [
      'Hospital Admin & Readiness',
      [
        ['Assigned Admin', branch.admin],
        ['Branch Scope', branch.name],
        ['Invitation Status', 'Status unavailable'],
        ['First Successful Login', branch.lifecycle === 'ACTIVE' ? 'Completed' : 'Pending'],
        ['Initial Subscription Activation', branch.lifecycle],
      ],
    ],
    [
      'Branch Activity History',
      [['Audit History', 'No backend audit data is available in the current frontend.']],
    ],
  ];
  return (
    <DashboardContent>
      <Button onClick={() => navigate(`/super-admin/hospitals/${hospital.id}?tab=branches`)}>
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
          ['Bed Capacity', branch.beds],
          ['Plan', branch.plan],
          ['Lifecycle', branch.lifecycle.replaceAll('_', ' ')],
          ['Hospital Admin', branch.admin],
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
      {sections.map(([title, rows]) => (
        <Accordion key={title}>
          <AccordionSummary expandIcon={<Iconify icon="eva:arrow-ios-downward-fill" />}>
            <Typography variant="h6">{title}</Typography>
          </AccordionSummary>
          <AccordionDetails>
            <Box className="branch-section-grid">
              {rows.map(([label, value]) => (
                <Box key={label}>
                  <Typography variant="body2" color="text.secondary">
                    {label}
                  </Typography>
                  <Typography>{value}</Typography>
                </Box>
              ))}
            </Box>
          </AccordionDetails>
        </Accordion>
      ))}
    </DashboardContent>
  );
}
export { BranchDetailsPage };
