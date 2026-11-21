import './HospitalAdminsPage.css';

import { Toaster } from 'react-hot-toast';
import { useSearchParams } from 'react-router-dom';
import { Link, useMemo, useState, useEffect } from 'react';
import { Mail, Building2, RefreshCw, UserRoundX, ShieldCheck } from 'lucide-react';
import {
  Box,
  Card,
  Alert,
  Button,
  Dialog,
  Skeleton,
  TextField,
  Typography,
  Breadcrumbs,
  DialogTitle,
  DialogContent,
  DialogActions,
} from '@mui/material';

import { OwnerKpiCards } from '../../components/OwnerKpiCards';
import { DashboardContent } from '../../../../layouts/dashboard';
import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { useHospitalOwnerAdmins } from '../../hooks/useHospitalOwnerAdmins';
import { usePageSearch } from '../../../../components/search/PageSearchContext';
import { OwnerModuleQueryProvider } from '../../components/OwnerModuleQueryProvider';
import { adminMetrics, filterAdmins } from '../../services/hospitalOwnerAdminService';
import { HospitalAdminDetails } from '../../components/hospital-admins/BranchAdminCard';
import { AuthorizedBranchAdminCard } from '../../components/hospital-admins/AuthorizedBranchAdminCard';

function HospitalAdminsDashboard() {
  const query = useHospitalOwnerAdmins();
  const { query: search } = usePageSearch();
  const status = 'All Statuses';
  const [selectedId, setSelectedId] = useState(null);
  const [inviteBranch, setInviteBranch] = useState(null);
  const [adminName, setAdminName] = useState('');
  const [adminEmail, setAdminEmail] = useState('');
  const [searchParams, setSearchParams] = useSearchParams();

  const records = useMemo(() => query.data || [], [query.data]);
  useEffect(() => {
    const target = records.find((record) => record.branchId === searchParams.get('inviteBranch'));
    if (!target || !target.invitationEligible || inviteBranch) return;
    setInviteBranch({ hospitalName: target.hospitalName, branchName: target.branchName, branch: target });
    setSearchParams({}, { replace: true });
  }, [records, searchParams, inviteBranch, setSearchParams]);
  const metrics = adminMetrics(records);
  const filtered = filterAdmins(records, search, status);
  const selected = records.find((record) => record.branchId === selectedId) || null;

  return (
    <DashboardContent className="owner-admins-page">
      <Toaster position="top-right" toastOptions={{ style: { fontFamily: 'inherit' } }} />
      <Breadcrumbs sx={{ mb: 2 }} aria-label="breadcrumb">
        <Typography component={Link} to="/hospital-owner" color="text.secondary" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">Hospital Admins</Typography>
      </Breadcrumbs>
      <Box className="owner-admin-header">
        <Box>
          <Typography variant="h4">Hospital Admins</Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            Manage branch administrator access and invitations
          </Typography>
        </Box>
        <Button
          variant="outlined"
          startIcon={<RefreshCw size={16} />}
          onClick={() => query.refetch()}
          disabled={query.isFetching || query.mutation.isPending}
        >
          {query.isFetching ? 'Refreshing...' : 'Refresh'}
        </Button>
      </Box>
      {query.isError && <Alert severity="error" sx={{ mb: 2 }}>{ownerErrorMessage(query.error)}</Alert>}
      {query.isPending ? (
        <Box className="owner-admin-loading" aria-label="Loading hospital admins">
          {[0, 1, 2, 3].map((index) => (
            <Skeleton key={index} variant="rounded" height={160} />
          ))}
        </Box>
      ) : (
        <>
          <OwnerKpiCards
            items={[
              {
                label: 'Total Branches',
                value: metrics.total,
                icon: Building2,
                hint: 'Branches registered for this hospital',
              },
              {
                label: 'Active Admins',
                value: metrics.active,
                icon: ShieldCheck,
                hint: 'First login completed',
                color: '#118D57',
              },
              {
                label: 'Pending Invitations',
                value: metrics.pending,
                icon: Mail,
                hint: 'Awaiting acceptance',
                color: '#B76E00',
              },
              {
                label: 'Admin Not Assigned',
                value: metrics.unassigned,
                icon: UserRoundX,
                hint: 'No account or invitation',
              },
            ]}
          />
          {query.mutation.isError && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {ownerErrorMessage(query.mutation.error)}
            </Alert>
          )}
          <Card className="owner-admin-list-header">
            <Typography variant="h6">Branch-wise Hospital Admins</Typography>
            <Typography variant="body2" color="text.secondary">
              {records.length} branch records
            </Typography>
          </Card>
          <Box className="owner-admin-list">
            {filtered.map((branch) => (
              <AuthorizedBranchAdminCard
                key={branch.branchId}
                hospital={{
                  id: branch.organizationId,
                  organizationId: branch.organizationId,
                  hospitalName: branch.hospitalName || 'Hospital',
                }}
                branch={{
                  branchId: branch.branchId,
                  name: branch.branchName,
                  admin: branch.admin,
                  adminInvitation: branch.invitation,
                  subscription: null,
                  authorizationStatus: branch.status,
                  invitationEligible: branch.invitationEligible,
                  onboardingId: branch.onboardingId,
                  plan: branch.planName || 'Not assigned',
                  status: branch.status,
                  pendingTaskReviews: [],
                  emergencyRecoveries: [],
                  replacements: [],
                }}
                context={{
                  role: 'HOSPITAL_OWNER',
                  organizationId: branch.organizationId,
                  hospitalId: branch.organizationId,
                  ownerId: null,
                }}
                onInvite={({ hospital, branch: b }) => {
                  setInviteBranch({ hospitalName: hospital.hospitalName, branchName: b.name, branch: b });
                  setAdminName('');
                  setAdminEmail('');
                }}
                onChange={() => query.refetch()}
              />
            ))}
            {!filtered.length && (
              <Card className="owner-admin-empty">
                <Typography variant="h6">No matching branches</Typography>
                <Typography color="text.secondary">
                  Try another name, email, branch or status.
                </Typography>
              </Card>
            )}
            <HospitalAdminDetails branch={selected} onClose={() => setSelectedId(null)} />
          </Box>
        </>
      )}
      <Dialog
        open={!!inviteBranch}
        onClose={() => setInviteBranch(null)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>Invite Hospital Admin</DialogTitle>
        <DialogContent>
          <TextField
            fullWidth
            disabled
            label="Hospital"
            value={inviteBranch?.hospitalName || ''}
            sx={{ mt: 1 }}
          />
          <TextField
            fullWidth
            disabled
            label="Branch"
            value={inviteBranch?.branchName || ''}
            sx={{ mt: 2 }}
          />
          <TextField
            fullWidth
            required
            label="Admin Full Name"
            value={adminName}
            onChange={(event) => setAdminName(event.target.value)}
            sx={{ mt: 2 }}
          />
          <TextField
            fullWidth
            required
            type="email"
            label="Admin Email"
            value={adminEmail}
            onChange={(event) => setAdminEmail(event.target.value)}
            sx={{ mt: 2 }}
          />
          {query.mutation.isError && (
            <Alert severity="error" sx={{ mt: 1 }}>
              {ownerErrorMessage(query.mutation.error)}
            </Alert>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setInviteBranch(null)}>Cancel</Button>
          <Button
            variant="contained"
            disabled={!adminName || !adminEmail || query.mutation.isPending}
            onClick={() => {
              if (!inviteBranch) return;
              query.mutation.mutateAsync({
                type: 'invite',
                values: { fullName: adminName.trim(), email: adminEmail.trim() },
                onboardingId: inviteBranch.branch.onboardingId,
              })
                .then(() => {
                  setInviteBranch(null);
                  setAdminName('');
                  setAdminEmail('');
                })
                .catch(() => {});
            }}
          >
            {query.mutation.isPending ? 'Sending…' : 'Send Invitation'}
          </Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}

export function HospitalAdminsPage() {
  return (
    <OwnerModuleQueryProvider>
      <HospitalAdminsDashboard />
    </OwnerModuleQueryProvider>
  );
}
