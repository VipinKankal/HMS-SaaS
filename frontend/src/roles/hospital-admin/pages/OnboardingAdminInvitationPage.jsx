import './OnboardingAdminInvitationPage.css';

import { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

import { Card, Alert, Stack, Button, Typography } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { writeOnboardingSession } from 'src/roles/super-admin/services/onboardingDemoSession';
import {
  getEmergencyRecovery,
  acceptEmergencyReplacementInvitation,
} from 'src/roles/super-admin/services/emergencyAdminReplacementDemoService';
import {
  getAdminReplacement,
  expireAdminReplacements,
  acceptAdminReplacementInvitation,
} from 'src/roles/super-admin/services/adminReplacementDemoService';
import {
  getOnboardedHospital,
  listenHospitalOnboardingEvent,
  acceptOnboardingAdminInvitation,
  recordOnboardingAdminFirstLogin,
} from 'src/roles/super-admin/services/hospitalOnboardingDemoService';

export default function OnboardingAdminInvitationPage() {
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const hospitalId = search.get('hospitalId');
  const branchId = search.get('branchId');
  const invitationId = search.get('invitationId');
  const replacementId = search.get('replacementId');
  const emergencyRecoveryId = search.get('emergencyRecoveryId');
  const organizationId = search.get('organizationId');
  const [hospital, setHospital] = useState(() => getOnboardedHospital(hospitalId));
  const [error, setError] = useState('');
  useEffect(() => {
    const unsubscribe = listenHospitalOnboardingEvent(() =>
      setHospital(getOnboardedHospital(hospitalId))
    );
    expireAdminReplacements();
    return unsubscribe;
  }, [hospitalId]);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  let replacement;
  let emergency;
  if (replacementId) {
    try {
      replacement = getAdminReplacement({
        hospitalId,
        organizationId,
        branchId,
        replacementId,
        invitationId,
      });
    } catch {
      return (
        <DashboardContent>
          <Alert severity="error">This replacement invitation is invalid or unavailable.</Alert>
        </DashboardContent>
      );
    }
  }
  if (emergencyRecoveryId) {
    try {
      emergency = getEmergencyRecovery({ hospitalId, organizationId, branchId, recoveryId: emergencyRecoveryId, invitationId });
    } catch {
      return <DashboardContent><Alert severity="error">This emergency replacement invitation is invalid or unavailable.</Alert></DashboardContent>;
    }
  }
  const invitation = replacement?.invitation || emergency?.recovery?.invitation || branch?.adminInvitation;
  const originalAdminId = invitation?.adminId || branch?.replacements?.[0]?.outgoingAdminId || branch?.admin?.id;
  const admin = replacement ? replacement.incomingAdmin : emergency ? emergency.recovery.incomingAdmin : branch?.admin?.id === originalAdminId ? branch.admin : branch?.adminHistory?.find((item) => item.id === originalAdminId);
  const accept = () => {
    try {
      if (emergency)
        acceptEmergencyReplacementInvitation({ hospitalId, organizationId, branchId, recoveryId: emergencyRecoveryId, invitationId });
      else if (replacement)
        acceptAdminReplacementInvitation({
          hospitalId,
          organizationId,
          branchId,
          replacementId,
          invitationId,
        });
      else
        acceptOnboardingAdminInvitation(
          hospitalId,
          hospital.organizationId,
          branchId,
          invitationId
        );
      setHospital(getOnboardedHospital(hospitalId));
      setError('');
    } catch (failure) {
      setError(failure.message);
    }
  };
  const login = () => {
    try {
      if (!replacement && !emergency)
        recordOnboardingAdminFirstLogin(hospitalId, hospital.organizationId, branchId, admin.id);
      writeOnboardingSession('HOSPITAL_ADMIN', {
        hospitalId,
        organizationId: hospital.organizationId,
        branchId,
        adminId: admin.id,
      });
      navigate('/hospital-admin');
    } catch (failure) {
      setError(failure.message);
    }
  };
  if (!hospital || !branch || invitation?.id !== invitationId)
    return (
      <DashboardContent>
        <Alert severity="error">This Hospital Admin invitation is invalid or unavailable.</Alert>
      </DashboardContent>
    );
  const blocked =
    replacement && ['CANCELLED', 'EXPIRED', 'RECOVERY_REQUIRED'].includes(replacement.status);
  return (
    <DashboardContent maxWidth="sm">
      <Card sx={{ p: 3 }}>
        <Stack spacing={2}>
          <Typography variant="h4">Hospital Admin Invitation</Typography>
          <Typography>
            {hospital.hospitalName} · {branch.name}
          </Typography>
          <Typography>
            {invitation.email} · {invitation.status}
          </Typography>
          <Typography color="text.secondary">
            Demo account setup stores no password and does not activate the subscription.
          </Typography>
          {error && <Alert severity="error">{error}</Alert>}
          {replacement && (
            <Typography>
              Replacement: {replacement.status} · Incoming account:{' '}
              {admin?.status || 'SETUP_PENDING'}
            </Typography>
          )}
          {emergency && <Typography>Emergency recovery: {emergency.recovery.status} · Incident: {emergency.incident.status}</Typography>}
          {blocked && (
            <Alert severity="warning">
              Replacement {replacement.status}. Branch access is unavailable. Contact your Hospital
              Owner.
            </Alert>
          )}
          {!blocked && invitation.status === 'PENDING' && (
            <Button variant="contained" onClick={accept}>
              Complete Demo Account Setup
            </Button>
          )}
          {!replacement && admin?.status === 'READY' && (
            <Button variant="contained" onClick={login}>
              Complete First Demo Login
            </Button>
          )}
          {replacement?.status === 'READY_FOR_HANDOVER' && (
            <>
              <Alert severity="info">
                Your account is READY. The outgoing Admin remains active until the Owner confirms
                handover. Branch operations are not available yet.
              </Alert>
              <Button onClick={login}>Open Branch Workspace</Button>
            </>
          )}
          {emergency?.recovery.status === 'READY_FOR_ACTIVATION' && (
            <Alert severity="info">Your account is READY. The Hospital Owner must activate the emergency replacement before branch access is available.</Alert>
          )}
          {admin?.status === 'REVOKED' && <Alert severity="error">Access denied. This invitation belongs to the outgoing Admin whose branch assignment was revoked.</Alert>}
          {admin?.status === 'ACTIVE' && admin.id === branch.admin?.id && !blocked && (
            <>
              <Alert severity="success">
                Admin is active and the assigned branch subscription is active.
              </Alert>
              <Button variant="contained" onClick={login}>
                Sign In to Branch Workspace
              </Button>
            </>
          )}
        </Stack>
      </Card>
    </DashboardContent>
  );
}
