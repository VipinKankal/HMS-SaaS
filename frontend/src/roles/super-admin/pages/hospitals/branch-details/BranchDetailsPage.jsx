import './BranchDetailsPage.css';

import { useState, useEffect } from 'react';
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
import Dialog from '@mui/material/Dialog';
import DialogTitle from '@mui/material/DialogTitle';
import DialogContent from '@mui/material/DialogContent';
import DialogActions from '@mui/material/DialogActions';

import { apiFetch } from 'src/services/apiClient';
import { DashboardContent } from 'src/layouts/dashboard';

import { Iconify } from 'src/components/iconify';

function BranchDetailsPage() {
  const { hospitalId, branchId } = useParams();
  const navigate = useNavigate();
  const [hospital, setHospital] = useState(null);
  const [branch, setBranch] = useState(null);
  const [persistedInvitation, setPersistedInvitation] = useState(null);
  const [invitationError, setInvitationError] = useState('');
  const [inviteDialog, setInviteDialog] = useState(false);

  useEffect(() => {
    let active = true;
    apiFetch(`/api/v1/organizations/${hospitalId}`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Unable to load hospital.');
        if (active) setHospital(body.data);
      })
      .catch((error) => { if (active) console.error('Failed to load hospital:', error); });
    return () => { active = false; };
  }, [hospitalId]);

  useEffect(() => {
    if (!hospital || !branchId) return;
    const foundBranch = hospital.registeredBranches?.find((item) => item.id === branchId);
    if (active) setBranch(foundBranch || null);
  }, [hospitalId, branchId]);

  const openInviteDialog = () => {
    setInviteDialog(true);
  };

  const sendInvitation = async () => {
    try {
      const response = await apiFetch('/api/v1/invitations', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ organizationId: hospital.id, email: hospital.ownerEmail, roleCode: 'HOSPITAL_OWNER' }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to send owner invitation.');
      setPersistedInvitation(body.data);
      setInvitationError('');
      setInviteDialog(false);
    } catch (error) { setInvitationError(error.message); }
  };

  if (!hospital)
    return (
      <DashboardContent>
        <Typography>Hospital not found.</Typography>
        <Button onClick={() => navigate('/super-admin/hospitals')}>Back to All Hospitals</Button>
      </DashboardContent>
    );

  if (!branch)
    return (
      <DashboardContent>
        <Typography>Branch not found.</Typography>
        <Button onClick={() => navigate(`/super-admin/hospitals/${hospitalId}?tab=branches`)}>
          Back to Branches
        </Button>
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
      <Dialog open={inviteDialog} onClose={() => setInviteDialog(false)} fullWidth maxWidth="sm">
        <DialogTitle>Send Owner Invitation?</DialogTitle>
        <DialogContent>
          This sends a persisted invitation for {hospital.ownerEmail}. The recipient receives the secure, single-use link by email.
          {invitationError && <Typography color="error" variant="body2" sx={{ mt: 1 }}>{invitationError}</Typography>}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setInviteDialog(false)}>Cancel</Button>
          <Button variant="contained" onClick={sendInvitation}>Send Invitation</Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}
export { BranchDetailsPage };
