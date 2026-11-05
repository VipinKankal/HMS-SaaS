import { useState } from 'react';
import toast from 'react-hot-toast';
import { Building2, RefreshCw } from 'lucide-react';

import {
  Box,
  Card,
  Chip,
  Alert,
  Stack,
  Avatar,
  Button,
  Dialog,
  Drawer,
  Typography,
  DialogTitle,
  DialogContent,
} from '@mui/material';

import { displayDate } from '../../utils/subscriptionUtils';
import { OwnerHistoryDrawer } from '../history/OwnerHistoryDrawer';
import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { BranchAdminInvitationForm } from './BranchAdminInvitationForm';
import {
  isActiveAdmin,
  canInviteAdmin,
  canResendAdmin,
  adminFilterStatus,
} from '../../services/hospitalOwnerAdminService';

const labels = {
  ACTIVE: 'Active',
  INVITED: 'Invited',
  PROVISIONED: 'Awaiting first login',
  INACTIVE: 'Inactive',
  PENDING: 'Pending',
  ACCEPTED: 'Accepted',
  EXPIRED: 'Expired',
  FAILED: 'Failed',
  REVOKED: 'Revoked',
};
export function BranchAdminCard({ branch, mutation, now, onDetails }) {
  const [formOpen, setFormOpen] = useState(false);
  const [historyOpen, setHistoryOpen] = useState(false);
  const active = isActiveAdmin(branch);
  const invite = canInviteAdmin(branch);
  const pending =
    branch.invitation?.status === 'PENDING' &&
    branch.admin?.accountStatus === 'INVITED' &&
    !branch.admin.firstLoginAt;
  const resend = async () => {
    if (mutation.isPending) return;
    try {
      await mutation.mutateAsync({
        type: 'resend',
        branchId: branch.branchId,
        invitationId: branch.invitation.id,
      });
      toast.success('Demo resend simulated for the existing invitation. No email was sent.');
    } catch (error) {
      toast.error(ownerErrorMessage(error));
    }
  };
  return (
    <Card component="article" className="owner-admin-card">
      <Box className="owner-admin-record-header">
        <Stack direction="row" gap={2} alignItems="center">
          <Avatar variant="rounded" sx={{ bgcolor: '#e8f5f3', color: '#168b83' }}>
            <Building2 size={22} />
          </Avatar>
          <Box>
            <Typography variant="h6">{branch.branchName}</Typography>
            <Typography variant="caption" color="text.secondary">
              Branch administrator access
            </Typography>
          </Box>
        </Stack>
        <Chip
          size="small"
          label={adminFilterStatus(branch)}
          color={active ? 'success' : branch.admin ? 'warning' : 'default'}
        />
      </Box>
      <Box className="owner-admin-info">
        <Box>
          <Typography variant="caption" color="text.secondary">
            Hospital Admin
          </Typography>
          <Typography variant="subtitle2">{branch.admin?.name || 'No Admin Assigned'}</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
            {branch.admin?.email || 'No administrator email assigned'}
          </Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">
            Account Status
          </Typography>
          <Typography variant="body2">
            {branch.admin
              ? labels[branch.admin.accountStatus] || branch.admin.accountStatus
              : 'Not Assigned'}
          </Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">
            Invitation Status
          </Typography>
          <Typography variant="body2">
            {branch.invitation
              ? labels[branch.invitation.status] || branch.invitation.status
              : 'Not invited'}
          </Typography>
        </Box>
        <Box>
          <Typography variant="caption" color="text.secondary">
            First Login Status
          </Typography>
          <Typography
            variant="body2"
            color={branch.admin?.firstLoginAt ? 'success.main' : 'text.secondary'}
          >
            {branch.admin?.firstLoginAt ? 'First Login Completed' : 'First Login Pending'}
          </Typography>
        </Box>
      </Box>
      <Stack direction="row" gap={1} flexWrap="wrap" alignItems="center">
        <Button
          onClick={() => onDetails(branch)}
          aria-label={`View admin details for ${branch.branchName}`}
        >
          View Details
        </Button>
        <Button onClick={() => setHistoryOpen(true)}>Invitation History</Button>
        {pending && (
          <Button
            variant="outlined"
            startIcon={<RefreshCw size={16} />}
            disabled={mutation.isPending || !canResendAdmin(branch, now)}
            onClick={resend}
          >
            Resend Invitation
          </Button>
        )}
        {invite && (
          <Button variant="outlined" onClick={() => setFormOpen(true)}>
            Admin Invitation
          </Button>
        )}
      </Stack>
      {pending && !canResendAdmin(branch, now) && (
        <Typography variant="caption" color="text.secondary">
          Demo resend available after{' '}
          {new Date(branch.invitation.resendEligibleAt).toLocaleTimeString('en-IN')} (5-minute
          cooldown).
        </Typography>
      )}
      {branch.invitation?.status === 'ACCEPTED' && !branch.admin?.firstLoginAt && (
        <Alert severity="info">
          Invitation accepted. Subscription activation awaits the Hospital Admin first successful
          login.
        </Alert>
      )}
      {invite && (
        <Dialog
          open={formOpen}
          onClose={mutation.isPending ? undefined : () => setFormOpen(false)}
          fullWidth
          maxWidth="sm"
          aria-labelledby={`admin-invitation-title-${branch.branchId}`}
        >
          <DialogTitle id={`admin-invitation-title-${branch.branchId}`}>
            Admin Invitation - {branch.branchName}
          </DialogTitle>
          <DialogContent>
            <BranchAdminInvitationForm
              branch={branch}
              mutation={mutation}
              onCancel={() => setFormOpen(false)}
              onSuccess={() => setFormOpen(false)}
            />
          </DialogContent>
        </Dialog>
      )}
      {!branch.admin && !invite ? (
        <Alert severity="info">
          {branch.eligibilityReason ||
            'This branch is not yet eligible for a Hospital Admin invitation.'}
        </Alert>
      ) : null}
      <OwnerHistoryDrawer
        open={historyOpen}
        onClose={() => setHistoryOpen(false)}
        title={`${branch.branchName} Invitation History`}
        entries={branch.history || []}
      />
    </Card>
  );
}
export function HospitalAdminDetails({ branch, onClose }) {
  const rows = branch
    ? [
        ['Assigned Branch (Read-only)', branch.branchName],
        ['Admin Full Name', branch.admin?.name || 'Not Assigned'],
        ['Admin Email', branch.admin?.email || 'Not Assigned'],
        ['Account Status', labels[branch.admin?.accountStatus] || 'Not Assigned'],
        ['Invitation Status', labels[branch.invitation?.status] || 'Not invited'],
        ['First Login Status', branch.admin?.firstLoginAt ? 'Completed' : 'Pending'],
        ['First Successful Login Date', displayDate(branch.admin?.firstLoginAt, 'Not completed')],
        ['Invitation Sent Date', displayDate(branch.invitation?.sentAt, 'Not invited')],
        ['Invitation ID', branch.invitation?.id || 'Not invited'],
      ]
    : [];
  return (
    <Drawer
      anchor="right"
      open={!!branch}
      onClose={onClose}
      slotProps={{
        paper: {
          role: 'dialog',
          'aria-modal': true,
          'aria-labelledby': 'hospital-admin-details-title',
          sx: { width: { xs: '100%', sm: 520 } },
        },
      }}
    >
      {branch && (
        <Box className="owner-admin-drawer">
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Typography variant="h6" id="hospital-admin-details-title">
              Hospital Admin Details
            </Typography>
            <Button onClick={onClose}>Close</Button>
          </Stack>
          <Alert severity="info">
            Illustrative demo data. Branch assignment and account details are read-only.
          </Alert>
          <Box component="dl" className="owner-admin-details">
            {rows.map(([label, value]) => (
              <Box key={label}>
                <Typography component="dt" variant="body2" color="text.secondary">
                  {label}
                </Typography>
                <Typography component="dd" variant="body2">
                  {value}
                </Typography>
              </Box>
            ))}
          </Box>
        </Box>
      )}
    </Drawer>
  );
}
