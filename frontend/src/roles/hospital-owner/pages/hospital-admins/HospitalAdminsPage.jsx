import './HospitalAdminsPage.css';

import { Link } from 'react-router-dom';
import { Toaster } from 'react-hot-toast';
import { useState, useEffect } from 'react';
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

import { DashboardContent } from 'src/layouts/dashboard';
import { readOnboardingSession } from 'src/roles/super-admin/services/onboardingDemoSession';
import { expireAdminReplacements } from 'src/roles/super-admin/services/adminReplacementDemoService';
import { inviteOnboardingAdmin, readHospitalOnboarding, listenHospitalOnboardingEvent } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';

import { usePageSearch } from 'src/components/search/PageSearchContext';

import { OwnerKpiCards } from '../../components/OwnerKpiCards';
import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { useHospitalOwnerAdmins } from '../../hooks/useHospitalOwnerAdmins';
import { OwnerModuleQueryProvider } from '../../components/OwnerModuleQueryProvider';
import { adminMetrics, filterAdmins } from '../../services/hospitalOwnerAdminService';
import { AuthorizedBranchAdminCard } from '../../components/hospital-admins/AuthorizedBranchAdminCard';
import {
  BranchAdminCard,
  HospitalAdminDetails,
} from '../../components/hospital-admins/BranchAdminCard';

function HospitalAdminsDashboard() {
  const query = useHospitalOwnerAdmins();
  const { query: search } = usePageSearch();
  const status = 'All Statuses';
  const [selectedId, setSelectedId] = useState(null);
  const [now, setNow] = useState(Date.now());
  const [onboarding, setOnboarding] = useState(() => readHospitalOnboarding().hospitals);
  const [inviteBranch, setInviteBranch] = useState(null);
  const [adminName, setAdminName] = useState('');
  const [adminEmail, setAdminEmail] = useState('');
  const [onboardingError, setOnboardingError] = useState('');
  const ownerContext = readOnboardingSession('HOSPITAL_OWNER');
  useEffect(() => {
    const refresh = () => setOnboarding(readHospitalOnboarding().hospitals);
    const unsubscribe = listenHospitalOnboardingEvent(refresh);
    expireAdminReplacements();
    const expiryTimer = setInterval(() => expireAdminReplacements(), 30000);
    return () => { unsubscribe?.(); clearInterval(expiryTimer); };
  }, []);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 30000);
    return () => clearInterval(timer);
  }, []);
  const records = query.data?.records || [];
  const metrics = adminMetrics(records);
  const filtered = filterAdmins(records, search, status);
  const selected = records.find((record) => record.branchId === selectedId) || null;
  const ownerBranches = onboarding
    .filter(
      (hospital) =>
        hospital.id === ownerContext?.hospitalId &&
        hospital.organizationId === ownerContext?.organizationId &&
        hospital.ownerReferenceId === ownerContext?.ownerId &&
        hospital.ownerAccount?.status === 'ACTIVE'
    )
    .flatMap((hospital) =>
      (hospital.registeredBranches || []).map((branch) => ({ hospital, branch }))
    );
  const term = search.trim().toLowerCase();
  const authorizedBranches = ownerBranches.filter(
    ({ hospital, branch }) =>
      !term ||
      [hospital.hospitalName, branch.name, branch.admin?.name, branch.admin?.email].some((value) =>
        value?.toLowerCase().includes(term)
      )
  );
  const authorizedIds = new Set(ownerBranches.map(({ branch }) => branch.branchId));
  const demoBranches = filtered.filter((branch) => !authorizedIds.has(branch.branchId));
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
      <Alert severity="info" sx={{ mb: 3 }}>
        Demo Mode - Illustrative branch records and authorized onboarding branches are simulated
        locally. Invitations, replacements and recoveries are not sent to a real backend. Production
        authentication is not connected.
      </Alert>
      {onboardingError && <Alert severity="error" sx={{ mb: 2 }}>{onboardingError}</Alert>}
      {query.isPending ? (
        <Box className="owner-admin-loading" aria-label="Loading hospital admins">
          {[0, 1, 2, 3].map((index) => (
            <Skeleton key={index} variant="rounded" height={160} />
          ))}
        </Box>
      ) : query.isError ? (
        <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
          {ownerErrorMessage(query.error)}
        </Alert>
      ) : (
        <>
          <OwnerKpiCards
            items={[
              {
                label: 'Total Branches',
                value: metrics.total,
                icon: Building2,
                hint: 'Authorized demo branches',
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
              {authorizedBranches.length} authorized · {demoBranches.length} of {records.length}{' '}
              demo branches
            </Typography>
          </Card>
          <Box className="owner-admin-list">
            {authorizedBranches.map(({ hospital, branch }) => (
              <AuthorizedBranchAdminCard
                key={`${hospital.id}-${branch.branchId}`}
                hospital={hospital}
                branch={branch}
                context={ownerContext}
                onInvite={setInviteBranch}
                onChange={() => setOnboarding(readHospitalOnboarding().hospitals)}
              />
            ))}
            {demoBranches.map((branch) => (
              <BranchAdminCard
                key={branch.branchId}
                branch={branch}
                mutation={query.mutation}
                now={now}
                onDetails={(record) => setSelectedId(record.branchId)}
              />
            ))}
            {!authorizedBranches.length && !demoBranches.length && (
              <Card className="owner-admin-empty">
                <Typography variant="h6">No matching branches</Typography>
                <Typography color="text.secondary">
                  Try another name, email, branch or status.
                </Typography>
              </Card>
            )}
          </Box>
          {!authorizedBranches.length && !!demoBranches.length && (
            <Alert severity="info" sx={{ mt: 2 }}>
              Normal handover, emergency replacement and recovery status are available for
              authorized onboarding branches. These illustrative demo branches have no onboarding
              authorization record, so replacement actions are not offered for them.
            </Alert>
          )}
          <HospitalAdminDetails branch={selected} onClose={() => setSelectedId(null)} />
        </>
      )}
      <Dialog open={!!inviteBranch} onClose={() => setInviteBranch(null)} fullWidth maxWidth="sm"><DialogTitle>Invite Hospital Admin</DialogTitle><DialogContent><TextField fullWidth disabled label="Hospital" value={inviteBranch?.hospital.hospitalName || ''} sx={{ mt: 1 }} /><TextField fullWidth disabled label="Branch" value={inviteBranch?.branch.name || ''} sx={{ mt: 2 }} /><TextField fullWidth required label="Admin Full Name" value={adminName} onChange={(event) => setAdminName(event.target.value)} sx={{ mt: 2 }} /><TextField fullWidth required type="email" label="Admin Email" value={adminEmail} onChange={(event) => setAdminEmail(event.target.value)} sx={{ mt: 2 }} /></DialogContent><DialogActions><Button onClick={() => setInviteBranch(null)}>Cancel</Button><Button variant="contained" disabled={!adminName || !adminEmail} onClick={() => { try { inviteOnboardingAdmin(inviteBranch.hospital.id, inviteBranch.hospital.organizationId, inviteBranch.branch.branchId, { name: adminName, email: adminEmail }); setOnboarding(readHospitalOnboarding().hospitals); setInviteBranch(null); setAdminName(''); setAdminEmail(''); } catch (error) { setOnboardingError(error.message); } }}>Send Demo Invitation</Button></DialogActions></Dialog>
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
