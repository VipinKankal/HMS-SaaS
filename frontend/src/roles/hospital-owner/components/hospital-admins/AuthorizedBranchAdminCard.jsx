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

import { isPendingTaskOverdue } from 'src/roles/super-admin/services/pendingTaskRecoveryDemoService';

import { HospitalAdminDetails } from './BranchAdminCard';
import { NormalAdminReplacement } from './NormalAdminReplacement';
import { EmergencyAdminReplacement } from './EmergencyAdminReplacement';

function toAdminRecord(hospital, branch) {
  return {
    branchId: branch.branchId,
    branchName: `${hospital.hospitalName} · ${branch.name}`,
    admin: branch.admin
      ? {
          name: branch.admin.name,
          email: branch.admin.email,
          accountStatus: branch.admin.status,
          firstLoginAt: branch.admin.firstLoginAt || null,
        }
      : null,
    invitation: branch.adminInvitation
      ? {
          id: branch.adminInvitation.id,
          status: branch.adminInvitation.status,
          sentAt: branch.adminInvitation.issuedAt || branch.adminInvitation.sentAt,
        }
      : null,
    history: branch.auditHistory || [],
  };
}

function statusChip(branch) {
  if (branch.admin?.status === 'ACTIVE') return { label: 'Active', color: 'success' };
  if (branch.admin) return { label: 'Admin assigned', color: 'warning' };
  if (branch.adminInvitation) return { label: 'Invitation pending', color: 'warning' };
  return { label: 'Not assigned', color: 'default' };
}

export function AuthorizedBranchAdminCard({ hospital, branch, context, onInvite, onChange }) {
  const [detailsOpen, setDetailsOpen] = useState(false);
  const latestReplacement = branch.replacements?.at(-1);
  const latestRecovery = branch.emergencyRecoveries?.at(-1);
  const pendingTasks = (branch.pendingTaskReviews || []).filter(
    (item) => !['INVALID', 'RESOLVED'].includes(item.status)
  );
  const chip = statusChip(branch);
  const canInvite = !branch.admin && !branch.adminInvitation && !latestRecovery;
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
            <Typography variant="subtitle2">Authorized branch administrator access</Typography>
            <Typography variant="caption" color="text.secondary">
              Onboarding branch · Organization-scoped
            </Typography>
          </Box>
        </Stack>
        <Chip size="small" label={chip.label} color={chip.color} />
      </Box>
      <Typography variant="body2" color="text.secondary">
        Plan: {branch.plan || 'Not assigned'} · Authorization:{' '}
        {branch.authorizationStatus || 'See branch request'} · Subscription:{' '}
        {branch.subscription?.status || 'ACTIVE_PENDING_START'}
      </Typography>
      <Box className="owner-admin-info">
        <Box>
          <Typography variant="caption" color="text.secondary">
            Hospital Admin
          </Typography>
          <Typography variant="subtitle2">{branch.admin?.name || 'Not assigned'}</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
            {branch.admin?.email || 'No administrator email assigned'}
          </Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">
            Admin Status
          </Typography>
          <Typography variant="body2">{branch.admin?.status || 'Not assigned'}</Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">
            Invitation Status
          </Typography>
          <Typography variant="body2">
            {branch.adminInvitation?.status || 'Not invited'}
          </Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">
            Replacement / Recovery
          </Typography>
          <Typography variant="body2">
            {latestReplacement?.status || 'No replacement'}
          </Typography>
          <Typography variant="caption" color="text.secondary">
            {latestRecovery?.status || 'No emergency recovery'}
          </Typography>
        </Box>
      </Box>
      <Typography variant="caption" color="text.secondary">
        Pending Task Recovery: {pendingTasks.length} unresolved ·{' '}
        {pendingTasks.filter((item) => isPendingTaskOverdue(item)).length} overdue
      </Typography>
      <Stack direction="row" gap={1} flexWrap="wrap" alignItems="center">
        <Button startIcon={<ShieldCheck size={16} />} onClick={() => setDetailsOpen(true)}>
          View Admin
        </Button>
        {canInvite && (
          <Button variant="outlined" onClick={() => onInvite?.({ hospital, branch })}>
            Invite Hospital Admin
          </Button>
        )}
        {branch.adminInvitation && (
          <Button
            onClick={() =>
              navigator.clipboard?.writeText(
                `${window.location.origin}/demo-admin-setup?hospitalId=${hospital.id}&branchId=${branch.branchId}&invitationId=${branch.adminInvitation.id}`
              )
            }
          >
            Copy Demo Invitation Link
          </Button>
        )}
      </Stack>
      <NormalAdminReplacement
        hospital={hospital}
        branch={branch}
        context={context}
        onChange={onChange}
      />
      <EmergencyAdminReplacement
        hospital={hospital}
        branch={branch}
        context={context}
        onChange={onChange}
      />
      <HospitalAdminDetails
        branch={detailsOpen ? toAdminRecord(hospital, branch) : null}
        onClose={() => setDetailsOpen(false)}
      />
    </Card>
  );
}
