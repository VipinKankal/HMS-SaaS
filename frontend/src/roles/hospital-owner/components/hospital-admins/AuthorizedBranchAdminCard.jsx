import { useState } from 'react';
import { Building2, ShieldCheck } from 'lucide-react';
import {
  Box,
  Card,
  Chip,
  Stack,
  Avatar,
  Button,
  Typography,
} from '@mui/material';

import { HospitalAdminDetails } from './BranchAdminCard';

function statusChip(branch) {
  if (branch.admin?.accountStatus === 'ACTIVE') return { label: 'Active', color: 'success' };
  if (branch.admin) return { label: 'Admin assigned', color: 'warning' };
  if (branch.adminInvitation) return { label: 'Invitation pending', color: 'warning' };
  return { label: 'Not assigned', color: 'default' };
}

export function AuthorizedBranchAdminCard({ hospital, branch, context, onInvite, onChange }) {
  const [detailsOpen, setDetailsOpen] = useState(false);
  const chip = statusChip(branch);
  const canInvite = branch.invitationEligible && !branch.admin && !branch.adminInvitation;
  return (
    <Card component="article" className="owner-admin-card">
      <Typography variant="h6">
        {hospital.hospitalName} · {branch.name}
      </Typography>
      <Box className="owner-admin-record-header">
        <Stack direction="row" gap={2} alignItems="center">
          <Avatar variant="rounded" sx={{ bgcolor: '#e8f5f3', color: '#168b83' }}>
            <Building2 size={22} />
          </Avatar>
          <Box>
            <Typography variant="subtitle2">Branch administrator access</Typography>
            <Typography variant="caption" color="text.secondary">
              Organization-scoped · {branch.authorizationStatus || 'Pending'}
            </Typography>
          </Box>
          <Chip size="small" label={chip.label} color={chip.color} />
        </Stack>
      </Box>
      <Typography variant="body2" color="text.secondary">
        Plan: {branch.plan || 'Not assigned'} · Authorization: {branch.authorizationStatus || 'See branch request'} · Subscription: Pending
      </Typography>
      <Box className="owner-admin-info">
        <Box>
          <Typography variant="caption" color="text.secondary">Hospital Admin</Typography>
          <Typography variant="subtitle2">{branch.admin?.name || 'Not assigned'}</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
            {branch.admin?.email || 'No administrator email assigned'}
          </Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">Admin Status</Typography>
          <Typography variant="body2">{branch.admin?.accountStatus || 'Not assigned'}</Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">Invitation Status</Typography>
          <Typography variant="body2">
            {branch.adminInvitation?.status || 'Not invited'}
          </Typography>
        </Box>
      </Box>
      <Stack direction="row" gap={1} flexWrap="wrap" alignItems="center">
        <Button startIcon={<ShieldCheck size={16} />} onClick={() => setDetailsOpen(true)}>
          View Admin
        </Button>
        {canInvite && (
          <Button variant="outlined" onClick={() => onInvite?.({ hospital, branch })}>
            Invite Hospital Admin
          </Button>
        )}
        {!canInvite && !branch.admin && !branch.adminInvitation && (
          <Typography variant="body2" color="text.secondary">
            Hospital Admin invitation will be available after Super Admin approval.
          </Typography>
        )}
      </Stack>
      <HospitalAdminDetails
        branch={detailsOpen ? {
          branchName: branch.name,
          admin: branch.admin,
          invitation: branch.adminInvitation,
        } : null}
        onClose={() => setDetailsOpen(false)}
      />
    </Card>
  );
}
