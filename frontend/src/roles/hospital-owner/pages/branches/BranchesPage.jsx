import './BranchesPage.css';

import toast from 'react-hot-toast';
import { useState, useEffect } from 'react';
import { Link, useSearchParams } from 'react-router-dom';

import {
  Box,
  Card,
  Chip,
  Grid,
  Alert,
  Radio,
  Button,
  Dialog,
  Select,
  Checkbox,
  MenuItem,
  TextField,
  Typography,
  RadioGroup,
  Breadcrumbs,
  DialogTitle,
  DialogContent,
  DialogActions,
  LinearProgress,
  FormControlLabel,
} from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { readOnboardingSession } from 'src/roles/super-admin/services/onboardingDemoSession';
import { getOnboardedHospital } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';
import {
  beginEmergencyRevocation,
  inviteEmergencyReplacement,
  activateEmergencyReplacement,
  acceptEmergencyReplacementInvitation,
} from 'src/roles/super-admin/services/emergencyAdminReplacementDemoService';
import {
  startAdminReplacement,
  completeAdminHandover,
  cancelAdminReplacement,
  expireAdminReplacements,
  acceptAdminReplacementInvitation,
  resendAdminReplacementInvitation,
  declineAdminReplacementInvitation,
} from 'src/roles/super-admin/services/adminReplacementDemoService';

import { usePageSearch } from 'src/components/search/PageSearchContext';

import { OwnerHistoryDrawer } from '../../components/history/OwnerHistoryDrawer';
import { loadOrganization, readinessPercent } from '../../demo/organizationDemoService';

export function BranchesPage() {
  const [loaded, setLoaded] = useState(() => {
    try {
      return { data: loadOrganization() };
    } catch (error) {
      return { error: error.message };
    }
  });
  useEffect(() => {
    const existingSession = sessionStorage.getItem('hms-onboarding-owner-session:v1');
    if (existingSession) return;
    const existingHospitalState = localStorage.getItem('hms-super-admin-hospital-onboarding:v1');
    if (existingHospitalState) return;
    const organization = loaded.data;
    const hospitalId = 'demo-aarogya-001';
    const ownerId = 'owner-demonet-001';
    const branches = organization.branches.map((branch) => ({
      draftId: branch.id,
      branchId: branch.id,
      requestId: `BRQ-ONB-${branch.id}`,
      name: branch.name,
      code: branch.id,
      contact: branch.admin?.email || '',
      email: branch.admin?.email || '',
      address: '24, Health Avenue, Shivajinagar',
      city: branch.city,
      state: 'Maharashtra',
      pin: '411005',
      visitRequired: false,
      waiverReason: '',
      waiverAuthorized: true,
      status: branch.status === 'Active' ? 'AUTHORIZED' : 'PENDING_SETUP',
      authorizationStatus: branch.status === 'Active' ? 'AUTHORIZED' : 'PENDING',
      admin: {
        id: `admin-${branch.id}`,
        name: branch.admin?.name || 'Not assigned',
        email: branch.admin?.email || '',
        status: branch.admin?.firstLoginAt ? 'ACTIVE' : 'READY',
      },
      adminInvitation: null,
      subscription: {
        id: `SUB-${branch.id}`,
        status: branch.admin?.firstLoginAt ? 'ACTIVE' : 'ACTIVE_PENDING_START',
        startedAt: branch.admin?.firstLoginAt || null,
        plan: branch.subscription?.plan || 'Professional',
        billing: branch.subscription?.billing || 'Annual',
      },
    }));
    const hospitalState = {
      version: 1,
      hospitals: [
        {
          id: hospitalId,
          organizationId: hospitalId,
          ownerReferenceId: ownerId,
          ownerAccount: { status: 'ACTIVE' },
          hospitalName: organization.profile.hospitalName,
          hospitalCode: organization.profile.hospitalCode,
          establishedYear: '2012',
          gstin: '27ABCDE1234F1Z5',
          licenseNumber: 'MH/HOSP/2012/04821',
          officialEmail: 'office@aarogya.example',
          contactNumber: '9876543210',
          website: 'https://aarogya.example',
          address: '24, Health Avenue, Shivajinagar',
          city: 'Pune',
          state: 'Maharashtra',
          pinCode: '411005',
          country: 'India',
          ownerName: 'Dr. Ananya Deshmukh',
          ownerEmail: 'ananya@aarogya.example',
          ownerMobile: '9876543211',
          notes: '',
          registrationStatus: 'REGISTERED',
          setupStatus: 'SETUP_DRAFT_COMPLETE',
          ownerInvitationStatus: 'NOT_SENT',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          setupDraft: {
            activeStep: 0,
            structure: 'single',
            mainBranch: {},
            additionalBranches: [],
            selectedPlan: '',
            ownerEmail: '',
            preferredAdminEmails: {},
            updatedAt: null,
          },
          ownerInvitation: null,
          audit: [],
          registeredBranches: branches,
        },
      ],
    };
    sessionStorage.setItem('hms-onboarding-owner-session:v1', JSON.stringify({
      role: 'HOSPITAL_OWNER',
      authenticated: true,
      hospitalId,
      organizationId: hospitalId,
      ownerId,
    }));
    localStorage.setItem('hms-super-admin-hospital-onboarding:v1', JSON.stringify(hospitalState));
  }, [loaded]);
  const { query: search } = usePageSearch();
  const status = 'All';
  const [history, setHistory] = useState(null);
  const branches = (loaded.data?.branches || []).filter(
    (row) =>
      row.name.toLowerCase().includes(search.trim().toLowerCase()) &&
      (status === 'All' || row.status === status)
  );
  const [modalOpen, setModalOpen] = useState(false);
  const [searchParams] = useSearchParams();
  const [selectedHandoverBranchId, setSelectedHandoverBranchId] = useState(null);
  const [handoverType, setHandoverType] = useState('normal');
  const [form, setForm] = useState({
    newAdminName: '',
    newAdminEmail: '',
    reason: '',
    emergencyReason: '',
    emergencyCategory: '',
    emergencyIncident: '',
    emergencyDetails: '',
    emergencyPhrase: '',
    emergencyAdminName: '',
    emergencyAdminEmail: '',
    emergencyAdminMobile: '',
    emergencyActivatePhrase: '',
    additionalRemarks: '',
    confirmed: false,
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [showStatus, setShowStatus] = useState(false);
  const [statusInfo, setStatusInfo] = useState('');
  const [, setHandoverRevision] = useState(0);
  const selectedHandoverBranch = branches.find((branch) => branch.id === selectedHandoverBranchId) || null;
  useEffect(() => {
    const branchId = searchParams.get('branchId');
    const section = searchParams.get('section');
    if (branchId && ['handover', 'emergency-recovery'].includes(section) && branches.some((branch) => branch.id === branchId)) {
      setSelectedHandoverBranchId(branchId);
      setHandoverType(section === 'emergency-recovery' ? 'emergency' : 'normal');
      setModalOpen(true);
    }
  }, [branches, searchParams]);
  let persistedBranch = null;
  try {
    persistedBranch = getOnboardedHospital('demo-aarogya-001')?.registeredBranches?.find(
      (branch) => branch.branchId === selectedHandoverBranchId
    ) || null;
  } catch {
    persistedBranch = null;
  }
  const currentAdmin = (persistedBranch?.admin || selectedHandoverBranch?.admin)
    ? {
        ...(persistedBranch?.admin || selectedHandoverBranch.admin),
        status: (persistedBranch?.admin || selectedHandoverBranch.admin).firstLoginAt ? 'ACTIVE' : 'READY',
      }
    : null;

  const validateNormal = () => {
    const { newAdminName, newAdminEmail, reason } = form;
    if (!newAdminName?.trim()) { setError('New Hospital Admin Full Name is required.'); return false; }
    if (!newAdminEmail?.trim() || !/^\S+@\S+\.\S+$/.test(newAdminEmail)) { setError('Valid New Hospital Admin Email is required.'); return false; }
    if (newAdminEmail?.trim().toLowerCase() === (currentAdmin?.email || '').toLowerCase()) { setError('New Admin Email must not match Current Admin Email.'); return false; }
    if (!reason?.trim()) { setError('Handover Reason is required.'); return false; }
    if (!form.confirmed) { setError('Confirm the handover details before submitting.'); return false; }
    setError(''); return true;
  };

  const validateEmergency = () => {
    const { emergencyReason, emergencyCategory, emergencyDetails, emergencyPhrase } = form;
    if (!emergencyReason?.trim()) { setError('Emergency Reason is required.'); return false; }
    if (handoverType === 'emergency' && !emergencyCategory) { setError('Emergency Category is required.'); return false; }
    if (emergencyDetails.trim().length < 20) { setError('Provide an emergency explanation of at least 20 characters.'); return false; }
    if (emergencyPhrase !== 'REVOKE ACCESS') { setError('Type REVOKE ACCESS to confirm this security action.'); return false; }
    if (!form.confirmed) { setError('Confirm the emergency replacement details before submitting.'); return false; }
    setError(''); return true;
  };

  const handleHandoverTypeChange = (value) => {
    setHandoverType(value);
    setForm({
      newAdminName: '',
      newAdminEmail: '',
      reason: '',
      emergencyReason: '',
      emergencyCategory: '',
      emergencyIncident: '',
    emergencyDetails: '',
    emergencyPhrase: '',
    emergencyAdminName: '',
    emergencyAdminEmail: '',
    emergencyAdminMobile: '',
    emergencyActivatePhrase: '',
      additionalRemarks: '',
      confirmed: false,
    });
    setError('');
  };

  const handleSubmit = async () => {
    if (handoverType === 'normal') {
      if (!validateNormal()) return;
      setSubmitting(true);
      try {
        const freshContext = readOnboardingSession('HOSPITAL_OWNER');
        if (!freshContext || freshContext.hospitalId !== 'demo-aarogya-001') {
          throw new Error('Owner session changed. Close this modal and sign in again.');
        }
        const outcome = startAdminReplacement(freshContext, selectedHandoverBranch?.id || '', {
          reason: form.reason,
          // The approved service requires a durable explanation. Optional remarks
          // supplement the entered reason instead of creating an unsupported field.
          reasonDetails: form.additionalRemarks.trim() || form.reason.trim(),
          name: form.newAdminName,
          email: form.newAdminEmail,
          confirmed: form.confirmed,
        });
        if (outcome.status !== 'REPLACEMENT_REQUESTED') {
          toast.error(outcome.attemptHistory?.at(-1)?.failureReason || 'Handover requires manual review.');
          return;
        }
        toast.success('Normal replacement invitation created locally.');
        setHandoverRevision((value) => value + 1);
        setShowStatus(true);
        setStatusInfo('Normal Handover request submitted. Incoming Admin invitation sent.');
        setTimeout(() => {
          setShowStatus(false);
          setModalOpen(false);
        }, 3000);
      } catch (failure) {
        setError(failure.message);
      } finally {
        setSubmitting(false);
      }
    } else {
      if (!validateEmergency()) return;
      setSubmitting(true);
      try {
        const freshContext = readOnboardingSession('HOSPITAL_OWNER');
        if (!freshContext || freshContext.hospitalId !== 'demo-aarogya-001') {
          throw new Error('Owner session changed. Close this modal and sign in again.');
        }
        beginEmergencyRevocation(freshContext, selectedHandoverBranch?.id || '', {
          reason: form.emergencyReason,
          details: form.emergencyDetails,
          confirmed: form.confirmed,
          phrase: form.emergencyPhrase,
        });
        toast.success('Emergency revocation initiated.');
        setHandoverRevision((value) => value + 1);
        setShowStatus(true);
        setStatusInfo('Emergency replacement workflow started. Admin access revoked pending replacement.');
        setTimeout(() => {
          setShowStatus(false);
          setModalOpen(false);
        }, 3000);
      } catch (failure) {
        setError(failure.message);
      } finally {
        setSubmitting(false);
      }
    }
  };

  const currentReplacement = persistedBranch?.replacements?.at(-1) || null;
  const currentRecovery = persistedBranch?.emergencyRecoveries?.at(-1) || null;
  const replacementLocation = currentReplacement && {
    hospitalId: 'demo-aarogya-001',
    organizationId: 'demo-aarogya-001',
    branchId: selectedHandoverBranchId,
    replacementId: currentReplacement.id,
    invitationId: currentReplacement.invitationId,
  };

  const runDemoTransition = (action) => {
    if (!replacementLocation) return;
    setSubmitting(true);
    try {
      const context = readOnboardingSession('HOSPITAL_OWNER');
      if (!context) throw new Error('Owner session changed. Close this modal and sign in again.');
      if (action === 'accept') {
        acceptAdminReplacementInvitation(replacementLocation);
        setStatusInfo('Invitation accepted in demo. First login is still pending; the current Admin remains active.');
      } else if (action === 'complete') {
        completeAdminHandover(context, selectedHandoverBranchId, currentReplacement.id, {
          expectedVersion: currentReplacement.version,
          confirmed: true,
          phrase: 'CONFIRM',
          attemptId: `demo-first-login-${Date.now()}`,
        });
        setStatusInfo('Demo first login completed. Access was transferred atomically and the outgoing Admin session is revoked in demo state.');
      } else if (action === 'cancel') {
        cancelAdminReplacement(context, selectedHandoverBranchId, currentReplacement.id, {
          expectedVersion: currentReplacement.version,
          confirmed: true,
          phrase: 'CANCEL',
          reason: 'Owner cancelled handover',
          details: 'Pending handover cancelled by the Hospital Owner from the local demo flow.',
        });
        setStatusInfo('Pending handover cancelled. The existing Admin assignment remains active.');
      } else if (action === 'expire') {
        expireAdminReplacements(localStorage, Date.parse(currentReplacement.invitation.expiresAt) + 1);
        setStatusInfo('Invitation expiry simulated. The current Admin assignment remains active.');
      } else if (action === 'decline') {
        declineAdminReplacementInvitation(context, selectedHandoverBranchId, currentReplacement.id);
        setStatusInfo('Invitation declined in demo. The current Admin assignment remains active.');
      } else if (action === 'resend') {
        resendAdminReplacementInvitation(context, selectedHandoverBranchId, currentReplacement.id);
        setStatusInfo('Invitation resent in demo with a new seven-day expiry.');
      }
      setHandoverRevision((value) => value + 1);
      setShowStatus(true);
      toast.success('Demo handover status updated.');
    } catch (failure) {
      setError(failure.message);
    } finally {
      setSubmitting(false);
    }
  };

  const runEmergencyTransition = (action) => {
    if (!currentRecovery) return;
    setSubmitting(true);
    try {
      const context = readOnboardingSession('HOSPITAL_OWNER');
      if (!context) throw new Error('Owner session changed. Close this modal and sign in again.');
      if (action === 'invite') {
        inviteEmergencyReplacement(context, selectedHandoverBranchId, currentRecovery.id, { name: form.emergencyAdminName, email: form.emergencyAdminEmail, mobile: form.emergencyAdminMobile, confirmed: form.confirmed });
        setStatusInfo('Emergency replacement invitation created in local demo state.');
      } else if (action === 'accept') {
        acceptEmergencyReplacementInvitation({ hospitalId: context.hospitalId, organizationId: context.organizationId, branchId: selectedHandoverBranchId, recoveryId: currentRecovery.id, invitationId: currentRecovery.invitation?.id });
        setStatusInfo('Emergency invitation accepted in demo. First authorized login is pending.');
      } else if (action === 'activate') {
        activateEmergencyReplacement(context, selectedHandoverBranchId, currentRecovery.id, { confirmed: form.confirmed, phrase: form.emergencyActivatePhrase });
        setStatusInfo('First authorized login simulated. Emergency recovery completed and the new Admin is active.');
      }
      setHandoverRevision((value) => value + 1);
      setShowStatus(true);
      toast.success('Emergency recovery status updated.');
    } catch (failure) { setError(failure.message); } finally { setSubmitting(false); }
  };

  return (
    <DashboardContent>
      <Breadcrumbs sx={{ mb: 2 }}>
        <Typography component={Link} to="/hospital-owner" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">All Branches</Typography>
      </Breadcrumbs>
      <Typography variant="h4">All Branches</Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Branch readiness, administrator access and subscription status
      </Typography>
      <Alert severity="info" sx={{ mb: 3 }}>
        Demo Mode - Saved organization branches. Clinical visit metering is not connected.
      </Alert>
      {loaded.error ? (
        <Alert
          severity="error"
          action={
            <Button
              onClick={() => {
                try {
                  setLoaded({ data: loadOrganization() });
                } catch (failure) {
                  setLoaded({ error: failure.message });
                }
              }}
            >
              Retry
            </Button>
          }
        >
          {loaded.error}
        </Alert>
      ) : (
        <>
          <Box className="owner-branches-filters">
            <Button component={Link} to="/hospital-owner/create-branch">
              Create New Branch
            </Button>
          </Box>
          <Box className="owner-branches-grid">
            {branches.map((branch) => (
              <Card key={branch.id} className="owner-branch-summary">
                <Box sx={{ display: 'flex', justifyContent: 'space-between', gap: 2 }}>
                  <Typography variant="h6">{branch.name}</Typography>
                  <Chip
                    label={branch.status}
                    color={branch.status === 'Active' ? 'success' : 'warning'}
                    size="small"
                  />
                </Box>
                <Typography color="text.secondary">
                  {branch.id} - {branch.city}
                </Typography>
                <Typography variant="body2">
                  Admin readiness:{' '}
                  {branch.admin.firstLoginAt ? 'First login completed' : 'First login pending'}
                </Typography>
                <Typography variant="body2">
                  Subscription: {branch.subscription.plan} - {branch.subscription.status}
                </Typography>
                <Typography variant="body2">Visit usage: Not connected</Typography>
                <Typography variant="caption">
                  Setup readiness: {readinessPercent(branch)}%
                </Typography>
                <LinearProgress
                  variant="determinate"
                  value={readinessPercent(branch)}
                  aria-label={`${branch.name} readiness`}
                />
                <Box>
                  <Button
                    component={Link}
                    to={`/hospital-owner/organization/branches/${encodeURIComponent(branch.id)}`}
                  >
                    View Branch
                  </Button>
                  <Button onClick={() => setHistory(branch)}>View Activity</Button>
                  {branch.status === 'Active' && branch.admin?.firstLoginAt && (
                    <Button
                      variant="outlined"
                      sx={{ marginLeft: 2 }}
                      onClick={() => { setSelectedHandoverBranchId(branch.id); setError(''); setModalOpen(true); }}
                    >
                      Handover Admin
                    </Button>
                  )}
                </Box>
              </Card>
            ))}
          </Box>
          {!branches.length && (
            <Typography color="text.secondary">No branches match your filters.</Typography>
          )}
        </>
      )}
      <OwnerHistoryDrawer
        open={!!history}
        onClose={() => setHistory(null)}
        title={history ? `${history.name} Activity` : undefined}
        entries={(loaded.data?.activity || []).filter((entry) => entry.branchId === history?.id)}
      />
      <Dialog
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        fullWidth
        maxWidth="md"
        aria-labelledby="handover-admin-modal-title"
        PaperProps={{ sx: { width: '100%', maxWidth: 820, maxHeight: '90vh' } }}
      >
        <DialogTitle id="handover-admin-modal-title" sx={{ pb: 1 }}>
          <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 2 }}>
            <Box>
              <Typography variant="h6">Hospital Admin Handover</Typography>
              <Typography variant="body2" color="text.secondary">
                {selectedHandoverBranch?.name || 'Branch'} — {selectedHandoverBranch?.id || ''}
              </Typography>
            </Box>
            <Button size="small" onClick={() => setModalOpen(false)}>Close</Button>
          </Box>
        </DialogTitle>
        <DialogContent dividers sx={{ py: 2, overflowY: 'auto' }}>

          {/* Section A: Current Hospital Admin */}
          <Box sx={{ mb: 2, p: 2, border: '1px solid', borderColor: 'divider', borderRadius: 1 }}>
            <Typography variant="subtitle2" sx={{ mb: 1.5 }}>
              Current Hospital Admin
            </Typography>
            <Grid container spacing={1.5}>
              {[
                ['Hospital Name', loaded.data?.profile?.hospitalName || 'Hospital Owner'],
                ['Branch Name', selectedHandoverBranch?.name || 'N/A'],
                ['Branch Code', selectedHandoverBranch?.id || 'N/A'],
                ['Current Admin Name', currentAdmin?.name || 'Not assigned'],
                ['Current Admin Email', currentAdmin?.email || 'Not assigned'],
                ['First Login Date', currentAdmin?.firstLoginAt ? new Date(currentAdmin.firstLoginAt).toLocaleString('en-IN') : 'Awaiting first login'],
              ].map(([name, value]) => (
                <Grid key={name} size={{ xs: 12, sm: 6 }}>
                  <Typography variant="caption" color="text.secondary">{name}</Typography>
                  <Typography variant="body2">{value}</Typography>
                </Grid>
              ))}
              <Grid size={{ xs: 12, sm: 6 }}>
                <Typography variant="caption" color="text.secondary">Current Admin Status</Typography>
                <Box><Chip label={currentAdmin?.status || 'Not assigned'} color={currentAdmin?.status === 'ACTIVE' ? 'success' : 'warning'} size="small" /></Box>
              </Grid>
            </Grid>
          </Box>

          {/* Section B: Handover Type */}
          <Box sx={{ mb: 2 }}>
            <Typography variant="subtitle2" sx={{ mb: 0.5 }}>
              Handover Type
            </Typography>
            <RadioGroup
              value={handoverType}
              onChange={(e) => handleHandoverTypeChange(e.target.value)}
              sx={{ mb: 1 }}
            >
              <FormControlLabel value="normal" control={<Radio />} label="Normal Handover" />
              <FormControlLabel value="emergency" control={<Radio />} label="Emergency Replacement" />
            </RadioGroup>
            <Typography variant="body2" sx={{ color: 'error', mt: 1 }}>
              {error || ''}
            </Typography>
          </Box>

          {/* Form Details - conditional based on type */}
          <Box sx={{ mb: 3 }}>
            {handoverType === 'normal' && (
              <Box>
                <Typography variant="subtitle2" sx={{ mb: 2 }}>
                  Normal Handover Form
                </Typography>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">New Hospital Admin Full Name</Typography>
                  <TextField
                    fullWidth
                    value={form.newAdminName}
                    onChange={(e) => setForm({ ...form, newAdminName: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">New Hospital Admin Email</Typography>
                  <TextField
                    fullWidth
                    type="email"
                    value={form.newAdminEmail}
                    onChange={(e) => setForm({ ...form, newAdminEmail: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Handover Reason</Typography>
                  <TextField
                    fullWidth
                    multiline
                    minRows={3}
                    maxRows={5}
                    value={form.reason}
                    onChange={(e) => setForm({ ...form, reason: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Additional Remarks</Typography>
                  <TextField
                    fullWidth
                    multiline
                    minRows={3}
                    value={form.additionalRemarks}
                    onChange={(e) => setForm({ ...form, additionalRemarks: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <FormControlLabel
                    control={
                      <Checkbox
                        checked={form.confirmed}
                        onChange={(e) => setForm({ ...form, confirmed: e.target.checked })}
                      />
                    }
                    label="I confirm this Normal Replacement and the incoming Admin details."
                  />
                </Box>
              </Box>
            )}

            {handoverType === 'emergency' && (
              <Box>
                <Typography variant="subtitle2" sx={{ mb: 2 }}>
                  Emergency Replacement Form
                </Typography>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Emergency Reason</Typography>
                  <TextField
                    fullWidth
                    multiline
                    minRows={3}
                    value={form.emergencyReason}
                    onChange={(e) => setForm({ ...form, emergencyReason: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Emergency Category</Typography>
                  <Select
                    fullWidth
                    value={form.emergencyCategory}
                    onChange={(e) => setForm({ ...form, emergencyCategory: e.target.value })}
                  >
                    <MenuItem value="">Select category</MenuItem>
                    <MenuItem value="staff_shortage">Staff Shortage</MenuItem>
                    <MenuItem value="medical_emergency">Medical Emergency</MenuItem>
                    <MenuItem value="vacation_absence">Vacation Absence</MenuItem>
                    <MenuItem value="legal_issue">Legal Issue</MenuItem>
                  </Select>
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Incident Reference</Typography>
                  <TextField
                    fullWidth
                    value={form.emergencyIncident}
                    onChange={(e) => setForm({ ...form, emergencyIncident: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Emergency Explanation</Typography>
                  <TextField
                    fullWidth
                    required
                    multiline
                    minRows={3}
                    helperText="Describe the incident (minimum 20 characters)."
                    value={form.emergencyDetails}
                    onChange={(e) => setForm({ ...form, emergencyDetails: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Type REVOKE ACCESS to confirm</Typography>
                  <TextField
                    fullWidth
                    required
                    value={form.emergencyPhrase}
                    onChange={(e) => setForm({ ...form, emergencyPhrase: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <Typography variant="body2">Additional Remarks</Typography>
                  <TextField
                    fullWidth
                    multiline
                    minRows={3}
                    value={form.additionalRemarks}
                    onChange={(e) => setForm({ ...form, additionalRemarks: e.target.value })}
                  />
                </Box>
                <Box sx={{ mb: 2 }}>
                  <FormControlLabel
                    control={
                      <Checkbox
                        checked={form.confirmed}
                        onChange={(e) => setForm({ ...form, confirmed: e.target.checked })}
                      />
                    }
                    label="I confirm this Emergency Replacement and the details."
                  />
                </Box>
              </Box>
            )}
            <Box sx={{ mt: 2, p: 2, bgcolor: 'background.neutral', borderRadius: 1 }}>
              <Typography variant="subtitle2">Replacement / Recovery Status</Typography>
              <Typography variant="body2">
                Current replacement: {persistedBranch?.replacements?.at(-1)?.status || 'No replacement request'}
              </Typography>
              <Typography variant="body2">
                Emergency recovery: {persistedBranch?.emergencyRecoveries?.at(-1)?.status || 'No emergency recovery'}
              </Typography>
              {handoverType === 'emergency' && currentRecovery?.status === 'ADMIN_VACANT' && <Box sx={{ display: 'grid', gap: 1, mt: 1.5 }}>
                <Typography variant="subtitle2">Recovery Pending — Invite Replacement Admin</Typography>
                <TextField required label="Replacement Admin Full Name" value={form.emergencyAdminName} onChange={(e) => setForm({ ...form, emergencyAdminName: e.target.value })} />
                <TextField required type="email" label="Replacement Admin Email" value={form.emergencyAdminEmail} onChange={(e) => setForm({ ...form, emergencyAdminEmail: e.target.value })} />
                <TextField label="Mobile (optional)" value={form.emergencyAdminMobile} onChange={(e) => setForm({ ...form, emergencyAdminMobile: e.target.value })} />
                <Button size="small" variant="contained" disabled={submitting || !form.confirmed} onClick={() => runEmergencyTransition('invite')}>Invite Emergency Replacement</Button>
              </Box>}
              {handoverType === 'emergency' && currentRecovery?.status === 'INVITATION_PENDING' && <Box sx={{ display: 'flex', gap: 1, flexWrap: 'wrap', mt: 1.5 }}>
                <Chip size="small" color="warning" label="Replacement Invitation Pending" />
                <Button size="small" disabled={submitting} onClick={() => runEmergencyTransition('accept')}>Simulate Invitation Accepted</Button>
              </Box>}
              {handoverType === 'emergency' && currentRecovery?.status === 'READY_FOR_ACTIVATION' && <Box sx={{ display: 'grid', gap: 1, mt: 1.5 }}>
                <Typography variant="subtitle2">First Authorized Login Pending</Typography>
                <TextField required label="Type ACTIVATE" value={form.emergencyActivatePhrase} onChange={(e) => setForm({ ...form, emergencyActivatePhrase: e.target.value })} />
                <Button size="small" variant="contained" disabled={submitting || !form.confirmed} onClick={() => runEmergencyTransition('activate')}>Simulate First Login & Complete Recovery</Button>
              </Box>}
              {handoverType === 'emergency' && currentRecovery?.status === 'ADMIN_ACTIVE' && <Alert severity="success" sx={{ mt: 1.5 }}>Recovery Completed — {persistedBranch?.admin?.name || 'Replacement Admin'} is the active branch Admin.</Alert>}
              {(persistedBranch?.replacements?.at(-1)?.auditHistory || []).slice(-3).reverse().map((event) => (
                <Typography key={event.id} variant="caption" display="block" color="text.secondary">
                  {event.description || event.type} · {event.at ? new Date(event.at).toLocaleString('en-IN') : ''}
                </Typography>
              ))}
              {currentReplacement && (
                <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1, mt: 1.5 }}>
                  {currentReplacement.status === 'INVITATION_PENDING' && (
                    <>
                      <Button size="small" disabled={submitting} onClick={() => runDemoTransition('accept')}>Simulate Invitation Accepted</Button>
                      <Button size="small" disabled={submitting} onClick={() => runDemoTransition('expire')}>Simulate Invitation Expiry</Button>
                      <Button size="small" disabled={submitting} onClick={() => runDemoTransition('decline')}>Simulate Invitation Declined</Button>
                    </>
                  )}
                  {currentReplacement.status === 'READY_FOR_HANDOVER' && (
                    <Button size="small" variant="contained" disabled={submitting} onClick={() => runDemoTransition('complete')}>
                      Simulate First Login & Transfer
                    </Button>
                  )}
                  {['INVITATION_PENDING', 'READY_FOR_HANDOVER'].includes(currentReplacement.status) && (
                    <Button size="small" color="error" disabled={submitting} onClick={() => runDemoTransition('cancel')}>Cancel Pending Handover</Button>
                  )}
                  {['EXPIRED', 'DECLINED'].includes(currentReplacement.status) && (
                    <Button size="small" disabled={submitting} onClick={() => runDemoTransition('resend')}>Resend Invitation</Button>
                  )}
                </Box>
              )}
              <Typography variant="caption" display="block" color="text.secondary" sx={{ mt: 1 }}>
                Demo-only lifecycle controls update local browser storage; they do not revoke real sessions or call a backend.
              </Typography>
            </Box>
          </Box>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setModalOpen(false)}>Cancel</Button>
          <Button
            variant="contained"
            disabled={submitting || handoverType === 'emergency' && !!currentRecovery}
            onClick={handleSubmit}
          >
            {handoverType === 'normal' ? 'Submit Handover Request' : currentRecovery ? 'Recovery In Progress' : 'Submit Emergency Request'}
          </Button>
        </DialogActions>
        {showStatus && (
          <Box sx={{ my: 2, textAlign: 'center' }}>
            <Typography variant="body2" sx={{ mb: 1 }}>
              Status
            </Typography>
            <Typography color="text.success">{statusInfo}</Typography>
          </Box>
        )}
      </Dialog>
    </DashboardContent>
  );
}
